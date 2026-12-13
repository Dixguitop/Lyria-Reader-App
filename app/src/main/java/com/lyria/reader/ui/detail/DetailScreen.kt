package com.lyria.reader.ui.detail

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.lyria.reader.R
import com.lyria.reader.domain.ChapterOrdering
import com.lyria.reader.domain.Work
import com.lyria.reader.ui.common.ErrorState
import com.lyria.reader.ui.common.LoadingBox
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.UiState

@StringRes
private fun statusLabel(status: String): Int = when (status) {
    "completed" -> R.string.status_completed
    "hiatus" -> R.string.status_hiatus
    "cancelled" -> R.string.status_cancelled
    else -> R.string.status_ongoing
}

@Composable
fun DetailScreen(workId: String, onBack: () -> Unit, onOpenChapter: (mangaId: String, chapterId: String) -> Unit) {
    val container = LocalContainer.current
    val vm: DetailViewModel = viewModel(
        key = "work-$workId",
        factory = viewModelFactory {
            initializer { DetailViewModel(
                workId, container.catalogRepository, container.libraryRepository, container.authRepository,
                container.progressRepository, container.historyRepository,
            ) }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val favorite by vm.isFavorite.collectAsStateWithLifecycle()
    val resume by vm.resume.collectAsStateWithLifecycle()
    val readIds by vm.readIds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(vm) {
        vm.messages.collect { snackbar.showSnackbar(context.getString(it)) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            when (val s = state) {
                UiState.Loading -> LoadingBox()
                is UiState.Failed -> ErrorState(s.error, onRetry = vm::load)
                is UiState.Content -> WorkContent(
                    s.data, favorite, resume?.let { it.chapterId to it.chapterNumber }, readIds,
                    onToggleFavorite = vm::toggleFavorite,
                    onOpenChapter = { onOpenChapter(workId, it) },
                    onMarkBatch = { ids, read -> vm.markBatchRead(ids, read) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkContent(
    work: Work,
    favorite: Boolean,
    resume: Pair<String, String>?,
    readIds: Set<String>,
    onToggleFavorite: () -> Unit,
    onOpenChapter: (String) -> Unit,
    onMarkBatch: (Collection<String>, Boolean) -> Unit,
) {
    val chapters = remember(work) { ChapterOrdering.forDisplay(work.chapters) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(setOf<String>()) }

    fun toggleSelect(id: String) {
        selected = if (id in selected) selected - id else selected + id
        if (selected.isEmpty()) selectionMode = false
    }
    fun enterSelection(id: String) {
        selectionMode = true
        selected = selected + id
    }
    fun clearSelection() {
        selectionMode = false
        selected = emptySet()
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                AsyncImage(
                    model = work.cover,
                    contentDescription = work.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(120.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Text(work.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.detail_author, work.author), style = MaterialTheme.typography.bodySmall)
                    if (work.artist != work.author) Text(stringResource(R.string.detail_artist, work.artist), style = MaterialTheme.typography.bodySmall)
                    Text(
                        listOfNotNull(stringResource(statusLabel(work.status)), work.year?.toString()).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (work.tags.isNotEmpty()) {
                        Text(
                            work.tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        item {
            if (resume != null) {
                Button(onClick = { onOpenChapter(resume.first) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.detail_continue, resume.second))
                }
            }
            Button(onClick = onToggleFavorite, modifier = Modifier.padding(16.dp)) {
                Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = null)
                Text(stringResource(if (favorite) R.string.fav_remove else R.string.fav_add), modifier = Modifier.padding(start = 8.dp))
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.detail_synopsis), style = MaterialTheme.typography.titleMedium)
                Text(
                    work.synopsis.ifBlank { stringResource(R.string.detail_no_synopsis) },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (expanded) Int.MAX_VALUE else 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
            }
        }
        item {
            Text(
                stringResource(R.string.detail_chapters, chapters.size),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
            )
        }
        if (chapters.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.detail_no_chapters), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        if (selectionMode) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(R.string.selection_count, selected.size),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            stringResource(R.string.selection_cancel),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { clearSelection() },
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            stringResource(R.string.selection_mark_read),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                onMarkBatch(selected, true)
                                clearSelection()
                            },
                        )
                        Text(
                            stringResource(R.string.selection_mark_unread),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                onMarkBatch(selected, false)
                                clearSelection()
                            },
                        )
                        Text(
                            stringResource(R.string.selection_select_all),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                selected = chapters.map { it.id }.toSet()
                            },
                        )
                    }
                }
            }
        }
        items(chapters, key = { it.id }) { ch ->
            val isSelected = ch.id in selected
            Column(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {
                            if (selectionMode) toggleSelect(ch.id)
                            else onOpenChapter(ch.id)
                        },
                        onLongClick = {
                            if (!selectionMode) enterSelection(ch.id)
                            else toggleSelect(ch.id)
                        },
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    buildString {
                        if (isSelected) append("✓ ")
                        append(stringResource(R.string.detail_chapter_label, ch.number))
                        if (ch.title.isNotBlank()) append(" — ").append(ch.title)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    listOfNotNull(
                        ch.lang.uppercase(), ch.publishAt?.take(10),
                        if (ch.id in readIds) stringResource(R.string.detail_read) else null,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        }
    }
}
