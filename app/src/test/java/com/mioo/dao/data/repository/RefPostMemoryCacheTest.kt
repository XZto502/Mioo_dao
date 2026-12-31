package com.mioo.dao.data.repository

import com.mioo.dao.data.model.XdResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class RefPostMemoryCacheTest {

    @Test
    fun cacheHitSkipsSubsequentFetchCalls() = runBlocking {
        val fetches = AtomicInteger(0)
        val cache = RefPostMemoryCache<String>(scope = this, maxEntries = 8)

        val first = cache.getOrFetch("101") {
            fetches.incrementAndGet()
            XdResponse.Success("reply-101")
        }.first()
        val second = cache.getOrFetch("101") {
            fetches.incrementAndGet()
            XdResponse.Success("reply-101-updated")
        }.first()

        assertEquals(XdResponse.Success("reply-101"), first)
        assertEquals(XdResponse.Success("reply-101"), second)
        assertEquals(1, fetches.get())
    }

    @Test
    fun concurrentRequestsShareOneInFlightFetch() = runBlocking {
        val fetches = AtomicInteger(0)
        val gate = CompletableDeferred<Unit>()
        val cache = RefPostMemoryCache<String>(scope = this, maxEntries = 8)

        val deferreds = (1..10).map {
            async {
                cache.getOrFetch("202") {
                    fetches.incrementAndGet()
                    gate.await()
                    XdResponse.Success("reply-202")
                }.first()
            }
        }
        kotlinx.coroutines.yield()
        gate.complete(Unit)

        val results = deferreds.awaitAll()
        assertTrue(results.all { it == XdResponse.Success("reply-202") })
        assertEquals(1, fetches.get())
    }

    @Test
    fun errorsAreNotCachedAndNextAttemptRetries() = runBlocking {
        val fetches = AtomicInteger(0)
        val cache = RefPostMemoryCache<String>(scope = this, maxEntries = 8)

        val err = cache.getOrFetch("303") {
            fetches.incrementAndGet()
            XdResponse.Error(message = "temporary failure")
        }.first()
        val retry = cache.getOrFetch("303") {
            fetches.incrementAndGet()
            XdResponse.Success("reply-303")
        }.first()

        assertTrue(err is XdResponse.Error)
        assertEquals(XdResponse.Success("reply-303"), retry)
        assertEquals(2, fetches.get())
    }

    @Test
    fun lruEvictsLeastRecentlyUsedAndClearResetsCache() = runBlocking {
        val fetches = AtomicInteger(0)
        val cache = RefPostMemoryCache<String>(scope = this, maxEntries = 2)

        cache.getOrFetch("1") { fetches.incrementAndGet(); XdResponse.Success("v1") }.first()
        cache.getOrFetch("2") { fetches.incrementAndGet(); XdResponse.Success("v2") }.first()
        // Touch "1" so "2" becomes the least recently used entry
        cache.getOrFetch("1") { fetches.incrementAndGet(); XdResponse.Success("v1") }.first()
        cache.getOrFetch("3") { fetches.incrementAndGet(); XdResponse.Success("v3") }.first()

        // "1" should still hit cache; "2" was evicted and must re-fetch
        cache.getOrFetch("1") { fetches.incrementAndGet(); XdResponse.Success("v1") }.first()
        assertEquals(3, fetches.get())

        cache.getOrFetch("2") { fetches.incrementAndGet(); XdResponse.Success("v2") }.first()
        assertEquals(4, fetches.get())

        cache.clear()
        cache.getOrFetch("2") { fetches.incrementAndGet(); XdResponse.Success("v2") }.first()
        assertEquals(5, fetches.get())
    }

    @Test
    fun clearPreventsInFlightFetchFromPopulatingClearedCache() = runBlocking {
        val fetches = AtomicInteger(0)
        val gate = CompletableDeferred<Unit>()
        val cache = RefPostMemoryCache<String>(scope = this, maxEntries = 8)

        val job = async {
            cache.getOrFetch("404") {
                fetches.incrementAndGet()
                gate.await()
                XdResponse.Success("stale")
            }.first()
        }
        kotlinx.coroutines.yield()
        cache.clear()
        gate.complete(Unit)
        assertEquals(XdResponse.Success("stale"), job.await())

        val afterClear = cache.getOrFetch("404") {
            fetches.incrementAndGet()
            XdResponse.Success("fresh")
        }.first()
        assertEquals(XdResponse.Success("fresh"), afterClear)
        assertEquals(2, fetches.get())
    }

    @Test
    fun peekReturnsCachedValueSynchronouslyAndNullAfterClear() = runBlocking {
        val cache = RefPostMemoryCache<String>(scope = this, maxEntries = 8)
        assertEquals(null, cache.peek("505"))

        cache.getOrFetch("505") { XdResponse.Success("reply-505") }.first()
        assertEquals("reply-505", cache.peek("505"))

        cache.clear()
        assertEquals(null, cache.peek("505"))
    }

    private class DefinitiveMissingException(message: String) : Exception(message)

    @Test
    fun shouldCacheErrorCachesMatchingErrorsAndSkipsSubsequentFetches() = runBlocking {
        val fetches = AtomicInteger(0)
        val cache = RefPostMemoryCache<String>(
            scope = this,
            maxEntries = 8,
            maxErrorEntries = 8,
            shouldCacheError = { it.throwable is DefinitiveMissingException }
        )

        val first = cache.getOrFetch("606") {
            fetches.incrementAndGet()
            XdResponse.Error(
                message = "该串不存在",
                throwable = DefinitiveMissingException("该串不存在")
            )
        }.first()
        val second = cache.getOrFetch("606") {
            fetches.incrementAndGet()
            XdResponse.Success("should-not-run")
        }.first()

        assertTrue(first is XdResponse.Error)
        assertEquals("该串不存在", (first as XdResponse.Error).message)
        assertTrue(second is XdResponse.Error)
        assertEquals("该串不存在", (second as XdResponse.Error).message)
        assertEquals("该串不存在", cache.peekError("606"))
        assertEquals(1, fetches.get())
    }

    @Test
    fun nonMatchingErrorsAreNotCachedAndRetryNextTime() = runBlocking {
        val fetches = AtomicInteger(0)
        val cache = RefPostMemoryCache<String>(
            scope = this,
            maxEntries = 8,
            maxErrorEntries = 8,
            shouldCacheError = { it.throwable is DefinitiveMissingException }
        )

        val err = cache.getOrFetch("707") {
            fetches.incrementAndGet()
            XdResponse.Error(message = "timeout")
        }.first()
        assertTrue(err is XdResponse.Error)
        assertNull(cache.peekError("707"))

        val retry = cache.getOrFetch("707") {
            fetches.incrementAndGet()
            XdResponse.Success("reply-707")
        }.first()

        assertEquals(XdResponse.Success("reply-707"), retry)
        assertNull(cache.peekError("707"))
        assertEquals(2, fetches.get())
    }

    @Test
    fun clearRemovesCachedErrorsAndSubsequentSuccessClearsErrorState() = runBlocking {
        val fetches = AtomicInteger(0)
        val cache = RefPostMemoryCache<String>(
            scope = this,
            maxEntries = 8,
            maxErrorEntries = 8,
            shouldCacheError = { it.throwable is DefinitiveMissingException }
        )

        cache.getOrFetch("808") {
            fetches.incrementAndGet()
            XdResponse.Error(
                message = "该串不存在",
                throwable = DefinitiveMissingException("该串不存在")
            )
        }.first()
        assertEquals("该串不存在", cache.peekError("808"))

        cache.clear()
        assertNull(cache.peekError("808"))

        val afterClear = cache.getOrFetch("808") {
            fetches.incrementAndGet()
            XdResponse.Success("reply-808")
        }.first()
        assertEquals(XdResponse.Success("reply-808"), afterClear)
        assertEquals("reply-808", cache.peek("808"))
        assertNull(cache.peekError("808"))
        assertEquals(2, fetches.get())
    }

    @Test
    fun errorCacheEvictsLeastRecentlyUsedEntries() = runBlocking {
        val fetches = AtomicInteger(0)
        val cache = RefPostMemoryCache<String>(
            scope = this,
            maxEntries = 8,
            maxErrorEntries = 2,
            shouldCacheError = { it.throwable is DefinitiveMissingException }
        )

        cache.getOrFetch("1") {
            fetches.incrementAndGet()
            XdResponse.Error(message = "err-1", throwable = DefinitiveMissingException("err-1"))
        }.first()
        cache.getOrFetch("2") {
            fetches.incrementAndGet()
            XdResponse.Error(message = "err-2", throwable = DefinitiveMissingException("err-2"))
        }.first()
        // Touch "1" so "2" becomes LRU
        cache.getOrFetch("1") { fetches.incrementAndGet(); XdResponse.Error("unused") }.first()
        cache.getOrFetch("3") {
            fetches.incrementAndGet()
            XdResponse.Error(message = "err-3", throwable = DefinitiveMissingException("err-3"))
        }.first()

        assertEquals("err-1", cache.peekError("1"))
        assertNull(cache.peekError("2"))
        assertEquals("err-3", cache.peekError("3"))
        assertEquals(3, fetches.get())
    }
}
