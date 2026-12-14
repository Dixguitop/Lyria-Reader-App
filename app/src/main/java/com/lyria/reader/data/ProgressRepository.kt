package com.lyria.reader.data

import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.failureOrNull
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.database.PendingProgressDao
import com.lyria.reader.core.database.PendingProgressEntity
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.core.network.ProgressBatchBody
import com.lyria.reader.core.network.ProgressBody

/** "Capítulo leído" en la cuenta. Sin sesión no hace nada (el historial local sí se guarda siempre). */
class ProgressRepository(
    private val api: LyriaApi,
    private val auth: AuthRepository,
    /** Cola local de lo leído sin conexión (opcional: sin ella no se guarda nada pendiente). */
    private val pending: PendingProgressDao? = null,
) {
    private fun loggedIn() = auth.state.value is SessionState.LoggedIn

    suspend fun markRead(mangaId: String, chapterId: String): ApiResult<Unit> {
        if (!loggedIn()) return ApiResult.Success(Unit)
        val r = safeApiCall { api.markRead(ProgressBody(mangaId, chapterId)) }
        if (r is ApiResult.NetworkError) remember(mangaId, listOf(chapterId))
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
        if (r is ApiResult.NetworkError && read) remember(mangaId, chapterIds)
        return when (r) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            ApiResult.Unauthorized -> { auth.onSessionExpired(); ApiResult.Unauthorized }
            else -> r.failureOrNull()!!
        }
    }

    private suspend fun remember(mangaId: String, chapterIds: Collection<String>) {
        val dao = pending ?: return
        val now = System.currentTimeMillis()
        chapterIds.forEach { dao.add(PendingProgressEntity(mangaId, it, now)) }
    }

    /** Envía a la cuenta lo leído sin conexión. Solo borra lo confirmado por el servidor; si falla, se reintenta luego. */
    suspend fun syncPending() {
        val dao = pending ?: return
        if (!loggedIn()) return
        for ((mangaId, entries) in dao.all().groupBy { it.mangaId }) {
            val ids = entries.map { it.chapterId }
            val r = safeApiCall { api.markReadBatch(ProgressBatchBody(mangaId = mangaId, chapterIds = ids.distinct(), leido = true)) }
            when (r) {
                is ApiResult.Success -> dao.remove(mangaId, ids)
                ApiResult.Unauthorized -> { auth.onSessionExpired(); return }
                else -> return
            }
        }
    }

    suspend fun readIds(mangaId: String): ApiResult<Set<String>> {
        if (!loggedIn()) return ApiResult.Success(emptySet())
        val r = safeApiCall { api.readChapters(mangaId).toSet() }
        if (r == ApiResult.Unauthorized) auth.onSessionExpired()
        return r
    }
}
