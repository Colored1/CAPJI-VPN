package com.capji.vpn.data

/** One public relay from the VPNGate directory. */
data class VpnServer(
    val hostName: String,
    val ip: String,
    /** VPNGate quality score (higher is better). */
    val score: Long,
    /** Latency in ms, or [UNKNOWN_PING] when VPNGate does not know it. */
    val pingMs: Int,
    /** Line speed in bits per second. */
    val speedBps: Long,
    val countryLong: String,
    /** Upper-case ISO 3166-1 alpha-2 code. */
    val countryCode: String,
    val sessions: Int,
    /** Decoded OpenVPN configuration text (the .ovpn file contents). */
    val ovpnConfig: String,
) {
    val speedMbps: Double get() = speedBps / 1_000_000.0

    val hasPing: Boolean get() = pingMs >= 0

    companion object {
        const val UNKNOWN_PING = -1
    }
}

/** A custom profile the user imported from a file (.ovpn or WireGuard .conf). */
data class CustomProfile(
    val id: String,
    val name: String,
    val kind: Kind,
    val content: String,
    val username: String = "",
    val password: String = "",
) {
    enum class Kind { OPENVPN, WIREGUARD }
}
