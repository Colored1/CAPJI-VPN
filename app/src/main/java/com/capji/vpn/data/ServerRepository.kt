package com.capji.vpn.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The server directory. It is never empty on a working install:
 *  1. the on-disk cache (every successful download is saved),
 *  2. otherwise the starter pack bundled in the APK ([bundled]),
 *  3. and the network is raced in the background: own mirrors, the user's custom feed, VPNGate.
 *
 * Sources start in a staggered ("hedged") way and the first valid list wins, so one blocked
 * host costs a few seconds at most.
 */
class ServerRepository(
    private val cacheFile: File,
    private val fetch: (url: String) -> String = { HttpFetcher.get(it) },
    private val now: () -> Long = { System.currentTimeMillis() },
    private val sources: () -> List<FeedSource> = { FeedSources.defaults() },
    private val bundled: () -> String? = { null },
    private val staggerMs: Long = DEFAULT_STAGGER_MS,
) {
    /** Where the list on screen came from. */
    enum class Origin { LIVE, MIRROR, CACHE, BUNDLED }

    sealed interface Status {
        data object Idle : Status
        data object Loading : Status
        data class Ready(val origin: Origin) : Status {
            val fromCache: Boolean get() = origin == Origin.CACHE
        }
        data class Error(val reason: Reason) : Status
    }

    enum class Reason { NETWORK, EMPTY_LIST }

    private val _groups = MutableStateFlow<List<CountryGroup>>(emptyList())
    val groups: StateFlow<List<CountryGroup>> = _groups.asStateFlow()

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    private val lock = Mutex()
    private var origin: Origin = Origin.BUNDLED

    /** Fills the list from the cache or the bundled pack without touching the network. */
    suspend fun loadLocal() = withContext(Dispatchers.IO) {
        lock.withLock { ensureLocal() }
    }

    /**
     * Loads the list: a fresh cache is enough; otherwise the sources are raced. If every source
     * fails, the cache or the bundled pack stays on screen (the status says which).
     */
    suspend fun load(force: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureLocal()
            val cacheFresh = cacheFile.exists() && now() - cacheFile.lastModified() < CACHE_TTL_MS
            if (!force && cacheFresh && origin != Origin.BUNDLED && _groups.value.isNotEmpty()) {
                _status.value = Status.Ready(origin)
                return@withLock
            }
            _status.value = Status.Loading
            val sawEmpty = AtomicBoolean(false)
            val winner = raceFirst(sources(), staggerMs) { source ->
                val parsed = VpnGateParser.parse(runInterruptible(Dispatchers.IO) { fetch(source.url) })
                if (parsed.servers.isEmpty()) {
                    sawEmpty.set(true)
                    null
                } else {
                    parsed
                }
            }
            if (winner != null) {
                val (source, parsed) = winner
                writeCache(parsed)
                origin = if (source.kind == FeedSource.Kind.OFFICIAL) Origin.LIVE else Origin.MIRROR
                _groups.value = CountryDirectory.groupByCountry(parsed.servers)
                _status.value = Status.Ready(origin)
            } else {
                _status.value = when {
                    _groups.value.isNotEmpty() -> Status.Ready(origin)
                    sawEmpty.get() -> Status.Error(Reason.EMPTY_LIST)
                    else -> Status.Error(Reason.NETWORK)
                }
            }
        }
    }

    private fun ensureLocal() {
        if (_groups.value.isNotEmpty()) return
        if (loadCache()) {
            origin = Origin.CACHE
        } else if (loadBundled()) {
            origin = Origin.BUNDLED
        } else {
            return
        }
        _status.value = Status.Ready(origin)
    }

    private fun loadBundled(): Boolean =
        try {
            val parsed = bundled()?.let { VpnGateParser.parse(it) }
            if (parsed != null && parsed.servers.isNotEmpty()) {
                _groups.value = CountryDirectory.groupByCountry(parsed.servers)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }

    fun group(code: String): CountryGroup? = _groups.value.firstOrNull { it.code == code.uppercase() }

    private fun loadCache(): Boolean =
        try {
            if (!cacheFile.exists()) {
                false
            } else {
                val parsed = VpnGateParser.parse(cacheFile.readText())
                if (parsed.servers.isNotEmpty()) _groups.value = CountryDirectory.groupByCountry(parsed.servers)
                parsed.servers.isNotEmpty()
            }
        } catch (_: Exception) {
            false // corrupt cache: ignore, it will be rewritten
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
        const val CACHE_TTL_MS = 20 * 60 * 1000L
        const val DEFAULT_STAGGER_MS = 1_500L
    }
}
