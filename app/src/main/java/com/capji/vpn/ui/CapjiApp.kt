package com.capji.vpn.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.capji.vpn.R
import com.capji.vpn.ui.screens.AppsScreen
import com.capji.vpn.ui.screens.CountryScreen
import com.capji.vpn.ui.screens.CredentialsDialog
import com.capji.vpn.ui.screens.DisclosureDialog
import com.capji.vpn.ui.screens.HomeScreen
import com.capji.vpn.ui.screens.SettingsScreen
import com.capji.vpn.ui.theme.CapjiColors
import com.capji.vpn.vpn.Phase
import kotlinx.coroutines.delay

private enum class MainTab(val label: Int, val icon: ImageVector) {
    HOME(R.string.nav_home, Icons.Filled.VerifiedUser),
    COUNTRIES(R.string.nav_countries, Icons.Filled.Public),
    APPS(R.string.nav_apps, Icons.Filled.Apps),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings),
}

@Composable
fun CapjiApp(vm: MainViewModel, versionName: String) {
    val home by vm.home.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val groups by vm.serverGroups.collectAsStateWithLifecycle()
    val status by vm.serverStatus.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val dialog by vm.dialog.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(MainTab.HOME.ordinal) }

    LaunchedEffect(tab) {
        if (tab == MainTab.APPS.ordinal) vm.ensureAppsLoaded()
    }

    val elapsed by produceState(0L, home.phase, home.connectedSinceElapsedMs) {
        while (true) {
            value = if (home.phase == Phase.CONNECTED && home.connectedSinceElapsedMs > 0L) {
                (SystemClock.elapsedRealtime() - home.connectedSinceElapsedMs) / 1000L
            } else {
                0L
            }
            delay(500)
        }
    }

    Scaffold(
        containerColor = CapjiColors.Bg,
        bottomBar = {
            NavigationBar(containerColor = CapjiColors.Card) {
                MainTab.entries.forEach { entry ->
                    NavigationBarItem(
                        selected = tab == entry.ordinal,
                        onClick = { tab = entry.ordinal },
                        icon = { Icon(entry.icon, contentDescription = null) },
                        label = { Text(stringResource(entry.label), fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CapjiColors.Cyan,
                            selectedTextColor = CapjiColors.Cyan,
                            indicatorColor = CapjiColors.Cyan.copy(alpha = 0.16f),
                            unselectedIconColor = CapjiColors.TextDim,
                            unselectedTextColor = CapjiColors.TextDim,
                        ),
                        modifier = Modifier.testTag("tab_${entry.name.lowercase()}"),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (MainTab.entries[tab]) {
                MainTab.HOME -> HomeScreen(
                    state = home,
                    elapsedSeconds = elapsed,
                    onPower = vm::onPowerClicked,
                    onOpenCountries = { tab = MainTab.COUNTRIES.ordinal },
                    onOpenApps = { tab = MainTab.APPS.ordinal },
                    onToggleKillSwitch = vm::setKillSwitch,
                    onRefreshIp = vm::refreshIp,
                )
                MainTab.COUNTRIES -> CountryScreen(
                    groups = groups,
                    status = status,
                    selection = prefs.selection,
                    onSelectAuto = {
                        tab = MainTab.HOME.ordinal
                        vm.onAutoChosen()
                    },
                    onSelectCountry = { group ->
                        tab = MainTab.HOME.ordinal
                        vm.onCountryChosen(group.code)
                    },
                    onRefresh = vm::refreshServers,
                )
                MainTab.APPS -> AppsScreen(
                    loading = apps.loading,
                    apps = apps.apps,
                    config = prefs.split,
                    ownPackage = vm.ownPackage,
                    onMode = vm::setSplitMode,
                    onToggle = vm::toggleSplitApp,
                    onClear = vm::clearSplit,
                )
                MainTab.SETTINGS -> SettingsScreen(
                    prefs = prefs,
                    versionName = versionName,
                    onLanguage = vm::setLanguage,
                    onKillSwitch = vm::setKillSwitch,
                    onAutoReconnect = vm::setAutoReconnect,
                    onAlwaysOn = vm::openAlwaysOnSettings,
                    onImport = vm::requestImport,
                    onConnectProfile = { profile ->
                        tab = MainTab.HOME.ordinal
                        vm.onProfileChosen(profile)
                    },
                    onDeleteProfile = vm::deleteProfile,
                    onPrivacy = vm::openPrivacyPolicy,
                    onSaveFeed = vm::setCustomFeed,
                )
            }
        }
    }

    when (val d = dialog) {
        DialogState.Disclosure -> DisclosureDialog(
            onAccept = vm::onDisclosureAccepted,
            onCancel = vm::onDisclosureDismissed,
        )
        is DialogState.Credentials -> CredentialsDialog(
            profileName = d.profileName,
            onConfirm = { user, pass -> vm.onCredentials(d.profileId, user, pass) },
            onCancel = vm::onCredentialsDismissed,
        )
        null -> Unit
    }
}
