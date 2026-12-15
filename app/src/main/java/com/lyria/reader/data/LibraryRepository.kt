package com.lyria.reader.data

import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.failureOrNull
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.network.FavoriteBody
import com.lyria.reader.core.network.ListStatusBody
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.domain.LibraryItem
import com.lyria.reader.domain.Work
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Listas de la cuenta (favoritos y estados). Fuente de verdad: el servidor; aquí solo hay una copia en memoria. */
class LibraryRepository(
    private val api: LyriaApi,
    private val auth: AuthRepository,
    scope: CoroutineScope,
) {
    companion object {
        /** Orden y claves tal como las devuelve `GET /listas/biblioteca`. */
        val LIST_KEYS = listOf("favoritos", "leyendo", "pendientes", "planeados", "completados", "pausados", "abandonados")
    }

    private val _lists = MutableStateFlow<Map<String, List<LibraryItem>>?>(null)
    val lists: StateFlow<Map<String, List<LibraryItem>>?> = _lists.asStateFlow()

    init {
        scope.launch {
            auth.state
                .map { (it as? SessionState.LoggedIn)?.user?.id }
                .distinctUntilChanged()
                .collect { userId -> if (userId == null) _lists.value = null else refresh() }
        }
    }

    suspend fun refresh(): ApiResult<Unit> {
        val r = safeApiCall { api.library() }
        return when (r) {
            is ApiResult.Success -> {
                _lists.value = LIST_KEYS.associateWith { key -> r.data[key].orEmpty().map { it.toItem() } }
                ApiResult.Success(Unit)
            }
            ApiResult.Unauthorized -> { auth.onSessionExpired(); ApiResult.Unauthorized }
            else -> r.failureOrNull()!!
        }
    }

    fun isFavorite(id: String): Boolean = _lists.value?.get("favoritos")?.any { it.id == id } == true

    suspend fun setFavorite(work: Work, favorite: Boolean): ApiResult<Unit> {
        val r = safeApiCall { api.setFavorite(FavoriteBody(work.id, work.title, work.coverRaw, favorite)) }
        return when (r) {
            is ApiResult.Success -> { refresh(); ApiResult.Success(Unit) }
            ApiResult.Unauthorized -> { auth.onSessionExpired(); ApiResult.Unauthorized }
            else -> r.failureOrNull()!!
        }
    }

    /** Cambia el estado de lectura (leyendo, pendientes, planeados, completados, pausados, abandonados) o lo quita con null. */
    suspend fun setStatus(work: Work, status: String?): ApiResult<Unit> {
        val r = safeApiCall { api.setListStatus(ListStatusBody(work.id, work.title, work.coverRaw, status)) }
        return when (r) {
            is ApiResult.Success -> { refresh(); ApiResult.Success(Unit) }
            ApiResult.Unauthorized -> { auth.onSessionExpired(); ApiResult.Unauthorized }
            else -> r.failureOrNull()!!
        }
    }
}
