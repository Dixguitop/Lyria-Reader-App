package com.lyria.reader.ui.home

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.R
import com.lyria.reader.core.common.mapData
import com.lyria.reader.data.CatalogQuery
import com.lyria.reader.core.database.ReadingHistoryEntity
import com.lyria.reader.data.CatalogRepository
import com.lyria.reader.data.HistoryRepository
import com.lyria.reader.domain.Work
import com.lyria.reader.ui.common.UiState
import com.lyria.reader.ui.common.toUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

/** Mismas 5 estanterías que la web (useHomeShelves.js). */
enum class Shelf(@StringRes val title: Int, val sort: String, val origin: String? = null) {
    Trending(R.string.shelf_trending, "followedCount"),
    Latest(R.string.shelf_latest, "latest"),
    TopRated(R.string.shelf_top_rated, "rating"),
    NewTitles(R.string.shelf_new, "createdAt"),
    Manhwa(R.string.shelf_manhwa, "followedCount", "ko"),
}

/** Precarga real de las estanterías del inicio. */
suspend fun preloadHome(repo: CatalogRepository) = coroutineScope {
    Shelf.entries.forEach { launch { repo.search(CatalogQuery(sort = it.sort, origin = it.origin, limit = 15)) } }
}

class HomeViewModel(private val repo: CatalogRepository, history: HistoryRepository) : ViewModel() {
    /** "Continuar leyendo": datos locales, sin red. */
    val continueReading: StateFlow<List<ReadingHistoryEntity>> = history.recentPerWork(10)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _shelves = MutableStateFlow<Map<Shelf, UiState<List<Work>>>>(Shelf.entries.associateWith { UiState.Loading })
    val shelves: StateFlow<Map<Shelf, UiState<List<Work>>>> = _shelves.asStateFlow()

    init { load() }

    fun load() {
        Shelf.entries.forEach { shelf ->
            _shelves.update { it + (shelf to UiState.Loading) }
            viewModelScope.launch {
                val r = repo.search(CatalogQuery(sort = shelf.sort, origin = shelf.origin, limit = 15))
                _shelves.update { it + (shelf to r.mapData { page -> page.items }.toUiState()) }
            }
        }
    }
}
