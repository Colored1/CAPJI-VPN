package com.capji.vpn.data

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class NetworkLayerTest {

    private fun ip(a: Int, b: Int, c: Int, d: Int): InetAddress =
        InetAddress.getByAddress(byteArrayOf(a.toByte(), b.toByte(), c.toByte(), d.toByte()))

    private val original = HttpFetcher.client

    @After
    fun restore() {
        HttpFetcher.client = original
    }

    // ---- DoH providers ---------------------------------------------------------------------

    @Test
    fun dohProvidersAreCloudflareGoogleAndQuad9WithIpLiteralBootstrap() {
        val names = DohProviders.ALL.map { it.name }
        assertEquals(listOf("cloudflare", "google", "quad9"), names)
        assertTrue(DohProviders.ALL.first().url.startsWith("https://1.1.1.1/dns-query"))
        assertTrue(DohProviders.ALL.any { it.url.startsWith("https://dns.google/") })
        val literal = Regex("""\d{1,3}(\.\d{1,3}){3}""")
        // reaching a DoH server must never need DNS itself
        DohProviders.ALL.forEach { p ->
            assertTrue(p.bootstrap.isNotEmpty())
            assertTrue(p.bootstrap.all { literal.matches(it) })
        }
    }

    @Test
    fun dohClientIsConfiguredWithTheProviderUrlAndBootstrapAddresses() {
        val google = DohProviders.ALL.first { it.name == "google" }
        val doh = NetClient.dohDns(OkHttpClient(), google)
        assertEquals("https://dns.google/dns-query", doh.url.toString())
        assertEquals(google.bootstrap, doh.bootstrapDnsHosts!!.map { it.hostAddress })
        assertFalse(doh.includeIPv6)
        assertFalse(doh.post)
    }

    /** Builds a real RFC 8484 DNS answer (one A record) for whatever name was asked. */
    private fun dohAnswer(chain: Interceptor.Chain, address: ByteArray): Response {
        val request = chain.request()
        val query = Base64.getUrlDecoder().decode(request.url.queryParameter("dns"))
        var end = 12
        while (query[end].toInt() != 0) end += (query[end].toInt() and 0xff) + 1
        end += 5 // root label + QTYPE + QCLASS
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(query[0], query[1], 0x81.toByte(), 0x80.toByte(), 0, 1, 0, 1, 0, 0, 0, 0))
        out.write(query, 12, end - 12)
        out.write(byteArrayOf(0xC0.toByte(), 0x0C, 0, 1, 0, 1, 0, 0, 0, 60, 0, 4))
        out.write(address)
        return Response.Builder()
            .request(request).protocol(Protocol.HTTP_2).code(200).message("OK")
            .body(out.toByteArray().toResponseBody("application/dns-message".toMediaType()))
            .build()
    }

    @Test
    fun dohResolverAnswersFromTheDohServerNotFromSystemDns() {
        val hits = CopyOnWriteArrayList<String>()
        val bootstrap = OkHttpClient.Builder().addInterceptor { chain ->
            hits.add(chain.request().url.host)
            dohAnswer(chain, byteArrayOf(104, 21, 5, 9))
        }.build()
        val system = HostResolver { throw UnknownHostException("ISP DNS blocks this name") }
        val resolver = NetClient.resolver(bootstrap = bootstrap, system = system)

        val answer = resolver.lookup("www.vpngate.net")

        assertEquals("104.21.5.9", answer.first().hostAddress)
        assertTrue(hits.isNotEmpty()) // went through DoH
        assertTrue(hits.all { it == "1.1.1.1" || it == "dns.google" || it == "dns.quad9.net" })
    }

    @Test
    fun oneBlockedDohProviderDoesNotStopTheOthers() {
        val bootstrap = OkHttpClient.Builder().addInterceptor { chain ->
            if (chain.request().url.host == "1.1.1.1") throw IOException("1.1.1.1 blocked")
            dohAnswer(chain, byteArrayOf(9, 9, 9, 10))
        }.build()
        val resolver = NetClient.resolver(
            bootstrap = bootstrap,
            system = HostResolver { throw UnknownHostException("blocked") },
        )
        assertEquals("9.9.9.10", resolver.lookup("raw.githubusercontent.com").first().hostAddress)
    }

    @Test
    fun systemDnsIsTheLastResortWhenEveryDohProviderFails() {
        val bootstrap = OkHttpClient.Builder().addInterceptor { throw IOException("DoH blocked") }.build()
        val resolver = NetClient.resolver(bootstrap = bootstrap, system = HostResolver { listOf(ip(1, 2, 3, 4)) })
        assertEquals("1.2.3.4", resolver.lookup("example.com").first().hostAddress)
    }

    // ---- resolver building blocks ----------------------------------------------------------

    @Test
    fun raceResolverReturnsTheFirstAnswerAndSkipsFailures() {
        val race = RaceResolver(
            listOf(
                HostResolver { throw UnknownHostException("a") },
                HostResolver { Thread.sleep(300); listOf(ip(2, 2, 2, 2)) },
            ),
        )
        assertEquals("2.2.2.2", race.lookup("x.test").first().hostAddress)
    }

    @Test
    fun raceResolverFailsWhenAllFail() {
        val race = RaceResolver(listOf(HostResolver { throw UnknownHostException("a") }), timeoutMs = 500)
        try {
            race.lookup("x.test")
            fail("expected UnknownHostException")
        } catch (_: UnknownHostException) {
        }
    }

    @Test
    fun fallbackResolverUsesSecondaryOnlyAfterAFailure() {
        val secondaryCalls = AtomicInteger()
        val secondary = HostResolver { secondaryCalls.incrementAndGet(); listOf(ip(8, 8, 8, 8)) }
        assertEquals("1.1.1.1", FallbackResolver({ listOf(ip(1, 1, 1, 1)) }, secondary).lookup("h").first().hostAddress)
        assertEquals(0, secondaryCalls.get())
        assertEquals("8.8.8.8", FallbackResolver({ throw UnknownHostException("h") }, secondary).lookup("h").first().hostAddress)
        assertEquals(1, secondaryCalls.get())
    }

    @Test
    fun cachingResolverAsksOnceUntilTheEntryExpires() {
        var clock = 0L
        val calls = AtomicInteger()
        val cached = CachingResolver({ calls.incrementAndGet(); listOf(ip(5, 5, 5, 5)) }, ttlMs = 1_000, now = { clock })
        cached.lookup("Host.Test")
        cached.lookup("host.test")
        assertEquals(1, calls.get())
        clock = 1_500
        cached.lookup("host.test")
        assertEquals(2, calls.get())
    }

    // ---- OkHttp client and HttpFetcher -----------------------------------------------------

    @Test
    fun clientUsesStrictSixSecondTimeoutsAndTheGivenResolver() {
        val client = NetClient.buildClient(resolver = HostResolver { listOf(ip(7, 7, 7, 7)) })
        assertEquals(6_000, client.connectTimeoutMillis)
        assertEquals(6_000, client.readTimeoutMillis)
        assertTrue(client.callTimeoutMillis in 6_000..9_000)
        assertFalse(client.retryOnConnectionFailure)
        assertEquals("7.7.7.7", client.dns.lookup("anything.test").first().hostAddress)
    }

    private fun fakeClient(code: Int, body: String, seen: MutableList<Interceptor.Chain> = mutableListOf()): () -> OkHttpClient = {
        OkHttpClient.Builder().addInterceptor { chain ->
            seen.add(chain)
            Response.Builder()
                .request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("m")
                .body(body.toResponseBody("text/plain".toMediaType()))
                .build()
        }.build()
    }

    @Test
    fun httpFetcherReturnsTheBodyAndAppliesTheRequestedTimeout() {
        val seen = mutableListOf<Interceptor.Chain>()
        HttpFetcher.client = fakeClient(200, "hello", seen)
        assertEquals("hello", HttpFetcher.get("https://example.com/a", timeoutMs = 3_000))
        assertEquals(3_000, seen.single().connectTimeoutMillis())
        assertEquals(3_000, seen.single().readTimeoutMillis())
        assertEquals("CAPJI-VPN/1.0 (Android)", seen.single().request().header("User-Agent"))
    }

    @Test
    fun httpFetcherDefaultsToSixSeconds() {
        val seen = mutableListOf<Interceptor.Chain>()
        HttpFetcher.client = fakeClient(200, "x", seen)
        HttpFetcher.get("https://example.com/")
        assertEquals(6_000, seen.single().connectTimeoutMillis())
    }

    @Test
    fun httpFetcherThrowsOnErrorStatus() {
        HttpFetcher.client = fakeClient(503, "busy")
        try {
            HttpFetcher.get("https://example.com/")
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("503"))
        }
    }
}
