package com.lyria.reader.data

import com.lyria.reader.core.network.ChapterDto
import com.lyria.reader.core.network.MangaDto
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MappersTest {
    @Test fun chapterNumberMayBeTextOrNumber() {
        assertEquals("12", ChapterDto(chapter = JsonPrimitive(12)).toChapter("w")?.number)
        assertEquals("12.5", ChapterDto(chapter = JsonPrimitive("12.5")).toChapter("w")?.number)
    }
    @Test fun chapterWithoutNumberIsDropped() {
        assertNull(ChapterDto(chapter = null).toChapter("w"))
        assertNull(ChapterDto(chapter = JsonNull).toChapter("w"))
    }
    @Test fun missingChapterIdFallsBackToWorkAndNumber() {
        assertEquals("w-3", ChapterDto(chapter = JsonPrimitive("3")).toChapter("w")?.id)
    }
    @Test fun workMappingKeepsRawCoverAndBlankTitleFallback() {
        val w = MangaDto(id = "a", title = " ", cover = "/api/manhwa/image?url=x", year = 2020.0).toWork()
        assertEquals("Sin título", w.title)
        assertEquals("/api/manhwa/image?url=x", w.coverRaw)
        assertEquals(2020, w.year)
    }
}
