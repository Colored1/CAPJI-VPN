package com.capji.vpn.ui

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.ImageBitmap
import com.capji.vpn.data.AppEntry
import com.capji.vpn.data.CustomProfile
import com.capji.vpn.data.SplitConfig
import com.capji.vpn.data.SplitMode
import com.capji.vpn.vpn.ErrorKind
import com.capji.vpn.vpn.IpState
import com.capji.vpn.vpn.Phase
import com.capji.vpn.vpn.Traffic

/** What the user picked on the Countries tab. */
sealed interface Target {
    data object Fastest : Target
    data class Country(val code: String) : Target
    data class Custom(val name: String) : Target
}

data class HomeUiState(
    val phase: Phase = Phase.DISCONNECTED,
    val reconnecting: Boolean = false,
    val error: ErrorKind? = null,
    val attempt: Int = 0,
    val maxAttempts: Int = 0,
    /** Country of the relay currently tried or connected, when known. */
    val relayCode: String? = null,
    val target: Target = Target.Fastest,
    val ip: IpState = IpState.Idle,
    val traffic: Traffic = Traffic(),
    val connectedSinceElapsedMs: Long = 0L,
    val splitCount: Int = 0,
    val splitMode: SplitMode = SplitMode.BYPASS_SELECTED,
    val killSwitch: Boolean = true,
)

data class UserPrefs(
    val language: String,
    val killSwitch: Boolean,
    val autoReconnect: Boolean,
    val split: SplitConfig,
    val selection: String,
    val profiles: List<CustomProfile>,
    val customFeedUrl: String = "",
)

data class AppUi(val entry: AppEntry, val icon: ImageBitmap?)

data class AppsUiState(
    val loading: Boolean = true,
    val apps: List<AppUi> = emptyList(),
)

sealed interface DialogState {
    data object Disclosure : DialogState
    data class Credentials(val profileId: String, val profileName: String) : DialogState
}

/** One-shot requests from the ViewModel to the Activity. */
sealed interface UiEvent {
    data class Message(@StringRes val resId: Int) : UiEvent
    data class LaunchVpnConsent(val intent: Intent) : UiEvent
    data object RequestNotifications : UiEvent
    data object PickProfileFile : UiEvent
    data object OpenAlwaysOnSettings : UiEvent
    data class OpenUrl(val url: String) : UiEvent
    data object Recreate : UiEvent
}
