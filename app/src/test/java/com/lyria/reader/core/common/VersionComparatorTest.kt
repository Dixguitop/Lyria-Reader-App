package com.lyria.reader.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {
    @Test fun comparesNumericallyNotAsText() {
        assertTrue(VersionComparator.isOlder("1.2.9", "1.2.10"))
        assertTrue(VersionComparator.isOlder("1.9", "1.10.0"))
    }
    @Test fun equalIgnoringTrailingZerosAndSuffix() {
        assertEquals(0, VersionComparator.compare("1.0", "1.0.0"))
        assertEquals(0, VersionComparator.compare("0.1.0-debug", "0.1.0"))
        assertEquals(0, VersionComparator.compare("v2.0.0", "2.0"))
    }
    @Test fun newerIsNotOlder() {
        assertFalse(VersionComparator.isOlder("2.0.0", "1.9.9"))
    }
    @Test fun garbageSegmentsCountAsZero() {
        assertEquals(0, VersionComparator.compare("abc", "0"))
    }
}
