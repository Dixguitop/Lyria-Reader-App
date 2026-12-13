package com.lyria.reader.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetUrlsTest {
    private val base = "https://srv.example/api/"

    @Test fun relativeApiPathIsResolvedAgainstApiBase() {
        assertEquals(
            "https://srv.example/api/manhwa/image?url=abc",
            AssetUrls.resolve("/api/manhwa/image?url=abc", base),
        )
    }
    @Test fun absoluteUrlsAreKept() = assertEquals("https://cdn.x/a.png", AssetUrls.resolve("https://cdn.x/a.png", base))
    @Test fun blankAndNullGiveNull() {
        assertNull(AssetUrls.resolve(null, base))
        assertNull(AssetUrls.resolve("  ", base))
    }
    @Test fun baseWithoutTrailingSlashAlsoWorks() {
        assertEquals("https://srv.example/api/x", AssetUrls.resolve("/api/x", "https://srv.example/api"))
    }
}
