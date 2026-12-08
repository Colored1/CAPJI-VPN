package com.capji.vpn.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException

class ServerRepositoryTest {
    private lateinit var dir: File
    private lateinit var cache: File

    @Before
    fun setUp() {
        dir = File.createTempFile("capji", "test").also { it.delete(); it.mkdirs() }
        cache = File(dir, "servers.csv")
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun loadsFromNetworkGroupsAndCaches() = runBlocking {
        val repo = ServerRepository(cache, fetch = { TestData.csv })
        repo.load()
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.MIRROR), repo.status.value)
        assertEquals(5, repo.groups.value.size)
        assertTrue(cache.exists())
        assertEquals("JP", repo.group("jp")!!.code)
    }

    @Test
    fun cachedCopyKeepsConfigsIntact() = runBlocking {
        ServerRepository(cache, fetch = { TestData.csv }).load()
        val offline = ServerRepository(cache, fetch = { throw IOException("offline") })
        offline.load()
        val jp = offline.group("JP")!!
        assertEquals(3, jp.serverCount)
        assertEquals(TestData.sampleOvpn, jp.servers.first().ovpnConfig)
        assertEquals(20, jp.bestPingMs)
    }

    @Test
    fun freshCacheSkipsTheNetwork() = runBlocking {
        ServerRepository(cache, fetch = { TestData.csv }).load()
        var calls = 0
        val repo = ServerRepository(cache, fetch = { calls++; TestData.csv })
        repo.load()
        assertEquals(0, calls)
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.CACHE), repo.status.value)
        repo.load(force = true)
        assertEquals(1, calls)
    }

    @Test
    fun staleCacheTriggersRefresh() = runBlocking {
        ServerRepository(cache, fetch = { TestData.csv }).load()
        var calls = 0
        val later = System.currentTimeMillis() + ServerRepository.CACHE_TTL_MS + 1000
        ServerRepository(cache, fetch = { calls++; TestData.csv }, now = { later }).load()
        assertEquals(1, calls)
    }

    @Test
    fun fallsBackToStaleCacheWhenNetworkFails() = runBlocking {
        ServerRepository(cache, fetch = { TestData.csv }).load()
        val later = System.currentTimeMillis() + ServerRepository.CACHE_TTL_MS + 1000
        val repo = ServerRepository(cache, fetch = { throw IOException("blocked") }, now = { later })
        repo.load()
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.CACHE), repo.status.value)
        assertEquals(5, repo.groups.value.size)
    }

    @Test
    fun errorWithoutCacheWhenNetworkFails() = runBlocking {
        val repo = ServerRepository(cache, fetch = { throw IOException("blocked") })
        repo.load()
        assertEquals(ServerRepository.Status.Error(ServerRepository.Reason.NETWORK), repo.status.value)
        assertTrue(repo.groups.value.isEmpty())
    }

    private fun src(name: String, kind: FeedSource.Kind = FeedSource.Kind.MIRROR) =
        FeedSource(name, "https://$name.example/list.csv", kind)

    @Test
    fun triesTheNextMirrorAfterAFailure() = runBlocking {
        val tried = java.util.concurrent.CopyOnWriteArrayList<String>()
        val sources = listOf(src("a"), src("b"), src("c"))
        val repo = ServerRepository(
            cache,
            fetch = { url -> tried.add(url); if (url.contains("//c.")) TestData.csv else throw IOException("blocked") },
            sources = { sources },
        )
        repo.load()
        assertEquals(sources.map { it.url }, tried.toList())
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.MIRROR), repo.status.value)
        assertEquals(5, repo.groups.value.size)
    }

    @Test
    fun aSlowSourceDoesNotBlockTheNextOne() = runBlocking {
        val repo = ServerRepository(
            cache,
            fetch = { url -> if (url.contains("//slow.")) { Thread.sleep(20_000); TestData.csv } else TestData.csv },
            sources = { listOf(src("slow"), src("fast", FeedSource.Kind.OFFICIAL)) },
            staggerMs = 100,
        )
        val started = System.currentTimeMillis()
        repo.load()
        assertTrue("took ${System.currentTimeMillis() - started} ms", System.currentTimeMillis() - started < 5_000)
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.LIVE), repo.status.value)
    }

    @Test
    fun customFeedIsTriedFirst() = runBlocking {
        val tried = java.util.concurrent.CopyOnWriteArrayList<String>()
        val repo = ServerRepository(
            cache,
            fetch = { url -> tried.add(url); TestData.csv },
            sources = { FeedSources.all("https://gist.example/my-feed.csv") },
        )
        repo.load()
        assertEquals(listOf("https://gist.example/my-feed.csv"), tried.toList())
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.MIRROR), repo.status.value)
    }

    @Test
    fun brokenCustomFeedFallsBackToTheDefaults() = runBlocking {
        val repo = ServerRepository(
            cache,
            fetch = { url -> if (url.contains("gist.example")) "<html>not a list</html>" else TestData.csv },
            sources = { FeedSources.all("https://gist.example/my-feed.csv") },
            staggerMs = 50,
        )
        repo.load()
        assertEquals(5, repo.groups.value.size)
        assertTrue(repo.status.value is ServerRepository.Status.Ready)
    }

    @Test
    fun bundledStarterPackFillsTheListWhenTheNetworkIsBlocked() = runBlocking {
        val repo = ServerRepository(
            cache,
            fetch = { throw IOException("vpngate.net is blocked") },
            bundled = { TestData.csv },
            staggerMs = 10,
        )
        repo.load()
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.BUNDLED), repo.status.value)
        assertEquals(5, repo.groups.value.size)
        assertEquals(3, repo.group("JP")!!.serverCount)
        // the bundled pack is not written to the cache: only real downloads are
        assertTrue(!cache.exists())
    }

    @Test
    fun listIsAvailableBeforeAnyNetworkAnswer() = runBlocking {
        val repo = ServerRepository(cache, fetch = { throw IOException("offline") }, bundled = { TestData.csv })
        repo.loadLocal()
        assertEquals(5, repo.groups.value.size)
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.BUNDLED), repo.status.value)
    }

    @Test
    fun aDownloadReplacesTheBundledPackAndIsCached() = runBlocking {
        val live = TestData.csv.lines().filter { !it.startsWith("jp") }.joinToString("\n")
        val repo = ServerRepository(cache, fetch = { live }, bundled = { TestData.csv })
        repo.load()
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.MIRROR), repo.status.value)
        assertEquals(null, repo.group("JP"))
        assertTrue(cache.exists())
        // next launch, offline: the cached download wins over the bundled pack
        val offline = ServerRepository(cache, fetch = { throw IOException("offline") }, bundled = { TestData.csv })
        offline.loadLocal()
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.CACHE), offline.status.value)
        assertEquals(null, offline.group("JP"))
    }

    @Test
    fun corruptCacheFallsBackToTheBundledPack() = runBlocking {
        cache.writeText("garbage \u0000 not a list")
        val repo = ServerRepository(cache, fetch = { throw IOException("offline") }, bundled = { TestData.csv })
        repo.load()
        assertEquals(ServerRepository.Status.Ready(ServerRepository.Origin.BUNDLED), repo.status.value)
    }

    @Test
    fun missingBundledAssetIsNotAnError() = runBlocking {
        val repo = ServerRepository(cache, fetch = { throw IOException("offline") }, bundled = { throw IOException("no asset") })
        repo.load()
        assertEquals(ServerRepository.Status.Error(ServerRepository.Reason.NETWORK), repo.status.value)
    }

    @Test
    fun emptyAnswerIsReportedAsEmptyList() = runBlocking {
        val repo = ServerRepository(cache, fetch = { "*vpn_servers\n#h\n*\n" })
        repo.load()
        assertEquals(ServerRepository.Status.Error(ServerRepository.Reason.EMPTY_LIST), repo.status.value)
    }
}
