package com.lyria.reader.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterOrderingTest {
    private fun ch(n: String, lang: String = "es", title: String = "") =
        Chapter(id = "w-$n-$lang", number = n, title = title, lang = lang, group = "—", publishAt = null)

    @Test fun sortsDescendingNumerically() {
        val r = ChapterOrdering.forDisplay(listOf(ch("2"), ch("10"), ch("1"), ch("9.5")))
        assertEquals(listOf("10", "9.5", "2", "1"), r.map { it.number })
    }

    @Test fun prefersSpanishOverOtherLanguagesForSameChapter() {
        val r = ChapterOrdering.forDisplay(listOf(ch("1", "en"), ch("1", "es"), ch("1", "es-la")))
        assertEquals(1, r.size)
        assertEquals("es", r.single().lang)
    }

    @Test fun differentTitlesAreDifferentEntries() {
        assertEquals(2, ChapterOrdering.forDisplay(listOf(ch("1", title = "A"), ch("1", title = "B"))).size)
    }

    @Test fun commaDecimalsAreParsed() = assertEquals(12.5, ChapterOrdering.numeric("12,5"), 0.0)
    @Test fun nonNumericCountsAsZero() = assertEquals(0.0, ChapterOrdering.numeric("extra"), 0.0)
}
