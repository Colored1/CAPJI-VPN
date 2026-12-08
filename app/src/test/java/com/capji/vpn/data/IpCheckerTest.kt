package com.capji.vpn.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

class IpCheckerTest {

    private val ipwho = """{"ip":"203.0.113.7","success":true,"country":"Germany","country_code":"DE"}"""

    @Test
    fun defaultEndpointsAreTheFourRequestedServices() {
        val urls = IpEndpoints.DEFAULT.map { it.url }
        assertEquals(
            listOf("https://ipwho.is/", "https://ipapi.co/json/", "https://api.ipify.org/", "https://icanhazip.com/"),
            urls,
        )
    }

    @Test
    fun usesTheFirstServiceWhenItAnswers() = runBlocking {
        val info = IpChecker(fetch = { _, _ -> ipwho }).check()
        assertEquals("203.0.113.7", info!!.ip)
        assertEquals("DE", info.countryCode)
        assertTrue(info.hasCountry)
    }

    @Test
    fun fallsBackToPlainTextServicesWhenGeoServicesAreBlocked() = runBlocking {
        val asked = CopyOnWriteArrayList<String>()
        val checker = IpChecker(
            fetch = { url, _ ->
                asked.add(url)
                if (url.contains("ipify")) "198.51.100.23\n" else throw IOException("blocked")
            },
            staggerMs = 10,
        )
        val info = checker.check()
        assertEquals("198.51.100.23", info!!.ip)
        assertFalse(info.hasCountry)
        assertEquals(listOf("https://ipwho.is/", "https://ipapi.co/json/", "https://api.ipify.org/"), asked.toList())
    }

    @Test
    fun garbageAnswersAreSkipped() = runBlocking {
        val checker = IpChecker(
            fetch = { url, _ -> if (url.contains("icanhazip")) "2001:db8::1" else "<html>captive portal</html>" },
            staggerMs = 10,
        )
        assertEquals("2001:db8::1", checker.check()!!.ip)
    }

    @Test
    fun eachRequestGetsTheFiveSecondTimeout() = runBlocking {
        val timeouts = CopyOnWriteArrayList<Int>()
        IpChecker(fetch = { _, t -> timeouts.add(t); ipwho }).check()
        assertEquals(listOf(5_000), timeouts.toList())
    }

    @Test
    fun aHangingServiceDoesNotBlockTheNextOne() = runBlocking {
        val started = System.currentTimeMillis()
        val checker = IpChecker(
            fetch = { url, _ -> if (url.contains("ipwho")) { Thread.sleep(20_000); ipwho } else "192.0.2.55" },
            staggerMs = 100,
        )
        assertEquals("192.0.2.55", checker.check()!!.ip)
        assertTrue(System.currentTimeMillis() - started < 5_000)
    }

    @Test
    fun givesUpAtTheOverallLimitSoTheSpinnerCanStop() = runBlocking {
        val started = System.currentTimeMillis()
        val checker = IpChecker(
            fetch = { _, _ -> Thread.sleep(30_000); "192.0.2.1" },
            staggerMs = 50,
            overallTimeoutMs = 600,
        )
        assertNull(checker.check())
        assertTrue("took ${System.currentTimeMillis() - started} ms", System.currentTimeMillis() - started < 5_000)
    }

    @Test
    fun returnsNullWhenEverythingFails() = runBlocking {
        val info = IpChecker(fetch = { _, _ -> throw IOException("no route") }, staggerMs = 10).check()
        assertNull(info)
    }

    @Test
    fun plainIpParser() {
        assertNotNull(IpInfoParser.parsePlainIp("1.2.3.4\n"))
        assertNull(IpInfoParser.parsePlainIp("999.1.1.1"))
        assertNull(IpInfoParser.parsePlainIp(""))
        assertNull(IpInfoParser.parsePlainIp("hello world"))
        assertEquals("", IpInfoParser.parsePlainIp("8.8.8.8")!!.countryCode)
    }
}
