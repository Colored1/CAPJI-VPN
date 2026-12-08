package com.capji.vpn.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedSourcesTest {

    @Test
    fun mirrorsComeBeforeTheOfficialEndpoints() {
        val kinds = FeedSources.defaults().map { it.kind }
        val firstOfficial = kinds.indexOf(FeedSource.Kind.OFFICIAL)
        assertTrue(firstOfficial > 0)
        assertTrue(kinds.subList(0, firstOfficial).all { it == FeedSource.Kind.MIRROR })
        assertTrue(kinds.subList(firstOfficial, kinds.size).all { it == FeedSource.Kind.OFFICIAL })
    }

    @Test
    fun defaultsUseGithubAndJsdelivrAndNeverRepeatAUrl() {
        val urls = FeedSources.defaults().map { it.url }
        assertEquals(urls.size, urls.toSet().size)
        assertTrue(urls.any { it.startsWith("https://raw.githubusercontent.com/") })
        assertTrue(urls.any { it.startsWith("https://cdn.jsdelivr.net/gh/") })
        assertTrue(urls.any { it.contains("vpngate.net/api/iphone") })
    }

    @Test
    fun onlyTheOfficialHttpFallbackIsCleartext() {
        val cleartext = FeedSources.defaults().filter { it.url.startsWith("http://") }
        assertEquals(listOf("vpngate-http"), cleartext.map { it.name })
    }

    @Test
    fun customFeedGoesFirstWhenSet() {
        val all = FeedSources.all("  https://gist.githubusercontent.com/u/x/raw/feed.csv ")
        assertEquals(FeedSource.Kind.CUSTOM, all.first().kind)
        assertEquals("https://gist.githubusercontent.com/u/x/raw/feed.csv", all.first().url)
        assertEquals(FeedSources.defaults().size + 1, all.size)
    }

    @Test
    fun blankCustomFeedMeansDefaultsOnly() {
        assertEquals(FeedSources.defaults(), FeedSources.all(""))
        assertEquals(FeedSources.defaults(), FeedSources.all(null))
        assertEquals(FeedSources.defaults(), FeedSources.all("   "))
    }

    @Test
    fun validateAcceptsHttpsOnly() {
        val ok = FeedUrl.validate(" https://raw.githubusercontent.com/u/r/main/feed.csv ")
        assertEquals(FeedUrl.Result.Ok("https://raw.githubusercontent.com/u/r/main/feed.csv"), ok)
        assertEquals(FeedUrl.Result.Empty, FeedUrl.validate("   "))
        assertEquals(FeedUrl.Result.Invalid, FeedUrl.validate("http://example.com/feed.csv"))
        assertEquals(FeedUrl.Result.Invalid, FeedUrl.validate("ftp://example.com/feed.csv"))
        assertEquals(FeedUrl.Result.Invalid, FeedUrl.validate("https://localhost/feed.csv"))
        assertEquals(FeedUrl.Result.Invalid, FeedUrl.validate("https://exa mple.com/feed"))
        assertEquals(FeedUrl.Result.Invalid, FeedUrl.validate("not a url"))
        assertEquals(FeedUrl.Result.Invalid, FeedUrl.validate("https://example.com/" + "a".repeat(600)))
    }
}
