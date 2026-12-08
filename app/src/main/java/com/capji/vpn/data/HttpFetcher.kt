package com.capji.vpn.data

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Blocking HTTP GET used for the server list and the public-IP lookup. Call from a background
 * thread. Uses [NetClient] (DNS-over-HTTPS) and fails fast: [timeoutMs] bounds connect, read and
 * the whole call, so a throttled source can never keep the screen waiting.
 */
object HttpFetcher {

    const val DEFAULT_TIMEOUT_MS = 6_000

    /** Replaceable in tests. */
    @Volatile
    var client: () -> OkHttpClient = { NetClient.shared }

    fun get(url: String, timeoutMs: Int = DEFAULT_TIMEOUT_MS): String {
        val http = client().newBuilder()
            .connectTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .callTimeout(timeoutMs + 2_000L, TimeUnit.MILLISECONDS)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CAPJI-VPN/1.0 (Android)")
            .header("Accept", "*/*")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
            return response.body?.string() ?: throw IOException("Empty body for $url")
        }
    }
}
