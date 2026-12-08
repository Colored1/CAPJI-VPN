package com.capji.vpn.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

/**
 * "Hedged" fallback chain: item 0 starts immediately; item *i* starts as soon as *i* earlier
 * attempts have failed, or after `i * staggerMs` at the latest, whichever comes first.
 * The first attempt that returns a non-null value wins and the others are cancelled.
 *
 * Losers are cancelled in a detached scope and not awaited, so a slow, blocking socket read in a
 * losing attempt never delays the winner. Returns null when every attempt failed.
 */
suspend fun <S, T : Any> raceFirst(
    items: List<S>,
    staggerMs: Long,
    attempt: suspend (S) -> T?,
): Pair<S, T>? {
    if (items.isEmpty()) return null
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val failed = AtomicInteger(0)
    val results = Channel<Pair<S, T>?>(items.size)
    try {
        items.forEachIndexed { index, item ->
            scope.launch {
                if (index > 0) {
                    withTimeoutOrNull(index * staggerMs) {
                        while (failed.get() < index) delay(15)
                    }
                }
                val value = try {
                    attempt(item)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (value == null) failed.incrementAndGet()
                results.send(value?.let { item to it })
            }
        }
        repeat(items.size) {
            val result = results.receive()
            if (result != null) return result
        }
        return null
    } finally {
        scope.cancel()
    }
}
