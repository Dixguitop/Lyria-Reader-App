package com.lyria.reader.ui.search

import com.lyria.reader.ui.common.PageHeader
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lyria.reader.R
import com.lyria.reader.ui.common.CoverCard
import com.lyria.reader.ui.common.ErrorState
import com.lyria.reader.ui.common.LoadingBox
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.UiState

private data class Option(val value: String?, @StringRes val label: Int)

private val ORIGINS = listOf(Option(null, R.string.origin_all), Option("ja", R.string.origin_manga), Option("ko", R.string.origin_manhwa), Option("zh", R.string.origin_manhua))
private val STATUSES = listOf(Option(null, R.string.status_all), Option("ongoing", R.string.status_ongoing), Option("completed", R.string.status_completed), Option("hiatus", R.string.status_hiatus))
private val SORTS = listOf(Option("followedCount", R.string.sort_popular), Option("latest", R.string.sort_latest), Option("rating", R.string.sort_rating), Option("title", R.string.sort_title))

@Composable
fun SearchScreen(onOpenWork: (String) -> Unit) {
    val container = LocalContainer.current
    val vm: SearchViewModel = viewModel(factory = viewModelFactory { initializer { SearchViewModel(container.catalogRepository) } })
    val params by vm.params.collectAsStateWithLifecycle()
    val state by vm.results.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        PageHeader("Explorar", "Encuentra tu próxima historia")
        OutlinedTextField(
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            shape = MaterialTheme.shapes.extraLarge,
            value = params.query,
            onValueChange = { q -> vm.update { it.copy(query = q) } },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ChipRow(ORIGINS, params.origin) { v -> vm.update { it.copy(origin = v) } }
        ChipRow(STATUSES, params.status) { v -> vm.update { it.copy(status = v) } }
        ChipRow(SORTS, params.sort) { v -> vm.update { it.copy(sort = v ?: "followedCount") } }

        when (val s = state) {
            UiState.Loading -> LoadingBox()
            is UiState.Failed -> ErrorState(s.error, onRetry = vm::retry)
            is UiState.Content -> {
                if (s.data.items.isEmpty()) {
                    Text(stringResource(R.string.search_empty), modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(110.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (s.data.total > s.data.items.size) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    stringResource(R.string.search_count, s.data.items.size, s.data.total),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(s.data.items, key = { it.id }) { work ->
                            CoverCard(work.title, work.cover, onClick = { onOpenWork(work.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChipRow(options: List<Option>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 4.dp),
    ) {
        items(options) { o ->
            FilterChip(selected = selected == o.value, onClick = { onSelect(o.value) }, label = { Text(stringResource(o.label)) })
        }
    }
}
