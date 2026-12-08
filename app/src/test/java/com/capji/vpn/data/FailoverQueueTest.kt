package com.capji.vpn.data

import com.capji.vpn.data.AttemptPolicy.Phase
import com.capji.vpn.data.AttemptPolicy.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FailoverQueueTest {

    private val groups = CountryDirectory.groupByCountry(VpnGateParser.parse(TestData.csv).servers)
    private val jp = groups.first { it.code == "JP" }

    @Test
    fun countryQueueHandsOutServersBestFirstThenFailsOver() {
        val q = FailoverQueue.forCountry(jp)
        assertEquals("jp1", q.next()!!.hostName)
        q.markCurrentFailed()
        assertEquals("jp3", q.next()!!.hostName) // automatic next relay of the SAME country
        q.markCurrentFailed()
        assertEquals("jp2", q.next()!!.hostName)
        q.markCurrentFailed()
        assertNull(q.next())
        assertFalse(q.hasNext)
        assertEquals(listOf("jp1", "jp3", "jp2"), q.failedServers.map { it.hostName })
        assertTrue(q.failedServers.all { it.countryCode == "JP" })
    }

    @Test
    fun maxAttemptsBoundsTheQueue() {
        val q = FailoverQueue.forCountry(jp, maxAttempts = 2)
        assertEquals(2, q.plannedAttempts)
        assertTrue(q.next() != null)
        assertTrue(q.next() != null)
        assertNull(q.next())
        assertEquals(2, q.attemptsStarted)
    }

    @Test
    fun duplicatesAreCollapsed() {
        val s = jp.servers.first()
        val q = FailoverQueue(listOf(s, s, s))
        assertEquals(s, q.next())
        assertNull(q.next())
    }

    @Test
    fun emptyQueueNeverStarts() {
        val q = FailoverQueue(emptyList())
        assertFalse(q.hasNext)
        assertNull(q.next())
        assertNull(q.currentServer)
    }

    @Test
    fun currentServerTracksTheActiveAttempt() {
        val q = FailoverQueue.forCountry(jp)
        assertNull(q.currentServer)
        val first = q.next()
        assertEquals(first, q.currentServer)
        q.markCurrentFailed()
        assertNull(q.currentServer)
    }

    @Test
    fun fastestQueueMixesCountries() {
        val q = FailoverQueue.forFastest(groups, maxAttempts = 4)
        val seen = ArrayList<String>()
        while (true) seen.add((q.next() ?: break).countryCode)
        assertEquals(4, seen.size)
        assertTrue(seen.toSet().size >= 3)
    }

    @Test
    fun timeoutRulesWithoutServerReply() {
        assertEquals(Verdict.WAIT, AttemptPolicy.decide(0, Phase.WAITING))
        assertEquals(Verdict.WAIT, AttemptPolicy.decide(7_999, Phase.WAITING))
        assertEquals(Verdict.FAILED, AttemptPolicy.decide(8_000, Phase.WAITING)) // 8 s rule
    }

    @Test
    fun relayThatRepliedGetsMoreTimeButNotForever() {
        assertEquals(Verdict.WAIT, AttemptPolicy.decide(10_000, Phase.SERVER_REPLIED))
        assertEquals(Verdict.FAILED, AttemptPolicy.decide(AttemptPolicy.HARD_TIMEOUT_MS, Phase.SERVER_REPLIED))
    }

    @Test
    fun connectedAlwaysWinsAndAuthFailureFailsAtOnce() {
        assertEquals(Verdict.SUCCESS, AttemptPolicy.decide(17_000, Phase.CONNECTED))
        assertEquals(Verdict.FAILED, AttemptPolicy.decide(10, Phase.AUTH_FAILED))
    }

    @Test
    fun staleDisconnectEventsFromThePreviousTunnelAreIgnoredBriefly() {
        assertEquals(Verdict.WAIT, AttemptPolicy.decide(200, Phase.ENDED))
        assertEquals(Verdict.FAILED, AttemptPolicy.decide(AttemptPolicy.STALE_EVENT_GRACE_MS, Phase.ENDED))
    }
}
