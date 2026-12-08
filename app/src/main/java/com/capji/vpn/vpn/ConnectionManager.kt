package com.capji.vpn.vpn

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.capji.vpn.data.AttemptPolicy
import com.capji.vpn.data.Countries
import com.capji.vpn.data.CustomProfile
import com.capji.vpn.data.FailoverQueue
import com.capji.vpn.data.HttpFetcher
import com.capji.vpn.data.IpInfo
import com.capji.vpn.data.IpInfoParser
import com.capji.vpn.data.ProfileImporter
import com.capji.vpn.data.SettingsStore
import com.capji.vpn.data.SplitTunnel
import com.capji.vpn.data.VpnServer
import com.wireguard.android.backend.Tunnel
import de.blinkt.openvpn.core.ConnectionStatus
import de.blinkt.openvpn.core.VpnStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.coroutineContext

/**
 * Single owner of the tunnel lifecycle in the UI process:
 * starts the engine, walks the failover queue (next relay of the same country after a failure or an
 * 8 s no-reply timeout), watches the tunnel, reconnects after an unexpected drop, exposes live
 * state/traffic, and verifies the new public IP.
 */
class ConnectionManager private constructor(context: Context) {

    private val app = context.applicationContext
    private val settings = SettingsStore(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(ConnectionState())
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _traffic = MutableStateFlow(Traffic())
    val traffic: StateFlow<Traffic> = _traffic.asStateFlow()

    private val _ip = MutableStateFlow<IpState>(IpState.Idle)
    val ip: StateFlow<IpState> = _ip.asStateFlow()

    @Volatile
    private var enginePhase = AttemptPolicy.Phase.WAITING
    private var job: Job? = null
    private var ipJob: Job? = null
    private var wgActive = false
    private var baselineIp: String? = null

    private val stateListener = object : VpnStatus.StateListener {
        override fun updateState(
            state: String?,
            logmessage: String?,
            localizedResId: Int,
            level: ConnectionStatus?,
            intent: Intent?,
        ) {
            val phase = when (level) {
                ConnectionStatus.LEVEL_CONNECTED -> AttemptPolicy.Phase.CONNECTED
                ConnectionStatus.LEVEL_AUTH_FAILED -> AttemptPolicy.Phase.AUTH_FAILED
                ConnectionStatus.LEVEL_CONNECTING_SERVER_REPLIED -> AttemptPolicy.Phase.SERVER_REPLIED
                ConnectionStatus.LEVEL_CONNECTING_NO_SERVER_REPLY_YET,
                ConnectionStatus.LEVEL_START,
                ConnectionStatus.LEVEL_NONETWORK,
                ConnectionStatus.LEVEL_WAITING_FOR_USER_INPUT,
                ConnectionStatus.LEVEL_VPNPAUSED,
                -> AttemptPolicy.Phase.WAITING
                else -> AttemptPolicy.Phase.ENDED
            }
            enginePhase = phase
            scope.launch { syncWhenIdle(phase) }
        }

        override fun setConnectedVPN(uuid: String?) = Unit
    }

    private val byteListener = object : VpnStatus.ByteCountListener {
        override fun updateByteCount(inBytes: Long, outBytes: Long, diffIn: Long, diffOut: Long) {
            if (wgActive) return
            // The engine reports every BYTECOUNT_INTERVAL_S seconds.
            _traffic.value = Traffic(
                downBps = diffIn / BYTECOUNT_INTERVAL_S,
                upBps = diffOut / BYTECOUNT_INTERVAL_S,
                totalIn = inBytes,
                totalOut = outBytes,
            )
        }
    }

    init {
        OpenVpnEngine.disableDisconnectConfirmation(app)
        VpnStatus.addStateListener(stateListener)
        VpnStatus.addByteCountListener(byteListener)
        WireGuardEngine.onTunnelState = { newState ->
            if (newState == Tunnel.State.DOWN && wgActive) scope.launch { onExternalDisconnect() }
        }
    }

    // ---- public API ------------------------------------------------------------------------

    /** Connect through relays; [queueFactory] is called again for every reconnect cycle. */
    fun connectRelays(label: SelectionLabel, queueFactory: () -> FailoverQueue) {
        startSession { runRelaySession(label, queueFactory) }
    }

    fun connectCustomOpenVpn(profile: CustomProfile) {
        startSession { runCustomOpenVpn(profile) }
    }

    fun connectWireGuard(profile: CustomProfile) {
        startSession { runWireGuard(profile) }
    }

    fun disconnect() {
        job?.cancel()
        job = null
        stopEngines()
        resetToDisconnected(error = null)
    }

    /** The user ended the tunnel outside the app (notification action, system VPN settings). */
    fun onExternalDisconnect() {
        job?.cancel()
        job = null
        wgActive = false
        resetToDisconnected(error = null)
    }

    /** Looks up the current public IP and country (ipwho.is, then ipapi.co) with a few retries. */
    fun refreshIp() {
        ipJob?.cancel()
        ipJob = scope.launch {
            _ip.value = IpState.Loading
            val info = withContext(Dispatchers.IO) { lookupIpWithRetry(if (_state.value.phase == Phase.CONNECTED) 5 else 3) }
            if (info == null) {
                _ip.value = IpState.Failed
                return@launch
            }
            val phase = _state.value.phase
            when (phase) {
                Phase.DISCONNECTED -> {
                    baselineIp = info.ip
                    _ip.value = IpState.Loaded(info, changed = null)
                }
                Phase.CONNECTED -> {
                    val base = baselineIp
                    _ip.value = IpState.Loaded(info, changed = base?.let { it != info.ip })
                }
                Phase.CONNECTING -> _ip.value = IpState.Idle
            }
        }
    }

    // ---- sessions --------------------------------------------------------------------------

    private fun startSession(block: suspend () -> Unit) {
        job?.cancel()
        job = scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                resetToDisconnected(ErrorKind.PROFILE_INVALID)
            }
        }
    }

    private suspend fun runRelaySession(label: SelectionLabel, queueFactory: () -> FailoverQueue) {
        stopWireGuardIfActive()
        var reconnects = 0
        while (true) {
            val queue = queueFactory()
            _state.value = ConnectionState(
                phase = Phase.CONNECTING,
                label = label,
                maxAttempts = queue.plannedAttempts,
                reconnecting = reconnects > 0,
            )
            if (!queue.hasNext) {
                resetToDisconnected(ErrorKind.NO_SERVERS)
                return
            }
            val server = tryQueue(label, queue)
            if (server == null) {
                OpenVpnEngine.stop(app)
                resetToDisconnected(ErrorKind.ALL_FAILED)
                return
            }
            onConnected(server.countryCode, server.ip)
            watchConnection()
            // watchConnection only returns when the engine ended on its own.
            if (!settings.autoReconnect || ++reconnects > MAX_RECONNECTS) {
                OpenVpnEngine.stop(app)
                resetToDisconnected(ErrorKind.CONNECTION_LOST)
                return
            }
            _traffic.value = Traffic()
            delay(RECONNECT_DELAY_MS)
        }
    }

    /** Tries relays in order; returns the one that connected, or null when all failed. */
    private suspend fun tryQueue(label: SelectionLabel, queue: FailoverQueue): VpnServer? {
        while (true) {
            val server = queue.next() ?: return null
            _state.value = _state.value.copy(
                label = label,
                countryCode = server.countryCode,
                serverIp = server.ip,
                attempt = queue.attemptsStarted,
                maxAttempts = queue.plannedAttempts,
                error = null,
            )
            val ok = try {
                attemptOpenVpn(
                    config = server.ovpnConfig,
                    name = flagName(server.countryCode, server.countryLong),
                    username = "",
                    password = "",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            if (ok) return server
            queue.markCurrentFailed()
        }
    }

    private suspend fun runCustomOpenVpn(profile: CustomProfile) {
        stopWireGuardIfActive()
        val label = SelectionLabel(null, profile.name, profile.name, isCustom = true)
        _state.value = ConnectionState(Phase.CONNECTING, label = label, attempt = 1, maxAttempts = 1)
        val ok = try {
            attemptOpenVpn(profile.content, "🔒 ${profile.name}", profile.username, profile.password)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            resetToDisconnected(ErrorKind.PROFILE_INVALID)
            return
        }
        if (!ok) {
            OpenVpnEngine.stop(app)
            resetToDisconnected(ErrorKind.ALL_FAILED)
            return
        }
        onConnected(null, null)
        watchConnection()
        OpenVpnEngine.stop(app)
        resetToDisconnected(ErrorKind.CONNECTION_LOST)
    }

    private suspend fun runWireGuard(profile: CustomProfile) {
        if (enginePhase != AttemptPolicy.Phase.ENDED) {
            OpenVpnEngine.stop(app)
            delay(800)
        }
        val label = SelectionLabel(null, profile.name, profile.name, isCustom = true)
        _state.value = ConnectionState(Phase.CONNECTING, label = label, attempt = 1, maxAttempts = 1)
        val plan = SplitTunnel.plan(settings.splitConfig, app.packageName)
        val conf = ProfileImporter.applyWireGuardSplit(profile.content, plan)
        try {
            withContext(Dispatchers.IO) { WireGuardEngine.up(app, conf) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            resetToDisconnected(ErrorKind.PROFILE_INVALID)
            return
        }
        wgActive = true
        onConnected(null, null)
        TunnelNotificationService.start(app)
        var lastRx = 0L
        var lastTx = 0L
        while (coroutineContext.isActive && wgActive) {
            delay(1000)
            val (rx, tx) = try {
                withContext(Dispatchers.IO) { WireGuardEngine.totals(app) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastRx to lastTx
            }
            _traffic.value = Traffic(
                downBps = (rx - lastRx).coerceAtLeast(0),
                upBps = (tx - lastTx).coerceAtLeast(0),
                totalIn = rx,
                totalOut = tx,
            )
            lastRx = rx
            lastTx = tx
        }
    }

    /**
     * Starts the engine with [config] and waits until the verdict of [AttemptPolicy] is final.
     * Returns true when the tunnel is up.
     */
    private suspend fun attemptOpenVpn(config: String, name: String, username: String, password: String): Boolean {
        val plan = SplitTunnel.plan(settings.splitConfig, app.packageName)
        val profile = OpenVpnEngine.buildProfile(
            context = app,
            ovpnText = config,
            displayName = name,
            plan = plan,
            persistTun = settings.killSwitch,
            username = username,
            password = password,
        )
        enginePhase = AttemptPolicy.Phase.WAITING
        OpenVpnEngine.start(app, profile, "CAPJI VPN")
        val startedAt = SystemClock.elapsedRealtime()
        while (true) {
            delay(POLL_MS)
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            when (AttemptPolicy.decide(elapsed, enginePhase)) {
                AttemptPolicy.Verdict.SUCCESS -> return true
                AttemptPolicy.Verdict.FAILED -> return false
                AttemptPolicy.Verdict.WAIT -> Unit
            }
        }
    }

    /** Suspends while the tunnel is up; returns when the engine ended without the user asking for it. */
    private suspend fun watchConnection() {
        while (true) {
            delay(1000)
            when (enginePhase) {
                AttemptPolicy.Phase.CONNECTED -> {
                    val s = _state.value
                    if (s.phase != Phase.CONNECTED) {
                        _state.value = s.copy(phase = Phase.CONNECTED, reconnecting = false)
                        refreshIp()
                    }
                }
                AttemptPolicy.Phase.WAITING, AttemptPolicy.Phase.SERVER_REPLIED -> {
                    val s = _state.value
                    if (s.phase == Phase.CONNECTED) _state.value = s.copy(phase = Phase.CONNECTING, reconnecting = true)
                }
                AttemptPolicy.Phase.ENDED, AttemptPolicy.Phase.AUTH_FAILED -> return
            }
        }
    }

    // ---- helpers ---------------------------------------------------------------------------

    private fun onConnected(countryCode: String?, serverIp: String?) {
        val s = _state.value
        _state.value = s.copy(
            phase = Phase.CONNECTED,
            countryCode = countryCode ?: s.countryCode,
            serverIp = serverIp ?: s.serverIp,
            reconnecting = false,
            error = null,
            connectedSinceElapsedMs = SystemClock.elapsedRealtime(),
        )
        if (countryCode != null) {
            settings.lastCountry = countryCode
            settings.lastServerIp = serverIp.orEmpty()
        }
        refreshIp()
    }

    private fun resetToDisconnected(error: ErrorKind?) {
        wgActive = false
        _traffic.value = Traffic()
        _state.value = ConnectionState(Phase.DISCONNECTED, label = _state.value.label, error = error)
        scope.launch {
            delay(1200)
            if (_state.value.phase == Phase.DISCONNECTED) refreshIp()
        }
    }

    private fun stopEngines() {
        if (wgActive) {
            wgActive = false
            scope.launch(Dispatchers.IO) {
                try {
                    WireGuardEngine.down(app)
                } catch (_: Exception) {
                }
            }
        }
        OpenVpnEngine.stop(app)
    }

    private suspend fun stopWireGuardIfActive() {
        if (!wgActive) return
        wgActive = false
        withContext(Dispatchers.IO) {
            try {
                WireGuardEngine.down(app)
            } catch (_: Exception) {
            }
        }
        delay(500)
    }

    /** Applies the engine state to the UI when no connect session is running (e.g. app restarted while VPN is on). */
    private fun syncWhenIdle(phase: AttemptPolicy.Phase) {
        if (job?.isActive == true || wgActive) return
        val s = _state.value
        when (phase) {
            AttemptPolicy.Phase.CONNECTED -> if (s.phase != Phase.CONNECTED) {
                val code = settings.lastCountry.ifEmpty { null }
                _state.value = s.copy(
                    phase = Phase.CONNECTED,
                    countryCode = code,
                    serverIp = settings.lastServerIp.ifEmpty { null },
                    connectedSinceElapsedMs = SystemClock.elapsedRealtime(),
                    label = s.label ?: code?.let {
                        SelectionLabel(it, Countries.nameEn(it), Countries.nameAr(it))
                    },
                )
                refreshIp()
            }
            AttemptPolicy.Phase.ENDED -> if (s.phase != Phase.DISCONNECTED) {
                _traffic.value = Traffic()
                _state.value = ConnectionState(Phase.DISCONNECTED, label = s.label)
                refreshIp()
            }
            else -> Unit
        }
    }

    private fun flagName(code: String, fallback: String): String =
        Countries.flag(code) + " " + Countries.displayName(code, isArabic(), fallback)

    private fun isArabic(): Boolean = when (settings.language) {
        SettingsStore.LANG_AR -> true
        SettingsStore.LANG_EN -> false
        else -> Locale.getDefault().language == "ar"
    }

    private fun lookupIpWithRetry(attempts: Int): IpInfo? {
        repeat(attempts) { i ->
            lookupIpOnce()?.let { return it }
            if (i < attempts - 1) Thread.sleep(1500)
        }
        return null
    }

    private fun lookupIpOnce(): IpInfo? {
        try {
            IpInfoParser.parseIpWho(HttpFetcher.get(IpInfoParser.PRIMARY_URL, 6_000, 8_000))?.let { return it }
        } catch (_: Exception) {
        }
        try {
            IpInfoParser.parseIpApi(HttpFetcher.get(IpInfoParser.FALLBACK_URL, 6_000, 8_000))?.let { return it }
        } catch (_: Exception) {
        }
        return null
    }

    companion object {
        private const val POLL_MS = 250L
        private const val MAX_RECONNECTS = 3
        private const val RECONNECT_DELAY_MS = 1_500L

        /** OpenVPNManagement.mBytecountInterval in the engine. */
        private const val BYTECOUNT_INTERVAL_S = 2L

        @Volatile
        private var instance: ConnectionManager? = null

        fun get(context: Context): ConnectionManager =
            instance ?: synchronized(this) {
                instance ?: ConnectionManager(context).also { instance = it }
            }

        /** The manager if it exists already (never creates one). */
        fun peek(): ConnectionManager? = instance
    }
}
