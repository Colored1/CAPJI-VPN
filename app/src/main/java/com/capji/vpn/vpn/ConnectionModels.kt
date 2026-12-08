package com.capji.vpn.vpn

import com.capji.vpn.data.IpInfo

enum class Phase { DISCONNECTED, CONNECTING, CONNECTED }

enum class ErrorKind {
    /** Every relay of the chosen country failed or timed out. */
    ALL_FAILED,
    /** The server list is empty. */
    NO_SERVERS,
    /** The tunnel dropped and auto-reconnect gave up (or is off). */
    CONNECTION_LOST,
    /** The imported profile could not be started. */
    PROFILE_INVALID,
}

/** What the user asked to connect to, for display. */
data class SelectionLabel(
    val countryCode: String?,
    val nameEn: String,
    val nameAr: String,
    val isFastest: Boolean = false,
    val isCustom: Boolean = false,
)

data class ConnectionState(
    val phase: Phase = Phase.DISCONNECTED,
    val label: SelectionLabel? = null,
    /** Country of the relay currently tried / connected (may differ from [label] for "fastest"). */
    val countryCode: String? = null,
    val serverIp: String? = null,
    val attempt: Int = 0,
    val maxAttempts: Int = 0,
    val reconnecting: Boolean = false,
    val error: ErrorKind? = null,
    /** SystemClock.elapsedRealtime() when the tunnel came up, 0 when not connected. */
    val connectedSinceElapsedMs: Long = 0L,
)

data class Traffic(
    val downBps: Long = 0,
    val upBps: Long = 0,
    val totalIn: Long = 0,
    val totalOut: Long = 0,
) {
    val totalBytes: Long get() = totalIn + totalOut
}

sealed interface IpState {
    data object Idle : IpState
    data object Loading : IpState
    /** [changed] is true when the address differs from the one seen before connecting; null when unknown. */
    data class Loaded(val info: IpInfo, val changed: Boolean?) : IpState
    data object Failed : IpState
}
