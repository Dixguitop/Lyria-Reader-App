package com.lyria.reader.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatBytesTest {
    @Test fun formatsEachMagnitude() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("1023 B", formatBytes(1023))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.5 MB", formatBytes(1536L * 1024))
        assertEquals("2.00 GB", formatBytes(2L * 1024 * 1024 * 1024))
    }
}
