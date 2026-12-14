package com.lyria.reader.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamingTest {
    @Test fun removesForbiddenCharacters() {
        val s = FileNaming.sanitize("¿Qué: es \"esto\"? <a|b>/c\\d*")
        assertFalse(s.any { it in "\\/:*?\"<>|" })
        assertTrue(s.isNotBlank())
    }

    @Test fun emptyOrDotsFallBack() {
        assertEquals("Sin titulo", FileNaming.sanitize("  ... "))
        assertEquals("x", FileNaming.sanitize("???", fallback = "x"))
    }

    @Test fun reservedWindowsNamesAreEscaped() = assertEquals("_CON", FileNaming.sanitize("CON"))

    @Test fun longNamesAreTruncated() = assertTrue(FileNaming.sanitize("a".repeat(300)).length <= 60)

    @Test fun collidingWorkNamesGetIdSuffix() {
        val plain = FileNaming.workDirName("Obra", "abc123def", collides = false)
        val dup = FileNaming.workDirName("Obra", "abc123def", collides = true)
        assertEquals("Obra", plain)
        assertEquals("Obra [123def]", dup)
    }

    @Test fun chapterFoldersSortLikeReadingOrder() {
        assertEquals("Capítulo 001", FileNaming.chapterDirName("1"))
        assertEquals("Capítulo 012.5", FileNaming.chapterDirName("12.5"))
        assertEquals("Capítulo 012.5", FileNaming.chapterDirName("12,5"))
        assertEquals("Capítulo 1000", FileNaming.chapterDirName("1000"))
        assertTrue(FileNaming.chapterDirName("2") < FileNaming.chapterDirName("10"))
    }

    @Test fun nonNumericChapterIsSanitized() = assertEquals("Capítulo Extra 1", FileNaming.chapterDirName("Extra/1"))

    @Test fun pageNamesArePaddedAndOrdered() {
        assertEquals("001.jpg", FileNaming.pageName(0, 20, "jpg"))
        assertEquals("1000.png", FileNaming.pageName(999, 1500, "png"))
        assertTrue(FileNaming.pageName(1, 20, "jpg") < FileNaming.pageName(9, 20, "jpg"))
    }

    @Test fun imageTypeFromContentTypeThenUrl() {
        assertEquals("webp" to "image/webp", FileNaming.imageTypeFor("image/webp; charset=x", "http://a/b"))
        assertEquals("png", FileNaming.imageTypeFor(null, "http://a/b/c.PNG?x=1").first)
    }
}
