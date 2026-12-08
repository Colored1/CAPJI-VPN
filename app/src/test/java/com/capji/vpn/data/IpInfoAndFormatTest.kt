package com.capji.vpn.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class IpInfoAndFormatTest {

    private val ipwho = """{"ip":"203.0.113.9","success":true,"type":"IPv4","continent":"Asia","country":"Japan",
        "country_code":"JP","region":"Tokyo","flag":{"img":"https://x/jp.svg","emoji":"🇯🇵"},
        "connection":{"asn":1,"org":"Example, Inc.","isp":"Example"}}"""

    @Test
    fun parsesIpWho() {
        val info = IpInfoParser.parseIpWho(ipwho)!!
        assertEquals("203.0.113.9", info.ip)
        assertEquals("Japan", info.countryName)
        assertEquals("JP", info.countryCode)
        assertEquals(Countries.flag("JP"), info.flag)
    }

    @Test
    fun ipWhoFailureReturnsNull() {
        assertNull(IpInfoParser.parseIpWho("""{"success":false,"message":"Invalid IP address"}"""))
        assertNull(IpInfoParser.parseIpWho("not json"))
    }

    @Test
    fun parsesIpApiFallback() {
        val info = IpInfoParser.parseIpApi("""{"ip": "198.51.100.7", "country_code": "gb", "country_name": "United Kingdom"}""")!!
        assertEquals("198.51.100.7", info.ip)
        assertEquals("GB", info.countryCode)
        assertEquals("United Kingdom", info.countryName)
    }

    @Test
    fun ipApiErrorReturnsNull() {
        assertNull(IpInfoParser.parseIpApi("""{"error": true, "reason": "RateLimited"}"""))
    }

    @Test
    fun jsonLiteHandlesEscapes() {
        assertEquals("a\"b\\c/d", JsonLite.string("""{"k":"a\"b\\c\/d"}""", "k"))
        assertEquals("é", JsonLite.string("""{"k":"é"}""", "k"))
        assertNotNull(JsonLite.string("""{ "k" : "v" }""", "k"))
        assertNull(JsonLite.string("""{"kk":"v"}""", "k"))
    }

    @Test
    fun speedFormatting() {
        assertEquals("0 KB/s", Format.speed(0))
        assertEquals("0 KB/s", Format.speed(-5))
        assertEquals("2 KB/s", Format.speed(2048))
        assertEquals("1.5 MB/s", Format.speed(1_572_864))
    }

    @Test
    fun dataFormatting() {
        assertEquals("0.0 MB", Format.dataMb(0))
        assertEquals("12.0 MB", Format.dataMb(12L * 1024 * 1024))
        assertEquals("1.50 GB", Format.dataMb(1536L * 1024 * 1024))
    }

    @Test
    fun timerFormatting() {
        assertEquals("00:00:00", Format.duration(0))
        assertEquals("00:01:05", Format.duration(65))
        assertEquals("01:02:05", Format.duration(3725))
        assertEquals("00:00:00", Format.duration(-3))
    }

    @Test
    fun pingAndSignalLevels() {
        assertEquals("25 ms", Format.pingMs(25))
        assertEquals("— ms", Format.pingMs(-1))
        assertEquals(SignalColor.GREEN, SignalLevel.fromPing(25).color)
        assertEquals(SignalColor.GREEN, SignalLevel.fromPing(100).color)
        assertEquals(SignalColor.AMBER, SignalLevel.fromPing(200).color)
        assertEquals(SignalColor.RED, SignalLevel.fromPing(400).color)
        assertEquals(SignalColor.GRAY, SignalLevel.fromPing(-1).color)
        assertEquals(4, SignalLevel.fromPing(10).bars)
        assertEquals(1, SignalLevel.fromPing(999).bars)
    }
}
