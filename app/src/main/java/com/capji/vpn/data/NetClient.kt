package com.capji.vpn.data

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * One shared OkHttp client whose DNS never depends only on the ISP:
 * the Cloudflare, Google and Quad9 DNS-over-HTTPS resolvers are asked at the same time
 * (their addresses are built in, so no DNS is needed to reach them); the system resolver is
 * only the last fallback. Answers are cached for ten minutes.
 */
object NetClient {

    /** Builds the resolver chain: DoH race (cached) -> system DNS. */
    fun resolver(
        bootstrap: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .callTimeout(3, TimeUnit.SECONDS)
            .build(),
        providers: List<DohProvider> = DohProviders.ALL,
        system: HostResolver = HostResolver { host -> Dns.SYSTEM.lookup(host) },
    ): HostResolver {
        val doh = RaceResolver(providers.map { p -> HostResolver(dohResolver(bootstrap, p)::lookup) })
        return CachingResolver(FallbackResolver(doh, system))
    }

    /** A single DoH provider as a [Dns]; [DohProvider.bootstrap] avoids a chicken-and-egg lookup. */
    fun dohDns(bootstrap: OkHttpClient, provider: DohProvider): DnsOverHttps =
        DnsOverHttps.Builder()
            .client(bootstrap)
            .url(provider.url.toHttpUrl())
            .bootstrapDnsHosts(provider.bootstrap.map { InetAddress.getByName(it) })
            .includeIPv6(false)
            .resolvePrivateAddresses(false)
            .build()

    private fun dohResolver(bootstrap: OkHttpClient, provider: DohProvider): HostResolver {
        val dns = dohDns(bootstrap, provider)
        return HostResolver { host -> dns.lookup(host) }
    }

    /** Client with strict timeouts: a dead source fails in about [timeoutMs] and the next one starts. */
    fun buildClient(resolver: HostResolver = resolver(), timeoutMs: Long = 6_000): OkHttpClient =
        OkHttpClient.Builder()
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> = resolver.lookup(hostname)
            })
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .callTimeout(timeoutMs + 2_000, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(false)
            .build()

    val shared: OkHttpClient by lazy { buildClient() }
}
