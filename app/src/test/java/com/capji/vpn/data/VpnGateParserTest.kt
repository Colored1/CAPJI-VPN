package com.capji.vpn.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class VpnGateParserTest {

    @Test
    fun parsesValidRowsAndSkipsMalformedOnes() {
        val result = VpnGateParser.parse(TestData.csv)
        assertEquals(8, result.servers.size)
        assertEquals(3, result.skippedRows) // broken row, bad ISO code, bad base64
    }

    @Test
    fun readsAllFieldsOfARow() {
        val s = VpnGateParser.parse(TestData.csv).servers.first { it.hostName == "jp1" }
        assertEquals("1.1.1.1", s.ip)
        assertEquals(5000L, s.score)
        assertEquals(20, s.pingMs)
        assertEquals(90_000_000L, s.speedBps)
        assertEquals(90.0, s.speedMbps, 0.0001)
        assertEquals("Japan", s.countryLong)
        assertEquals("JP", s.countryCode)
        assertEquals(5, s.sessions)
    }

    @Test
    fun unknownPingBecomesMinusOne() {
        val s = VpnGateParser.parse(TestData.csv).servers.first { it.hostName == "jp3" }
        assertEquals(VpnServer.UNKNOWN_PING, s.pingMs)
        assertFalse(s.hasPing)
    }

    @Test
    fun ignoresHeaderAndFooterAndBlankLines() {
        val r = VpnGateParser.parse("*vpn_servers\n#HostName,IP\n\n*\n")
        assertTrue(r.servers.isEmpty())
        assertEquals(0, r.skippedRows)
    }

    @Test
    fun countryCodeIsUpperCased() {
        val line = TestData.row("x", "9.9.9.9", 1, "5", 1, "Japan", "jp")
        assertEquals("JP", VpnGateParser.parseRow(line)!!.countryCode)
    }

    @Test
    fun decodesBase64OvpnConfigAndNormalisesLineEndings() {
        val withCrlf = TestData.sampleOvpn.replace("\n", "\r\n")
        val decoded = VpnGateParser.decodeConfig(Base64.getEncoder().encodeToString(withCrlf.toByteArray()))
        assertNotNull(decoded)
        assertFalse(decoded!!.contains("\r"))
        assertTrue(decoded.contains("remote 219.100.37.1 443"))
        assertTrue(decoded.contains("<ca>"))
    }

    @Test
    fun decodeConfigToleratesWrappedBase64() {
        val b64 = Base64.getMimeEncoder(76, "\n".toByteArray()).encodeToString(TestData.sampleOvpn.toByteArray())
        assertEquals(TestData.sampleOvpn, VpnGateParser.decodeConfig(b64))
    }

    @Test
    fun rejectsGarbageAndNonOvpnContent() {
        assertNull(VpnGateParser.decodeConfig("%%%"))
        assertNull(VpnGateParser.decodeConfig(TestData.b64("hello world")))
        assertNull(VpnGateParser.decodeConfig(""))
    }

    @Test
    fun base64LiteMatchesJdkOnRandomData() {
        val rnd = java.util.Random(42)
        for (len in 0..64) {
            val bytes = ByteArray(len).also { rnd.nextBytes(it) }
            val enc = Base64.getEncoder().encodeToString(bytes)
            assertEquals(enc, Base64Lite.encode(bytes))
            assertTrue(bytes.contentEquals(Base64Lite.decode(enc)!!))
        }
    }

    @Test
    fun base64LiteKnownVectorsAndErrors() {
        assertEquals("foobar", Base64Lite.decodeToString("Zm9vYmFy"))
        assertEquals("fooba", Base64Lite.decodeToString("Zm9vYmE="))
        assertEquals("fooba", Base64Lite.decodeToString("Zm9vYmE")) // missing padding
        assertNull(Base64Lite.decode("A")) // dangling sextet
        assertNull(Base64Lite.decode("ab$%"))
    }
}
