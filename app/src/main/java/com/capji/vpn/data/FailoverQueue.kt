package com.capji.vpn.data

/**
 * Ordered list of relays to try for one connection request.
 * When a relay fails or times out the caller asks for [next] and moves on to the following one,
 * so the user stays in the same flow (and the same country) without touching anything.
 */
class FailoverQueue(servers: List<VpnServer>, val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS) {

    private val pending = ArrayDeque<VpnServer>(servers.distinctBy { it.ip + "|" + it.hostName })
    private val failed = ArrayList<VpnServer>()
    private var current: VpnServer? = null
    private var started = 0

    /** Number of relays handed out so far. */
    val attemptsStarted: Int get() = started

    val failedServers: List<VpnServer> get() = failed

    val currentServer: VpnServer? get() = current

    val hasNext: Boolean get() = pending.isNotEmpty() && started < maxAttempts

    /** Total number of attempts this queue can still make or has made (bounded by [maxAttempts]). */
    val plannedAttempts: Int get() = minOf(maxAttempts, started + pending.size)

    /** Hands out the next relay to try, or null when the queue is exhausted. */
    fun next(): VpnServer? {
        if (!hasNext) {
            current = null
            return null
        }
        val server = pending.removeFirst()
        current = server
        started++
        return server
    }

    /** Records that [currentServer] did not work. */
    fun markCurrentFailed() {
        current?.let { failed.add(it) }
        current = null
    }

    companion object {
        const val DEFAULT_MAX_ATTEMPTS = 6

        /** Queue for a chosen country: its relays, best first. */
        fun forCountry(group: CountryGroup, maxAttempts: Int = DEFAULT_MAX_ATTEMPTS) =
            FailoverQueue(group.servers, maxAttempts)

        /** Queue for "fastest country": interleaved best relays of the quickest countries. */
        fun forFastest(groups: List<CountryGroup>, maxAttempts: Int = DEFAULT_MAX_ATTEMPTS) =
            FailoverQueue(CountryDirectory.fastestQueue(groups, maxAttempts + 2), maxAttempts)
    }
}

/** Timing rules for one connection attempt. */
object AttemptPolicy {
    /** A relay that has not answered at all after this long is abandoned. */
    const val NO_REPLY_TIMEOUT_MS = 8_000L

    /** A relay that answered (TLS/auth started) may take a little longer to finish. */
    const val HARD_TIMEOUT_MS = 18_000L

    /** Ignore "not connected" notifications this long after starting: they belong to the previous tunnel. */
    const val STALE_EVENT_GRACE_MS = 3_000L

    enum class Phase { WAITING, SERVER_REPLIED, CONNECTED, ENDED, AUTH_FAILED }

    enum class Verdict { WAIT, SUCCESS, FAILED }

    fun decide(elapsedMs: Long, phase: Phase): Verdict = when (phase) {
        Phase.CONNECTED -> Verdict.SUCCESS
        Phase.AUTH_FAILED -> Verdict.FAILED
        Phase.ENDED -> if (elapsedMs >= STALE_EVENT_GRACE_MS) Verdict.FAILED else Verdict.WAIT
        Phase.WAITING -> if (elapsedMs >= NO_REPLY_TIMEOUT_MS) Verdict.FAILED else Verdict.WAIT
        Phase.SERVER_REPLIED -> if (elapsedMs >= HARD_TIMEOUT_MS) Verdict.FAILED else Verdict.WAIT
    }
}
