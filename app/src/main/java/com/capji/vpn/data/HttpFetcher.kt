package com.capji.vpn.data

import java.io.IOException
import java.net.HttpURLConnection

/** Tiny blocking HTTP GET used for the VPNGate list and the public-IP lookup. Call from a background thread. */
object HttpFetcher {

    fun get(url: String, connectTimeoutMs: Int = 10_000, readTimeoutMs: Int = 30_000): String {
        val conn = java.net.URI(url).toURL().openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "CAPJI-VPN/1.0 (Android)")
            conn.setRequestProperty("Accept", "*/*")
            conn.setRequestProperty("Connection", "close")
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code for $url")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
