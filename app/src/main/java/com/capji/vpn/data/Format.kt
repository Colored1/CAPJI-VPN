package com.capji.vpn.data

import java.util.Locale

/** Number formatting for the dashboard. Always Western digits so "00:00:00" looks the same in every language. */
object Format {

    /** 0 -> "0 KB/s", 2048 -> "2 KB/s", 1_572_864 -> "1.5 MB/s" */
    fun speed(bytesPerSecond: Long): String {
        val b = bytesPerSecond.coerceAtLeast(0)
        return when {
            b < 1024L * 1024L -> String.format(Locale.US, "%d KB/s", b / 1024L)
            else -> String.format(Locale.US, "%.1f MB/s", b / (1024.0 * 1024.0))
        }
    }

    /** Session data: "0 MB", "12.3 MB", "1.25 GB". */
    fun dataMb(bytes: Long): String {
        val b = bytes.coerceAtLeast(0)
        val mb = b / (1024.0 * 1024.0)
        return if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0)
        else String.format(Locale.US, "%.1f MB", mb)
    }

    /** 3725 -> "01:02:05" */
    fun duration(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    }

    fun mbps(value: Double): String = String.format(Locale.US, "%.1f Mbps", value)

    fun pingMs(ping: Int): String = if (ping >= 0) "$ping ms" else "— ms"
}

/** Signal quality used for the colour-coded bars (green / amber / red). */
enum class SignalLevel(val bars: Int) {
    EXCELLENT(4), GOOD(3), FAIR(2), POOR(1), UNKNOWN(0);

    companion object {
        fun fromPing(pingMs: Int): SignalLevel = when {
            pingMs < 0 -> UNKNOWN
            pingMs < 60 -> EXCELLENT
            pingMs < 120 -> GOOD
            pingMs < 250 -> FAIR
            else -> POOR
        }
    }

    /** green / amber / red bucket for colouring. */
    val color: SignalColor
        get() = when (this) {
            EXCELLENT, GOOD -> SignalColor.GREEN
            FAIR -> SignalColor.AMBER
            POOR -> SignalColor.RED
            UNKNOWN -> SignalColor.GRAY
        }
}

enum class SignalColor { GREEN, AMBER, RED, GRAY }
