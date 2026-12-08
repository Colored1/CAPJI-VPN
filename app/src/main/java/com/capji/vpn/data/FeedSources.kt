package com.capji.vpn.data

/** One place the VPNGate-format CSV can be downloaded from. */
data class FeedSource(val name: String, val url: String, val kind: Kind) {
    enum class Kind { CUSTOM, MIRROR, OFFICIAL }
}

object FeedSources {

    /** The project's own mirror, refreshed every 30 minutes by .github/workflows/mirror-servers.yml. */
    const val MIRROR_REPO = "Colored1/CAPJI-VPN"
    const val MIRROR_BRANCH = "data"
    const val MIRROR_FILE = "vpngate.csv"

    /**
     * Ordered by how likely they are to work behind a national filter: GitHub and jsDelivr
     * (large shared hosts that are rarely blocked) first, VPNGate itself last.
     */
    fun defaults(): List<FeedSource> = listOf(
        FeedSource("github-raw", "https://raw.githubusercontent.com/$MIRROR_REPO/$MIRROR_BRANCH/$MIRROR_FILE", FeedSource.Kind.MIRROR),
        FeedSource("jsdelivr", "https://cdn.jsdelivr.net/gh/$MIRROR_REPO@$MIRROR_BRANCH/$MIRROR_FILE", FeedSource.Kind.MIRROR),
        FeedSource("github-raw-alt", "https://github.com/$MIRROR_REPO/raw/$MIRROR_BRANCH/$MIRROR_FILE", FeedSource.Kind.MIRROR),
        FeedSource("jsdelivr-fastly", "https://fastly.jsdelivr.net/gh/$MIRROR_REPO@$MIRROR_BRANCH/$MIRROR_FILE", FeedSource.Kind.MIRROR),
        FeedSource("jsdelivr-gcore", "https://gcore.jsdelivr.net/gh/$MIRROR_REPO@$MIRROR_BRANCH/$MIRROR_FILE", FeedSource.Kind.MIRROR),
        FeedSource("vpngate-https", "https://www.vpngate.net/api/iphone/", FeedSource.Kind.OFFICIAL),
        FeedSource("vpngate-http", "http://www.vpngate.net/api/iphone/", FeedSource.Kind.OFFICIAL),
    )

    /** The user's own feed (if any) is tried first, then the defaults. */
    fun all(customUrl: String?): List<FeedSource> {
        val custom = customUrl?.trim().orEmpty()
        return if (custom.isEmpty()) defaults()
        else listOf(FeedSource("custom", custom, FeedSource.Kind.CUSTOM)) + defaults()
    }
}

/** Validation of the feed URL typed in Settings. */
object FeedUrl {
    sealed interface Result {
        data class Ok(val url: String) : Result
        data object Empty : Result
        data object Invalid : Result
    }

    const val MAX_LENGTH = 500

    /** Only https is accepted: the app blocks cleartext traffic except to vpngate.net. */
    fun validate(raw: String): Result {
        val text = raw.trim()
        if (text.isEmpty()) return Result.Empty
        if (text.length > MAX_LENGTH || text.any { it.isWhitespace() }) return Result.Invalid
        val uri = try {
            java.net.URI(text)
        } catch (_: Exception) {
            return Result.Invalid
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return Result.Invalid
        val host = uri.host ?: return Result.Invalid
        if (!host.contains('.')) return Result.Invalid
        return Result.Ok(text)
    }
}
