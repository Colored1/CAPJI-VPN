package com.capji.vpn.data

import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Minimal DNS abstraction so the resolution strategy can be tested without OkHttp. */
fun interface HostResolver {
    @Throws(UnknownHostException::class)
    fun lookup(host: String): List<InetAddress>
}

/** A DNS-over-HTTPS endpoint. [bootstrap] are IP literals, so reaching it never needs DNS. */
data class DohProvider(val name: String, val url: String, val bootstrap: List<String>)

object DohProviders {
    val ALL = listOf(
        DohProvider("cloudflare", "https://1.1.1.1/dns-query", listOf("1.1.1.1", "1.0.0.1")),
        DohProvider("google", "https://dns.google/dns-query", listOf("8.8.8.8", "8.8.4.4")),
        DohProvider("quad9", "https://dns.quad9.net/dns-query", listOf("9.9.9.9", "149.112.112.112")),
    )
}

/**
 * Asks every resolver at the same time and returns the first successful answer.
 * One blocked DoH provider therefore never delays the others.
 */
class RaceResolver(
    private val resolvers: List<HostResolver>,
    private val timeoutMs: Long = 2_500,
) : HostResolver {

    override fun lookup(host: String): List<InetAddress> {
        if (resolvers.isEmpty()) throw UnknownHostException(host)
        val tasks = resolvers.map { r ->
            java.util.concurrent.Callable<List<InetAddress>> {
                r.lookup(host).ifEmpty { throw UnknownHostException(host) }
            }
        }
        try {
            return POOL.invokeAny(tasks, timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: ExecutionException) {
            throw UnknownHostException(host).also { it.initCause(e.cause) }
        } catch (e: TimeoutException) {
            throw UnknownHostException(host).also { it.initCause(e) }
        }
    }

    private companion object {
        val POOL = Executors.newCachedThreadPool { r -> Thread(r, "capji-dns").apply { isDaemon = true } }
    }
}

/** Uses [primary]; if it fails for any reason, uses [secondary]. */
class FallbackResolver(
    private val primary: HostResolver,
    private val secondary: HostResolver,
) : HostResolver {
    override fun lookup(host: String): List<InetAddress> =
        try {
            primary.lookup(host).ifEmpty { throw UnknownHostException(host) }
        } catch (_: Exception) {
            secondary.lookup(host)
        }
}

/** Remembers successful answers for [ttlMs] so DoH is not asked again for every request. */
class CachingResolver(
    private val inner: HostResolver,
    private val ttlMs: Long = 10 * 60 * 1000L,
    private val now: () -> Long = { System.currentTimeMillis() },
) : HostResolver {

    private data class Entry(val at: Long, val addresses: List<InetAddress>)

    private val cache = ConcurrentHashMap<String, Entry>()

    override fun lookup(host: String): List<InetAddress> {
        val key = host.lowercase()
        cache[key]?.let { if (now() - it.at < ttlMs) return it.addresses }
        val answer = inner.lookup(host)
        cache[key] = Entry(now(), answer)
        return answer
    }
}
