package com.capji.vpn.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Live VPNGate directory with an on-disk cache.
 * The cache keeps the country list usable when VPNGate is slow or blocked on the user's network.
 */
class ServerRepository(
    private val cacheFile: File,
    private val fetch: (url: String) -> String = { HttpFetcher.get(it) },
    private val now: () -> Long = { System.currentTimeMillis() },
    private val urls: List<String> = DEFAULT_URLS,
) {
    sealed interface Status {
        data object Idle : Status
        data object Loading : Status
        data class Ready(val fromCache: Boolean) : Status
        data class Error(val reason: Reason) : Status
    }

    enum class Reason { NETWORK, EMPTY_LIST }

    private val _groups = MutableStateFlow<List<CountryGroup>>(emptyList())
    val groups: StateFlow<List<CountryGroup>> = _groups.asStateFlow()

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    /** Loads the list: from a fresh cache when possible, otherwise from the network (or a stale cache). */
    suspend fun load(force: Boolean = false) = withContext(Dispatchers.IO) {
        if (_groups.value.isEmpty()) loadCache()
        val cacheFresh = cacheFile.exists() && now() - cacheFile.lastModified() < CACHE_TTL_MS
        if (!force && cacheFresh && _groups.value.isNotEmpty()) {
            _status.value = Status.Ready(fromCache = true)
            return@withContext
        }
        _status.value = Status.Loading
        var sawEmpty = false
        for (url in urls) {
            try {
                val parsed = VpnGateParser.parse(fetch(url))
                if (parsed.servers.isEmpty()) {
                    sawEmpty = true
                    continue
                }
                writeCache(parsed)
                _groups.value = CountryDirectory.groupByCountry(parsed.servers)
                _status.value = Status.Ready(fromCache = false)
                return@withContext
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // try the next mirror
            }
        }
        _status.value = when {
            _groups.value.isNotEmpty() -> Status.Ready(fromCache = true)
            sawEmpty -> Status.Error(Reason.EMPTY_LIST)
            else -> Status.Error(Reason.NETWORK)
        }
    }

    fun group(code: String): CountryGroup? = _groups.value.firstOrNull { it.code == code.uppercase() }

    private fun loadCache() {
        try {
            if (!cacheFile.exists()) return
            val parsed = VpnGateParser.parse(cacheFile.readText())
            if (parsed.servers.isNotEmpty()) _groups.value = CountryDirectory.groupByCountry(parsed.servers)
        } catch (_: Exception) {
            // corrupt cache: ignore, it will be rewritten
        }
    }

    private fun writeCache(parsed: VpnGateParser.Result) {
        try {
            // Re-serialise nothing: keep the raw rows we understood so a damaged download never poisons the cache.
            val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
            tmp.writeText(serialize(parsed.servers))
            if (!tmp.renameTo(cacheFile)) {
                cacheFile.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
            // cache is best-effort
        }
    }

    private fun serialize(servers: List<VpnServer>): String {
        val sb = StringBuilder("*vpn_servers\n#HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64\n")
        for (s in servers) {
            val ping = if (s.hasPing) s.pingMs.toString() else "-"
            sb.append(s.hostName.replace(',', ' ')).append(',')
                .append(s.ip).append(',')
                .append(s.score).append(',')
                .append(ping).append(',')
                .append(s.speedBps).append(',')
                .append(s.countryLong.replace(',', ' ')).append(',')
                .append(s.countryCode).append(',')
                .append(s.sessions).append(",0,0,0,,,,")
                .append(Base64Lite.encode(s.ovpnConfig.toByteArray(Charsets.UTF_8)))
                .append('\n')
        }
        sb.append("*\n")
        return sb.toString()
    }

    companion object {
        val DEFAULT_URLS = listOf(
            "https://www.vpngate.net/api/iphone/",
            "http://www.vpngate.net/api/iphone/",
        )
        const val CACHE_TTL_MS = 20 * 60 * 1000L
    }
}
