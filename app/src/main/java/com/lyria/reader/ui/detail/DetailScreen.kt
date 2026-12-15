package com.lyria.reader.ui.detail

import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Close
import androidx.activity.compose.BackHandler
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
import com.lyria.reader.core.download.DownloadItem
import com.lyria.reader.core.download.DownloadState
import com.lyria.reader.core.download.EnqueueResult
import com.lyria.reader.domain.Chapter
import com.lyria.reader.domain.ChapterOrdering
import com.lyria.reader.ui.downloads.DlIcons
import com.lyria.reader.ui.downloads.rememberFolderGate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import com.lyria.reader.domain.Work
import androidx.compose.animation.animateContentSize
import com.lyria.reader.ui.common.FxCard
import com.lyria.reader.ui.common.SectionLabel
import com.lyria.reader.ui.common.appear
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
                container.progressRepository, container.historyRepository, container.downloadRepository,
            ) }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val favorite by vm.isFavorite.collectAsStateWithLifecycle()
    val resume by vm.resume.collectAsStateWithLifecycle()
    val readIds by vm.readIds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val dlStates by vm.downloadStates.collectAsStateWithLifecycle()
    val gate = rememberFolderGate()

    LaunchedEffect(vm) {
        vm.messages.collect { snackbar.showSnackbar(context.getString(it)) }
    }
    LaunchedEffect(vm) {
        vm.enqueued.collect { r ->
            when (r) {
                is EnqueueResult.Queued -> snackbar.showSnackbar(
                    if (r.queued > 0) context.resources.getQuantityString(R.plurals.dl_snack_queued, r.queued, r.queued)
                    else context.getString(R.string.dl_snack_nothing_new),
                )
                is EnqueueResult.FolderNotReady -> gate.require { }
            }
        }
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
                    dlStates = dlStates,
                    onDownload = { list -> gate.require { vm.download(list) } },
                    onPauseDl = vm::pauseDownload, onResumeDl = vm::resumeDownload,
                    onCancelDl = vm::cancelDownload, onDeleteDl = vm::deleteDownload,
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
    dlStates: Map<String, DownloadItem>,
    onDownload: (List<Chapter>) -> Unit,
    onPauseDl: (String) -> Unit,
    onResumeDl: (String) -> Unit,
    onCancelDl: (String) -> Unit,
    onDeleteDl: (String) -> Unit,
) {
    var removeTarget by remember { mutableStateOf<String?>(null) }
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

    BackHandler(enabled = selectionMode) { clearSelection() }

    removeTarget?.let { id ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(stringResource(R.string.dl_confirm_delete_title)) },
            text = { Text(stringResource(R.string.dl_confirm_delete_text, work.title, chapters.firstOrNull { it.id == id }?.number.orEmpty())) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { onDeleteDl(id); removeTarget = null }) { Text(stringResource(R.string.dl_delete)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { removeTarget = null }) { Text(stringResource(R.string.dl_keep)) } },
        )
    }

    Column(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (work.offline) item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    stringResource(R.string.dl_offline_banner) + ". " + stringResource(R.string.dl_offline_chapters_only),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        item {
            FxCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).appear(0), corner = 22.dp) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AsyncImage(
                        model = work.cover,
                        contentDescription = work.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(112.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        Text(work.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        if (work.author.isNotBlank()) Text(stringResource(R.string.detail_author, work.author), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (work.artist.isNotBlank() && work.artist != work.author) Text(stringResource(R.string.detail_artist, work.artist), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            InfoPill(stringResource(statusLabel(work.status)), strong = true)
                            work.year?.let { InfoPill(it.toString()) }
                        }
                        InfoPill(stringResource(R.string.detail_chapters, chapters.size))
                    }
                }
            }
        }
        if (work.tags.isNotEmpty()) item {
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) { items(work.tags) { t -> InfoPill(t) } }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (resume != null) {
                    Button(onClick = { onOpenChapter(resume.first) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text(stringResource(R.string.detail_continue, resume.second))
                    }
                }
                // Acciones secundarias, compactas y lado a lado.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!work.offline && chapters.isNotEmpty()) {
                        CompactAction(DlIcons.Download, stringResource(R.string.dl_download_all), Modifier.weight(1f)) { onDownload(chapters) }
                    }
                    CompactAction(
                        if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        stringResource(if (favorite) R.string.fav_remove else R.string.fav_add),
                        Modifier.weight(1f), highlighted = favorite, onClick = onToggleFavorite,
                    )
                }
            }
        }
        item {
            val synopsis = work.synopsis.ifBlank { stringResource(R.string.detail_no_synopsis) }
            val long = synopsis.length > 220
            FxCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), corner = 20.dp) {
                Column(
                    Modifier.padding(16.dp).animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionLabel(stringResource(R.string.detail_synopsis))
                    Text(
                        synopsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (expanded || !long) Int.MAX_VALUE else 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (long) {
                        Text(
                            stringResource(if (expanded) R.string.detail_less else R.string.detail_more),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { expanded = !expanded }.padding(vertical = 4.dp),
                        )
                    }
                }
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
        items(chapters, key = { it.id }) { ch ->
            val isSelected = ch.id in selected
            Row(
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
                    .background(
                        animateColorAsState(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
                            label = "seleccion",
                        ).value,
                    )
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    buildString {
                        if (isSelected) append("● ")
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
                if (!selectionMode) ChapterDownloadControl(
                    dlStates[ch.id], canDownload = !work.offline,
                    onDownload = { onDownload(listOf(ch)) }, onPause = { onPauseDl(ch.id) }, onResume = { onResumeDl(ch.id) },
                    onCancel = { onCancelDl(ch.id) }, onRemove = { removeTarget = ch.id },
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        }
    }
    AnimatedVisibility(selectionMode, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text(
                    stringResource(R.string.selection_count, selected.size),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                )
                Row(Modifier.fillMaxWidth()) {
                    if (!work.offline) SelectionAction(DlIcons.Download, R.string.dl_download_selected) {
                        onDownload(chapters.filter { it.id in selected }); clearSelection()
                    }
                    SelectionAction(Icons.Filled.CheckCircle, R.string.selection_mark_read) { onMarkBatch(selected, true); clearSelection() }
                    SelectionAction(Icons.Filled.Refresh, R.string.selection_mark_unread) { onMarkBatch(selected, false); clearSelection() }
                    SelectionAction(Icons.Filled.Menu, R.string.selection_select_all) { selected = chapters.map { it.id }.toSet() }
                    SelectionAction(Icons.Filled.Close, R.string.selection_cancel) { clearSelection() }
                }
            }
        }
    }
    }
}

@Composable
private fun InfoPill(text: String, strong: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Text(
        text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        color = if (strong) scheme.onPrimary else scheme.onSurfaceVariant,
        modifier = Modifier.clip(shape)
            .background(if (strong) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Botón secundario minimalista: contorno fino, icono pequeño y texto corto. */
@Composable
private fun CompactAction(icon: ImageVector, label: String, modifier: Modifier = Modifier, highlighted: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (highlighted) scheme.primary else scheme.onSurface
    OutlinedButton(
        onClick = onClick, modifier = modifier.height(40.dp), shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (highlighted) scheme.primary else scheme.outline.copy(alpha = 0.5f)),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
        Text(label, modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ChapterDownloadControl(
    item: DownloadItem?, canDownload: Boolean,
    onDownload: () -> Unit, onPause: () -> Unit, onResume: () -> Unit, onCancel: () -> Unit, onRemove: () -> Unit,
) {
    when (item?.state) {
        null -> if (canDownload) IconButton(onClick = onDownload) {
            Icon(DlIcons.Download, contentDescription = stringResource(R.string.dl_download_selected), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DownloadState.COMPLETED -> IconButton(onClick = onRemove) {
            Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.dl_downloaded), tint = MaterialTheme.colorScheme.primary)
        }
        DownloadState.DOWNLOADING -> IconButton(onClick = onPause) {
            Box(contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(progress = { (item?.percent ?: 0) / 100f }, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                Icon(DlIcons.Pause, contentDescription = stringResource(R.string.dl_pause), modifier = Modifier.size(14.dp))
            }
        }
        DownloadState.QUEUED -> IconButton(onClick = onCancel) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.dl_cancel), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DownloadState.PAUSED -> IconButton(onClick = onResume) {
            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.dl_resume), tint = MaterialTheme.colorScheme.primary)
        }
        DownloadState.FAILED -> IconButton(onClick = onResume) {
            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.dl_retry), tint = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun RowScope.SelectionAction(icon: ImageVector, label: Int, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}
