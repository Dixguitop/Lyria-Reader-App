package com.lyria.reader.data

import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.SingleFlightCache
import com.lyria.reader.core.common.TtlCache
import com.lyria.reader.core.common.failureOrNull
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.network.AssetUrls
import com.lyria.reader.core.network.ChapterPagesDto
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.domain.ChapterContent

class ChapterRepository(private val api: LyriaApi) {
    private val cache = SingleFlightCache(TtlCache<String, ChapterContent>(maxSize = 8, ttlMs = 10 * 60_000L))

    suspend fun content(mangaId: String, chapterNumber: String): ApiResult<ChapterContent> =
        cache.get("$mangaId|$chapterNumber") {
            val r = safeApiCall { api.chapterPages(mangaId, chapterNumber) }
            when (r) {
                is ApiResult.Success -> toContent(r.data)
                else -> r.failureOrNull()!!
            }
        }

    /** Sin caché: para las descargas, que no deben guardar una lista de páginas vieja. */
    suspend fun fresh(mangaId: String, chapterNumber: String): ApiResult<ChapterContent> {
        val r = safeApiCall { api.chapterPages(mangaId, chapterNumber) }
        return when (r) {
            is ApiResult.Success -> toContent(r.data)
            else -> r.failureOrNull()!!
        }
    }

    internal fun toContent(dto: ChapterPagesDto): ApiResult<ChapterContent> {
        val isNovel = dto.type == "novel" || (dto.paragraphs.isNotEmpty() && dto.full.isEmpty())
        if (isNovel) {
            return if (dto.paragraphs.isEmpty()) ApiResult.HttpError(404, EMPTY) else ApiResult.Success(ChapterContent.Novel(dto.paragraphs))
        }
        val full = dto.full.mapNotNull { AssetUrls.resolve(it) }
        val saver = dto.saver.mapNotNull { AssetUrls.resolve(it) }
        return if (full.isEmpty() && saver.isEmpty()) ApiResult.HttpError(404, EMPTY)
        else ApiResult.Success(ChapterContent.Images(full = full.ifEmpty { saver }, saver = saver))
    }

    private companion object { const val EMPTY = "Este capítulo no tiene páginas disponibles" }
}
