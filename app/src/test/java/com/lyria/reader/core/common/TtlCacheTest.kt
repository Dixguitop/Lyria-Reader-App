package com.lyria.reader.core.common

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class TtlCacheTest {
    @Test fun entriesExpire() {
        var t = 0L
        val c = TtlCache<String, Int>(maxSize = 5, ttlMs = 100, now = { t })
        c.put("a", 1)
        t = 99; assertEquals(1, c.get("a"))
        t = 201; assertNull(c.get("a"))
    }

    @Test fun evictsLeastRecentlyUsedBeyondMaxSize() {
        val c = TtlCache<String, Int>(maxSize = 2, ttlMs = 1_000, now = { 0L })
        c.put("a", 1); c.put("b", 2)
        c.get("a")        // "a" pasa a ser el más reciente
        c.put("c", 3)     // expulsa "b"
        assertEquals(1, c.get("a")); assertNull(c.get("b")); assertEquals(3, c.get("c"))
    }

    @Test fun concurrentRequestsForSameKeyLoadOnce() = runBlocking {
        val sf = SingleFlightCache(TtlCache<String, Int>(5, 10_000))
        val calls = AtomicInteger()
        val results = (1..8).map {
            async { sf.get("k") { calls.incrementAndGet(); delay(50); ApiResult.Success(42) } }
        }.awaitAll()
        assertEquals(1, calls.get())
        assertTrue(results.all { it == ApiResult.Success(42) })
    }

    @Test fun failuresAreNotCached() = runBlocking {
        val sf = SingleFlightCache(TtlCache<String, Int>(5, 10_000))
        val calls = AtomicInteger()
        sf.get("k") { calls.incrementAndGet(); ApiResult.Maintenance }
        val second = sf.get("k") { calls.incrementAndGet(); ApiResult.Success(7) }
        assertEquals(2, calls.get())
        assertEquals(ApiResult.Success(7), second)
    }
}
