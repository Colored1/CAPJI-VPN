package com.capji.vpn.vpn

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream

/** WireGuard backend for imported WireGuard `.conf` profiles (official wireguard-android tunnel library). */
object WireGuardEngine {

    @Volatile
    var onTunnelState: ((Tunnel.State) -> Unit)? = null

    private var backend: GoBackend? = null

    private val tunnel = object : Tunnel {
        override fun getName(): String = "capji"
        override fun onStateChange(newState: Tunnel.State) {
            onTunnelState?.invoke(newState)
        }
    }

    @Synchronized
    private fun backend(context: Context): GoBackend =
        backend ?: GoBackend(context.applicationContext).also { backend = it }

    /** Brings the tunnel up. Blocking: call from a background dispatcher. */
    fun up(context: Context, confText: String) {
        val config = Config.parse(ByteArrayInputStream(confText.toByteArray(Charsets.UTF_8)))
        backend(context).setState(tunnel, Tunnel.State.UP, config)
    }

    /** Brings the tunnel down. Blocking: call from a background dispatcher. */
    fun down(context: Context) {
        backend(context).setState(tunnel, Tunnel.State.DOWN, null)
    }

    /** (received, sent) bytes since the tunnel came up. */
    fun totals(context: Context): Pair<Long, Long> {
        val stats = backend(context).getStatistics(tunnel)
        return stats.totalRx() to stats.totalTx()
    }
}
