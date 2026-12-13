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
import kotlinx.coroutines.flow.debounce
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
    /** Se incrementa para forzar un reintento con los mismos filtros. */
    val nonce: Int = 0,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(repo: CatalogRepository) : ViewModel() {
    private val _params = MutableStateFlow(SearchParams())
    val params: StateFlow<SearchParams> = _params.asStateFlow()

    val results: StateFlow<UiState<CatalogPage>> = _params
        .debounce(350)
        .distinctUntilChanged()
        .flatMapLatest { p ->
            flow {
                emit(UiState.Loading)
                emit(repo.search(CatalogQuery(title = p.query, origin = p.origin, status = p.status, sort = p.sort)).toUiState())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    fun update(transform: (SearchParams) -> SearchParams) = _params.update(transform)
    fun retry() = _params.update { it.copy(nonce = it.nonce + 1) }
}
