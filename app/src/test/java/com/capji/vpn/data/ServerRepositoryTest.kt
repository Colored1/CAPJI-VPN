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
        assertEquals(ServerRepository.Status.Ready(fromCache = false), repo.status.value)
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
        assertEquals(ServerRepository.Status.Ready(fromCache = true), repo.status.value)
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
        assertEquals(ServerRepository.Status.Ready(fromCache = true), repo.status.value)
        assertEquals(5, repo.groups.value.size)
    }

    @Test
    fun errorWithoutCacheWhenNetworkFails() = runBlocking {
        val repo = ServerRepository(cache, fetch = { throw IOException("blocked") })
        repo.load()
        assertEquals(ServerRepository.Status.Error(ServerRepository.Reason.NETWORK), repo.status.value)
        assertTrue(repo.groups.value.isEmpty())
    }

    @Test
    fun triesTheNextMirrorAfterAFailure() = runBlocking {
        val tried = ArrayList<String>()
        val repo = ServerRepository(
            cache,
            fetch = { url -> tried.add(url); if (url.startsWith("https")) throw IOException("tls blocked") else TestData.csv },
        )
        repo.load()
        assertEquals(2, tried.size)
        assertEquals(ServerRepository.Status.Ready(fromCache = false), repo.status.value)
    }

    @Test
    fun emptyAnswerIsReportedAsEmptyList() = runBlocking {
        val repo = ServerRepository(cache, fetch = { "*vpn_servers\n#h\n*\n" })
        repo.load()
        assertEquals(ServerRepository.Status.Error(ServerRepository.Reason.EMPTY_LIST), repo.status.value)
    }
}
