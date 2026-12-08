package com.capji.vpn.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

class SourceRaceTest {

    @Test
    fun firstSuccessWinsAndFailuresAdvanceImmediately() = runBlocking {
        val order = CopyOnWriteArrayList<Int>()
        val started = System.currentTimeMillis()
        val result = raceFirst(listOf(1, 2, 3, 4), staggerMs = 10_000) { n ->
            order.add(n)
            if (n < 3) throw IOException("blocked") else "ok$n"
        }
        assertEquals(3 to "ok3", result)
        assertEquals(listOf(1, 2, 3), order.toList())
        assertTrue(System.currentTimeMillis() - started < 5_000) // never waited for the 10 s stagger
    }

    @Test
    fun aSlowItemIsOvertakenAfterTheStagger() = runBlocking {
        val started = System.currentTimeMillis()
        val result = raceFirst(listOf("slow", "fast"), staggerMs = 100) { name ->
            if (name == "slow") {
                Thread.sleep(15_000)
                "late"
            } else {
                "quick"
            }
        }
        assertEquals("fast" to "quick", result)
        assertTrue(System.currentTimeMillis() - started < 5_000)
    }

    @Test
    fun returnsNullWhenEverythingFails() = runBlocking {
        val result = raceFirst(listOf(1, 2, 3), staggerMs = 10) { _ -> null as String? }
        assertNull(result)
        assertNull(raceFirst(emptyList<Int>(), 10) { "x" })
    }
}
