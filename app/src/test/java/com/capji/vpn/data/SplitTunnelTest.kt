package com.capji.vpn.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitTunnelTest {
    private val own = "com.capji.vpn"
    private val apps = listOf(
        AppEntry("com.whatsapp", "WhatsApp"),
        AppEntry("com.instagram.android", "Instagram"),
        AppEntry("com.android.settings", "Settings", isSystem = true),
        AppEntry("org.telegram.messenger", "Telegram"),
        AppEntry(own, "CAPJI VPN"),
        AppEntry("com.example.arabic", "تطبيق البنك"),
    )

    @Test
    fun bypassModeUsesDisallowedListAndNeverBypassesOwnApp() {
        val plan = SplitTunnel.plan(SplitConfig(SplitMode.BYPASS_SELECTED, setOf("com.whatsapp", own)), own)
        assertTrue(plan.areDisallowed)
        assertEquals(setOf("com.whatsapp"), plan.packages)
    }

    @Test
    fun onlySelectedModeUsesAllowedListAndAlwaysIncludesOwnApp() {
        val plan = SplitTunnel.plan(SplitConfig(SplitMode.ONLY_SELECTED, setOf("com.whatsapp")), own)
        assertFalse(plan.areDisallowed)
        assertEquals(setOf("com.whatsapp", own), plan.packages)
    }

    @Test
    fun onlySelectedWithNothingSelectedFallsBackToAllApps() {
        val plan = SplitTunnel.plan(SplitConfig(SplitMode.ONLY_SELECTED, emptySet()), own)
        assertTrue(plan.areDisallowed)
        assertTrue(plan.packages.isEmpty())
    }

    @Test
    fun defaultConfigTunnelsEverything() {
        val plan = SplitTunnel.plan(SplitConfig(), own)
        assertTrue(plan.areDisallowed)
        assertTrue(plan.packages.isEmpty())
    }

    @Test
    fun blankPackageNamesAreDropped() {
        val plan = SplitTunnel.plan(SplitConfig(SplitMode.BYPASS_SELECTED, setOf("", " ", "com.a")), own)
        assertEquals(setOf("com.a"), plan.packages.filter { it.isNotBlank() }.toSet())
    }

    @Test
    fun filterHidesOwnAppAndSystemAppsByDefault() {
        val names = SplitTunnel.filterApps(apps, "", own).map { it.packageName }
        assertFalse(own in names)
        assertFalse("com.android.settings" in names)
        assertEquals(4, names.size)
    }

    @Test
    fun filterCanIncludeSystemApps() {
        assertTrue(SplitTunnel.filterApps(apps, "", own, includeSystem = true).any { it.isSystem })
    }

    @Test
    fun filterMatchesLabelOrPackageCaseInsensitively() {
        assertEquals(listOf("com.whatsapp"), SplitTunnel.filterApps(apps, "WHATS", own).map { it.packageName })
        assertEquals(listOf("org.telegram.messenger"), SplitTunnel.filterApps(apps, "org.telegram", own).map { it.packageName })
        assertEquals(listOf("com.example.arabic"), SplitTunnel.filterApps(apps, "البنك", own).map { it.packageName })
    }

    @Test
    fun filterIsSortedByLabel() {
        val labels = SplitTunnel.filterApps(apps, "", own).map { it.label }
        assertEquals(labels.sortedBy { CountryDirectory.normalize(it) }, labels)
    }

    @Test
    fun toggleAddsAndRemoves() {
        var c = SplitConfig()
        c = SplitTunnel.toggle(c, "com.whatsapp")
        assertEquals(setOf("com.whatsapp"), c.packages)
        c = SplitTunnel.toggle(c, "com.whatsapp")
        assertTrue(c.packages.isEmpty())
    }

    @Test
    fun summaryCountIgnoresOwnAppAndBlanks() {
        assertEquals(1, SplitTunnel.summaryCount(SplitConfig(packages = setOf("a", own, "")), own))
    }
}
