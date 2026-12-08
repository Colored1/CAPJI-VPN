package com.capji.vpn.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.capji.vpn.R
import com.capji.vpn.data.AppEntry
import com.capji.vpn.data.CustomProfile
import com.capji.vpn.data.FailoverQueue
import com.capji.vpn.data.ProfileImporter
import com.capji.vpn.data.FeedSources
import com.capji.vpn.data.ServerRepository
import com.capji.vpn.data.SettingsStore
import com.capji.vpn.data.SplitConfig
import com.capji.vpn.data.SplitMode
import com.capji.vpn.data.SplitTunnel
import com.capji.vpn.vpn.ConnectionManager
import com.capji.vpn.vpn.ConnectionState
import com.capji.vpn.vpn.IpState
import com.capji.vpn.vpn.Phase
import com.capji.vpn.vpn.SelectionLabel
import com.capji.vpn.vpn.Traffic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val settings = SettingsStore(app)
    private val repo = ServerRepository(
        cacheFile = File(app.filesDir, "vpngate_servers.csv"),
        sources = { FeedSources.all(settings.customFeedUrl) },
        bundled = { readBundledServers(app) },
    )
    private val manager = ConnectionManager.get(app)

    val ownPackage: String = app.packageName
    val serverGroups = repo.groups
    val serverStatus = repo.status

    private val _prefs = MutableStateFlow(readPrefs())
    val prefs: StateFlow<UserPrefs> = _prefs.asStateFlow()

    /** True while the server list is being fetched before the first connection attempt. */
    private val starting = MutableStateFlow(false)

    private val _dialog = MutableStateFlow<DialogState?>(null)
    val dialog: StateFlow<DialogState?> = _dialog.asStateFlow()

    private val _apps = MutableStateFlow(AppsUiState())
    val apps: StateFlow<AppsUiState> = _apps.asStateFlow()
    private var appsRequested = false

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    private var pendingConsent: Intent? = null
    private var startJob: Job? = null

    val home: StateFlow<HomeUiState> = combine(
        manager.state, manager.traffic, manager.ip, _prefs, starting,
    ) { state, traffic, ip, prefs, preparing ->
        buildHome(state, traffic, ip, prefs, preparing)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = buildHome(manager.state.value, manager.traffic.value, manager.ip.value, _prefs.value, false),
    )

    init {
        viewModelScope.launch { repo.load() }
        if (manager.state.value.phase == Phase.DISCONNECTED) manager.refreshIp()
    }

    // ---- dashboard -------------------------------------------------------------------------

    private fun buildHome(
        state: ConnectionState,
        traffic: Traffic,
        ip: IpState,
        prefs: UserPrefs,
        preparing: Boolean,
    ): HomeUiState {
        val phase = if (state.phase == Phase.DISCONNECTED && preparing) Phase.CONNECTING else state.phase
        val selection = prefs.selection
        val target = when {
            selection == SettingsStore.SEL_AUTO -> Target.Fastest
            selection.startsWith(SettingsStore.CUSTOM_PREFIX) -> Target.Custom(
                prefs.profiles.firstOrNull { SettingsStore.customSelection(it.id) == selection }?.name ?: "—",
            )
            else -> Target.Country(selection)
        }
        return HomeUiState(
            phase = phase,
            reconnecting = state.reconnecting,
            error = state.error,
            attempt = state.attempt,
            maxAttempts = state.maxAttempts,
            relayCode = state.countryCode,
            target = target,
            ip = ip,
            traffic = traffic,
            connectedSinceElapsedMs = state.connectedSinceElapsedMs,
            splitCount = SplitTunnel.summaryCount(prefs.split, ownPackage),
            splitMode = prefs.split.mode,
            killSwitch = prefs.killSwitch,
        )
    }

    private fun readPrefs() = UserPrefs(
        language = settings.language,
        killSwitch = settings.killSwitch,
        autoReconnect = settings.autoReconnect,
        split = settings.splitConfig,
        selection = settings.selection,
        profiles = settings.customProfiles(),
        customFeedUrl = settings.customFeedUrl,
    )

    private fun refreshPrefs() {
        _prefs.value = readPrefs()
    }

    private fun send(event: UiEvent) {
        _events.trySend(event)
    }

    // ---- connect flow ----------------------------------------------------------------------

    fun onPowerClicked() {
        if (home.value.phase == Phase.DISCONNECTED) beginConnect() else cancelConnect()
    }

    private fun cancelConnect() {
        startJob?.cancel()
        starting.value = false
        manager.disconnect()
    }

    private fun beginConnect() {
        if (manager.state.value.phase != Phase.DISCONNECTED || starting.value) return
        val consent = VpnService.prepare(app)
        pendingConsent = consent
        if (!settings.disclosureAccepted || consent != null) {
            _dialog.value = DialogState.Disclosure
        } else {
            startConnect()
        }
    }

    fun onDisclosureAccepted() {
        settings.disclosureAccepted = true
        _dialog.value = null
        val consent = pendingConsent ?: VpnService.prepare(app)
        pendingConsent = null
        if (consent != null) send(UiEvent.LaunchVpnConsent(consent)) else startConnect()
    }

    fun onDisclosureDismissed() {
        _dialog.value = null
        pendingConsent = null
    }

    fun onVpnConsentResult(granted: Boolean) {
        if (granted) startConnect() else send(UiEvent.Message(R.string.permission_denied))
    }

    private fun startConnect() {
        send(UiEvent.RequestNotifications)
        val selection = _prefs.value.selection
        startJob?.cancel()
        startJob = viewModelScope.launch {
            if (selection.startsWith(SettingsStore.CUSTOM_PREFIX)) {
                connectCustom(selection.removePrefix(SettingsStore.CUSTOM_PREFIX))
            } else {
                connectRelays(selection)
            }
        }
    }

    private suspend fun connectRelays(selection: String) {
        if (repo.groups.value.isEmpty()) {
            starting.value = true
            try {
                repo.load(force = true)
            } finally {
                starting.value = false
            }
        }
        val groups = repo.groups.value
        if (groups.isEmpty()) {
            manager.connectRelays(fastestLabel()) { FailoverQueue(emptyList()) }
            return
        }
        if (selection == SettingsStore.SEL_AUTO) {
            manager.connectRelays(fastestLabel()) { FailoverQueue.forFastest(repo.groups.value) }
            return
        }
        val group = repo.group(selection)
        if (group == null) {
            send(UiEvent.Message(R.string.err_country_unavailable))
            return
        }
        val label = SelectionLabel(group.code, group.nameEn, group.nameAr)
        manager.connectRelays(label) {
            repo.group(group.code)?.let { FailoverQueue.forCountry(it) } ?: FailoverQueue(emptyList())
        }
    }

    private fun fastestLabel() = SelectionLabel(
        countryCode = null,
        nameEn = "Fastest country",
        nameAr = "أسرع دولة تلقائياً",
        isFastest = true,
    )

    private fun connectCustom(id: String) {
        val profile = settings.customProfile(id)
        if (profile == null) {
            send(UiEvent.Message(R.string.err_profile))
            return
        }
        when (profile.kind) {
            CustomProfile.Kind.WIREGUARD -> manager.connectWireGuard(profile)
            CustomProfile.Kind.OPENVPN ->
                if (ProfileImporter.requiresCredentials(profile.content) && profile.username.isBlank()) {
                    _dialog.value = DialogState.Credentials(profile.id, profile.name)
                } else {
                    manager.connectCustomOpenVpn(profile)
                }
        }
    }

    fun onCredentials(profileId: String, username: String, password: String) {
        _dialog.value = null
        val profile = settings.customProfile(profileId) ?: return
        val updated = profile.copy(username = username, password = password)
        settings.saveCustomProfile(updated)
        refreshPrefs()
        manager.connectCustomOpenVpn(updated)
    }

    fun onCredentialsDismissed() {
        _dialog.value = null
    }

    // ---- selection -------------------------------------------------------------------------

    fun onAutoChosen() = chooseAndConnect(SettingsStore.SEL_AUTO)

    fun onCountryChosen(code: String) = chooseAndConnect(code.uppercase())

    fun onProfileChosen(profile: CustomProfile) = chooseAndConnect(SettingsStore.customSelection(profile.id))

    private fun chooseAndConnect(selection: String) {
        settings.selection = selection
        refreshPrefs()
        startJob?.cancel()
        starting.value = false
        if (manager.state.value.phase != Phase.DISCONNECTED) manager.disconnect()
        beginConnect()
    }

    fun refreshServers() {
        viewModelScope.launch { repo.load(force = true) }
    }

    fun refreshIp() = manager.refreshIp()

    // ---- settings --------------------------------------------------------------------------

    fun setLanguage(language: String) {
        if (settings.language == language) return
        settings.language = language
        refreshPrefs()
        send(UiEvent.Recreate)
    }

    fun setKillSwitch(on: Boolean) {
        settings.killSwitch = on
        refreshPrefs()
    }

    fun setAutoReconnect(on: Boolean) {
        settings.autoReconnect = on
        refreshPrefs()
    }

    /** Saves the custom feed URL (blank = none) and reloads the list from the new set of sources. */
    fun setCustomFeed(url: String) {
        settings.customFeedUrl = url.trim()
        refreshPrefs()
        viewModelScope.launch { repo.load(force = true) }
    }

    fun openAlwaysOnSettings() = send(UiEvent.OpenAlwaysOnSettings)

    fun openPrivacyPolicy() = send(UiEvent.OpenUrl(PRIVACY_POLICY_URL))

    fun requestImport() = send(UiEvent.PickProfileFile)

    fun deleteProfile(profile: CustomProfile) {
        settings.deleteCustomProfile(profile.id)
        refreshPrefs()
    }

    fun onFilePicked(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { readProfile(uri) }
            when (result) {
                null -> send(UiEvent.Message(R.string.import_read_error))
                is ProfileImporter.Result.Invalid -> send(
                    UiEvent.Message(
                        when (result.reason) {
                            ProfileImporter.Reason.EMPTY -> R.string.import_empty
                            ProfileImporter.Reason.UNSUPPORTED_FORMAT -> R.string.import_unsupported
                            ProfileImporter.Reason.TOO_LARGE -> R.string.import_too_large
                            ProfileImporter.Reason.WIREGUARD_INCOMPLETE -> R.string.import_wg_incomplete
                        },
                    ),
                )
                is ProfileImporter.Result.Ok -> {
                    settings.saveCustomProfile(result.profile)
                    refreshPrefs()
                    send(UiEvent.Message(R.string.import_ok))
                }
            }
        }
    }

    private fun readProfile(uri: Uri): ProfileImporter.Result? = try {
        val resolver = app.contentResolver
        var name = "profile"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) c.getString(idx)?.let { name = it }
            }
        }
        val text = resolver.openInputStream(uri)?.use { readLimited(it, ProfileImporter.MAX_BYTES + 1) }
        if (text == null) null
        else ProfileImporter.parse(name, text, UUID.randomUUID().toString().take(8))
    } catch (_: Exception) {
        null
    }

    private fun readLimited(stream: InputStream, maxChars: Int): String {
        val reader = InputStreamReader(stream, Charsets.UTF_8)
        val sb = StringBuilder()
        val buf = CharArray(8192)
        while (sb.length < maxChars) {
            val n = reader.read(buf, 0, minOf(buf.size, maxChars - sb.length))
            if (n < 0) break
            sb.append(buf, 0, n)
        }
        return sb.toString()
    }

    // ---- split tunneling -------------------------------------------------------------------

    fun ensureAppsLoaded() {
        if (appsRequested) return
        appsRequested = true
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { loadInstalledApps() }
            _apps.value = AppsUiState(loading = false, apps = list)
        }
    }

    private fun loadInstalledApps(): List<AppUi> {
        val pm = app.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val infos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            pm.queryIntentActivities(intent, 0)
        }
        return infos.asSequence()
            .map { it.activityInfo }
            .distinctBy { it.packageName }
            .map { info ->
                val flags = info.applicationInfo.flags
                val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val icon = try {
                    info.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
                } catch (_: Exception) {
                    null
                }
                AppUi(AppEntry(info.packageName, info.loadLabel(pm).toString(), isSystem), icon)
            }
            .toList()
    }

    fun setSplitMode(mode: SplitMode) {
        settings.splitConfig = settings.splitConfig.copy(mode = mode)
        refreshPrefs()
    }

    fun toggleSplitApp(packageName: String) {
        settings.splitConfig = SplitTunnel.toggle(settings.splitConfig, packageName)
        refreshPrefs()
    }

    fun clearSplit() {
        settings.splitConfig = SplitConfig(mode = settings.splitConfig.mode)
        refreshPrefs()
    }

    companion object {
        const val PRIVACY_POLICY_URL = "https://github.com/Colored1/CAPJI-VPN/blob/main/PRIVACY_POLICY.md"
    }
}

/** The starter pack shipped inside the APK (assets/starter_servers.csv); null if it is missing. */
private fun readBundledServers(app: Application): String? =
    try {
        app.assets.open("starter_servers.csv").bufferedReader(Charsets.UTF_8).use { it.readText() }
    } catch (_: Exception) {
        null
    }
