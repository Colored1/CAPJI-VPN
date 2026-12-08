package com.capji.vpn.data

import com.capji.vpn.data.ProfileImporter.Reason
import com.capji.vpn.data.ProfileImporter.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileImporterTest {
    private val wg = """
        [Interface]
        PrivateKey = AAAA
        Address = 10.0.0.2/32
        DNS = 1.1.1.1

        [Peer]
        PublicKey = BBBB
        AllowedIPs = 0.0.0.0/0
        Endpoint = vpn.example.com:51820
    """.trimIndent()

    @Test
    fun detectsKinds() {
        assertEquals(CustomProfile.Kind.OPENVPN, ProfileImporter.detectKind(TestData.sampleOvpn))
        assertEquals(CustomProfile.Kind.WIREGUARD, ProfileImporter.detectKind(wg))
        assertNull(ProfileImporter.detectKind("just some text"))
    }

    @Test
    fun importsOvpnWithNameFromFile() {
        val r = ProfileImporter.parse("my server.ovpn", TestData.sampleOvpn, "id1") as Result.Ok
        assertEquals("my server", r.profile.name)
        assertEquals(CustomProfile.Kind.OPENVPN, r.profile.kind)
        assertFalse(r.needsCredentials)
    }

    @Test
    fun flagsProfilesThatNeedUsernameAndPassword() {
        val r = ProfileImporter.parse("a.ovpn", TestData.sampleOvpn + "\nauth-user-pass\n", "id") as Result.Ok
        assertTrue(r.needsCredentials)
        assertFalse(ProfileImporter.requiresCredentials(TestData.sampleOvpn + "\nauth-user-pass creds.txt\n"))
    }

    @Test
    fun importsWireGuard() {
        val r = ProfileImporter.parse("home.conf", wg, "w") as Result.Ok
        assertEquals(CustomProfile.Kind.WIREGUARD, r.profile.kind)
        assertEquals("home", r.profile.name)
    }

    @Test
    fun rejectsInvalidInput() {
        assertEquals(Result.Invalid(Reason.EMPTY), ProfileImporter.parse("a.ovpn", "  ", "x"))
        assertEquals(Result.Invalid(Reason.UNSUPPORTED_FORMAT), ProfileImporter.parse("a.txt", "hello", "x"))
        assertEquals(Result.Invalid(Reason.WIREGUARD_INCOMPLETE), ProfileImporter.parse("a.conf", "[Interface]\n[Peer]\n", "x"))
        assertEquals(Result.Invalid(Reason.TOO_LARGE), ProfileImporter.parse("a.ovpn", "x".repeat(ProfileImporter.MAX_BYTES + 1), "x"))
    }

    @Test
    fun displayNameStripsPathAndExtension() {
        assertEquals("vps", ProfileImporter.displayName("/storage/emulated/0/vps.ovpn"))
        assertEquals("noext", ProfileImporter.displayName("noext"))
    }

    @Test
    fun wireGuardSplitTunnelingKeys() {
        val excluded = ProfileImporter.applyWireGuardSplit(wg, SplitPlan(setOf("com.b", "com.a"), true))
        assertTrue(excluded.contains("ExcludedApplications = com.a, com.b"))
        val allowed = ProfileImporter.applyWireGuardSplit(wg, SplitPlan(setOf("com.a"), false))
        assertTrue(allowed.contains("IncludedApplications = com.a"))
        assertEquals(wg, ProfileImporter.applyWireGuardSplit(wg, SplitPlan(emptySet(), true)))
        // Re-applying replaces instead of duplicating.
        val twice = ProfileImporter.applyWireGuardSplit(excluded, SplitPlan(setOf("com.c"), true))
        assertEquals(1, Regex("ExcludedApplications").findAll(twice).count())
        assertTrue(twice.contains("com.c"))
        // The key sits inside [Interface], before [Peer].
        assertTrue(excluded.indexOf("ExcludedApplications") < excluded.indexOf("[Peer]"))
    }
}
