package com.lyria.reader.data

import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.failureOrNull
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.core.network.ProgressBatchBody
import com.lyria.reader.core.network.ProgressBody

/** "Capítulo leído" en la cuenta. Sin sesión no hace nada (el historial local sí se guarda siempre). */
class ProgressRepository(private val api: LyriaApi, private val auth: AuthRepository) {
    private fun loggedIn() = auth.state.value is SessionState.LoggedIn

    suspend fun markRead(mangaId: String, chapterId: String): ApiResult<Unit> {
        if (!loggedIn()) return ApiResult.Success(Unit)
        val r = safeApiCall { api.markRead(ProgressBody(mangaId, chapterId)) }
        return when (r) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            ApiResult.Unauthorized -> { auth.onSessionExpired(); ApiResult.Unauthorized }
            else -> r.failureOrNull()!!
        }
    }

    /** Marca o desmarca varios capítulos de una obra en un solo request. */
    suspend fun markBatch(mangaId: String, chapterIds: Collection<String>, read: Boolean): ApiResult<Unit> {
        if (!loggedIn()) return ApiResult.Success(Unit)
        if (chapterIds.isEmpty()) return ApiResult.Success(Unit)
        val r = safeApiCall {
            api.markReadBatch(
                ProgressBatchBody(
                    mangaId = mangaId,
                    chapterIds = chapterIds.map { it }.distinct(),
                    leido = read,
                ),
            )
        }
        return when (r) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            ApiResult.Unauthorized -> { auth.onSessionExpired(); ApiResult.Unauthorized }
            else -> r.failureOrNull()!!
        }
    }

    suspend fun readIds(mangaId: String): ApiResult<Set<String>> {
        if (!loggedIn()) return ApiResult.Success(emptySet())
        val r = safeApiCall { api.readChapters(mangaId).toSet() }
        if (r == ApiResult.Unauthorized) auth.onSessionExpired()
        return r
    }
}
