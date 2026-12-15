package com.lyria.reader.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.data.CatalogPage
import com.lyria.reader.data.CatalogQuery
import com.lyria.reader.data.CatalogRepository
import com.lyria.reader.ui.common.UiState
import com.lyria.reader.ui.common.toUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class SearchParams(
    val query: String = "",
    val origin: String? = null,
    val status: String? = null,
    val sort: String = "followedCount",
    /** Etiquetas elegidas: se filtran en el dispositivo sobre las obras cargadas (el servidor no filtra por género). */
    val tags: Set<String> = emptySet(),
    /** Se incrementa para forzar un reintento con los mismos filtros. */
    val nonce: Int = 0,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(repo: CatalogRepository) : ViewModel() {
    private val _params = MutableStateFlow(SearchParams())
    val params: StateFlow<SearchParams> = _params.asStateFlow()

    private val fetched: StateFlow<UiState<CatalogPage>> = _params
        .debounce(350)
        .map { it.copy(tags = emptySet()) } // las etiquetas no provocan una nueva petición
        .distinctUntilChanged()
        .flatMapLatest { p ->
            flow {
                emit(UiState.Loading)
                emit(repo.search(CatalogQuery(title = p.query, origin = p.origin, status = p.status, sort = p.sort)).toUiState())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    /** Etiquetas que existen en las obras ya cargadas (nunca inventadas), de más a menos frecuentes. */
    val availableTags: StateFlow<List<String>> = fetched
        .map { st ->
            val items = (st as? UiState.Content)?.data?.items.orEmpty()
            items.flatMap { w -> w.tags.map { it.trim() }.filter { it.isNotEmpty() } }
                .groupingBy { it }.eachCount().entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .take(40).map { it.key }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Resultado final: la respuesta del servidor + el filtro de etiquetas (la obra debe tener TODAS las elegidas). */
    val results: StateFlow<UiState<CatalogPage>> = combine(fetched, _params.map { it.tags }.distinctUntilChanged()) { st, tags ->
        if (st is UiState.Content && tags.isNotEmpty()) {
            val filtered = st.data.items.filter { w -> tags.all { t -> w.tags.any { it.equals(t, ignoreCase = true) } } }
            UiState.Content(CatalogPage(filtered, filtered.size))
        } else st
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    fun update(transform: (SearchParams) -> SearchParams) = _params.update(transform)
    fun retry() = _params.update { it.copy(nonce = it.nonce + 1) }
}
