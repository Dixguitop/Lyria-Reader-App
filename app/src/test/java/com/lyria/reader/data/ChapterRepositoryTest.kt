package com.lyria.reader.data

import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.network.ChapterPagesDto
import com.lyria.reader.domain.ChapterContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterRepositoryTest {
    private val repo = ChapterRepository(api = com.lyria.reader.testutil.noApi())

    @Test fun novelPayloadBecomesNovelContent() {
        val r = repo.toContent(ChapterPagesDto(type = "novel", paragraphs = listOf("uno", "dos")))
        assertEquals(ApiResult.Success(ChapterContent.Novel(listOf("uno", "dos"))), r)
    }
    @Test fun emptyChapterIsAnError() {
        assertTrue(repo.toContent(ChapterPagesDto()) is ApiResult.HttpError)
        assertTrue(repo.toContent(ChapterPagesDto(type = "novel")) is ApiResult.HttpError)
    }
    @Test fun saverOnlyChaptersStillShowImages() {
        val r = repo.toContent(ChapterPagesDto(saver = listOf("https://x/1.jpg")))
        val c = (r as ApiResult.Success).data as ChapterContent.Images
        assertEquals(listOf("https://x/1.jpg"), c.full)
    }
    @Test fun relativeProxyUrlsAreResolved() {
        val r = repo.toContent(ChapterPagesDto(full = listOf("/api/manhwa/image?url=a")))
        val c = (r as ApiResult.Success).data as ChapterContent.Images
        assertTrue(c.full.single().startsWith("http"))
    }
}
