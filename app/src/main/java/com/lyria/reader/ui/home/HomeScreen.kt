package com.lyria.reader.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.lyria.reader.ui.common.appear
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lyria.reader.R
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.ui.common.CoverCard
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.MaintenanceState
import com.lyria.reader.ui.common.UiState
import com.lyria.reader.ui.common.failureMessage

@Composable
fun HomeScreen(onOpenWork: (String) -> Unit, onOpenChapter: (mangaId: String, chapterId: String) -> Unit) {
    val container = LocalContainer.current
    val vm: HomeViewModel = viewModel(factory = viewModelFactory { initializer { HomeViewModel(container.catalogRepository, container.historyRepository) } })
    val shelves by vm.shelves.collectAsStateWithLifecycle()
    val continueReading by vm.continueReading.collectAsStateWithLifecycle()

    val maintenance = shelves.values.any { it is UiState.Failed && it.error == ApiResult.Maintenance }
    if (maintenance) {
        MaintenanceState(onRetry = vm::load)
        return
    }

    LazyColumn(contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        (shelves[Shelf.Trending] as? UiState.Content)?.data?.firstOrNull()?.let { top ->
            item(key = "hero") { Hero(top.title, top.cover) { onOpenWork(top.id) } }
        }
        if (continueReading.isNotEmpty()) {
            item(key = "continue") {
                Column {
                    SectionHeader(stringResource(R.string.continue_reading))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(continueReading, key = { it.mangaId }) { e ->
                            CoverCard(
                                e.mangaTitle, com.lyria.reader.core.network.AssetUrls.resolve(e.coverRaw),
                                onClick = { onOpenChapter(e.mangaId, e.chapterId) },
                                modifier = Modifier.width(120.dp),
                                subtitle = stringResource(R.string.continue_subtitle, e.chapterNumber, e.percent),
                            )
                        }
                    }
                }
            }
        }
        items(Shelf.entries) { shelf ->
            Column {
                SectionHeader(stringResource(shelf.title))
                when (val s = shelves[shelf]) {
                    is UiState.Content -> LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(s.data, key = { it.id }) { work ->
                            CoverCard(work.title, work.cover, onClick = { onOpenWork(work.id) }, modifier = Modifier.width(120.dp).appear())
                        }
                    }
                    is UiState.Failed -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text(failureMessage(s.error), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = vm::load) { Text(stringResource(R.string.retry)) }
                    }
                    else -> CircularProgressIndicator(Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(20.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 10.dp))
    }
}

/** Obra destacada: la primera de tendencias. */
@Composable
private fun Hero(title: String, cover: String?, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(220.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(cover, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f)))))
        Text(
            title, maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineSmall, color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
        )
    }
}
