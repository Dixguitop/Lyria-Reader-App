package com.lyria.reader.ui.search

import com.lyria.reader.ui.common.PageHeader
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.lyria.reader.ui.downloads.DlIcons
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.lyria.reader.ui.common.FxCard
import com.lyria.reader.ui.common.SectionLabel
import com.lyria.reader.ui.common.appear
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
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

    androidx.compose.runtime.LaunchedEffect(Unit) {
        container.pendingSearchQuery.collect { q -> if (q != null) { vm.update { it.copy(query = q) }; container.pendingSearchQuery.value = null } }
    }
    val availableTags by vm.availableTags.collectAsStateWithLifecycle()
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val defaults = SearchParams()
    val activeCount = listOf(params.origin != null, params.status != null, params.sort != defaults.sort).count { it } + params.tags.size

    Column(Modifier.fillMaxSize()) {
        PageHeader("Explorar", "Encuentra tu próxima historia")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                shape = MaterialTheme.shapes.extraLarge,
                value = params.query,
                onValueChange = { q -> vm.update { it.copy(query = q) } },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            BadgedBox(badge = { if (activeCount > 0) Badge { Text(activeCount.toString()) } }) {
                FilledTonalIconButton(onClick = { showFilters = !showFilters }) {
                    Icon(DlIcons.Tune, contentDescription = "Filtros")
                }
            }
        }

        AnimatedVisibility(visible = showFilters, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            FxCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), corner = 20.dp) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("Filtros", Modifier.weight(1f))
                        if (activeCount > 0) TextButton(onClick = { vm.update { it.copy(origin = null, status = null, sort = defaults.sort, tags = emptySet()) } }) { Text("Limpiar") }
                    }
                    FilterGroup("Tipo") { ChipRow(ORIGINS, params.origin) { v -> vm.update { it.copy(origin = v) } } }
                    FilterGroup("Estado") { ChipRow(STATUSES, params.status) { v -> vm.update { it.copy(status = v) } } }
                    FilterGroup("Ordenar por") { ChipRow(SORTS, params.sort) { v -> vm.update { it.copy(sort = v ?: "followedCount") } } }
                    if (availableTags.isNotEmpty()) {
                        FilterGroup("Etiquetas (de las obras cargadas)") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(availableTags) { t ->
                                    val on = params.tags.any { it.equals(t, true) }
                                    FilterChip(
                                        selected = on,
                                        onClick = { vm.update { it.copy(tags = if (on) it.tags.filterNot { x -> x.equals(t, true) }.toSet() else it.tags + t) } },
                                        label = { Text(t) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        // Resumen de filtros activos cuando el panel está cerrado.
        if (!showFilters && params.tags.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(params.tags.toList()) { t ->
                    FilterChip(selected = true, onClick = { vm.update { it.copy(tags = it.tags - t) } }, label = { Text(t) })
                }
            }
        }

        when (val s = state) {
            UiState.Loading -> LoadingBox()
            is UiState.Failed -> ErrorState(s.error, onRetry = vm::retry)
            is UiState.Content -> {
                if (s.data.items.isEmpty()) {
                    Text(
                        if (params.tags.isNotEmpty()) "Ninguna de las obras cargadas tiene todas las etiquetas elegidas. Quita alguna o cambia los otros filtros."
                        else stringResource(R.string.search_empty),
                        modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        itemsIndexed(s.data.items, key = { _, w -> w.id }) { i, work ->
                            CoverCard(work.title, work.cover, onClick = { onOpenWork(work.id) }, modifier = Modifier.appear((i % 12) * 30))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun ChipRow(options: List<Option>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options) { o ->
            FilterChip(selected = selected == o.value, onClick = { onSelect(o.value) }, label = { Text(stringResource(o.label)) })
        }
    }
}
