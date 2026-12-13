package com.lyria.reader.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingLogicTest {
    private fun ch(n: String) = Chapter(id = "w-$n", number = n, title = "", lang = "es", group = "—", publishAt = null)

    @Test fun verticalProgressUsesIndexAndFraction() {
        assertEquals(0, ReadingProgress.vertical(0, 0, 1000, 10))
        assertEquals(25, ReadingProgress.vertical(2, 500, 1000, 10))
        assertEquals(100, ReadingProgress.vertical(10, 0, 1000, 10))
    }
    @Test fun verticalProgressIsClampedAndSafeWithEmptyOrUnmeasured() {
        assertEquals(0, ReadingProgress.vertical(3, 10, 100, 0))
        assertEquals(100, ReadingProgress.vertical(50, 0, 100, 10))
        assertEquals(20, ReadingProgress.vertical(2, 5, 0, 10))
    }
    @Test fun pagedProgressCountsCurrentPage() {
        assertEquals(10, ReadingProgress.paged(0, 10))
        assertEquals(100, ReadingProgress.paged(9, 10))
        assertEquals(0, ReadingProgress.paged(0, 0))
    }
    @Test fun readThresholdMatchesWeb() = assertEquals(95, ReadingProgress.READ_THRESHOLD)

    @Test fun neighborsInDescendingList() {
        val list = listOf(ch("3"), ch("2"), ch("1"))   // orden de pantalla: mayor primero
        val mid = ChapterNavigation.neighbors(list, "w-2")
        assertEquals("3", mid.next?.number)
        assertEquals("1", mid.previous?.number)
        val newest = ChapterNavigation.neighbors(list, "w-3")
        assertNull(newest.next); assertEquals("2", newest.previous?.number)
        val oldest = ChapterNavigation.neighbors(list, "w-1")
        assertNull(oldest.previous); assertEquals("2", oldest.next?.number)
    }
    @Test fun unknownChapterHasNoNeighbors() {
        val n = ChapterNavigation.neighbors(listOf(ch("1")), "nope")
        assertNull(n.next); assertNull(n.previous)
    }
    @Test fun imagesFallBackWhenSaverIsEmpty() {
        val c = ChapterContent.Images(full = listOf("a", "b"), saver = emptyList())
        assertEquals(listOf("a", "b"), c.urls(useSaver = true))
        assertEquals(listOf("s"), ChapterContent.Images(listOf("a"), listOf("s")).urls(true))
    }
}
