package com.lyria.reader.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.lyria.reader.ui.common.FxCard
import com.lyria.reader.ui.common.LyriaDialog
import kotlinx.coroutines.flow.map
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.lyria.reader.R
import com.lyria.reader.core.download.DownloadItem
import com.lyria.reader.core.download.DownloadRepository
import com.lyria.reader.core.download.DownloadState
import com.lyria.reader.core.download.FolderStatus
import com.lyria.reader.core.download.Formatters
import com.lyria.reader.core.download.NetState
import com.lyria.reader.core.download.NetworkMonitor
import com.lyria.reader.core.datastore.SettingsStore
import com.lyria.reader.ui.common.EmptyState
import com.lyria.reader.ui.common.LocalContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DownloadsViewModel(
    private val repo: DownloadRepository,
    network: NetworkMonitor,
    settings: SettingsStore,
) : ViewModel() {
    val items: StateFlow<List<DownloadItem>?> = repo.items
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val net: StateFlow<NetState> = network.state
    val wifiOnly: StateFlow<Boolean> = settings.downloadWifiOnly
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val totalBytes: StateFlow<Long> = repo.totalBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private fun run(block: suspend () -> Unit) { viewModelScope.launch { block() } }
    fun pause(i: DownloadItem) = run { repo.pause(i.mangaId, i.chapterId) }
    fun resume(i: DownloadItem) = run { repo.resume(i.mangaId, i.chapterId) }
    fun cancel(i: DownloadItem) = run { repo.cancel(i.mangaId, i.chapterId) }
    fun delete(i: DownloadItem) = run { repo.delete(i.mangaId, i.chapterId) }
    fun pauseWork(items: List<DownloadItem>) = run {
        items.filter { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED }.forEach { repo.pause(it.mangaId, it.chapterId) }
    }
    fun resumeWork(items: List<DownloadItem>) = run {
        items.filter { it.state == DownloadState.PAUSED || it.state == DownloadState.FAILED }.forEach { repo.resume(it.mangaId, it.chapterId) }
    }
    fun pauseAll() = run { repo.pauseAll() }
    fun resumeAll() = run { repo.resumeAll() }
    fun retryFailed() = run { repo.retryFailed() }
    fun cancelAll() = run { repo.cancelAll() }
    fun clearHistory() = run { repo.clearHistory() }
}

private enum class Confirm { CancelAll, Clear }

@Composable
fun DownloadsScreen(onBack: () -> Unit, onOpenWork: (String) -> Unit) {
    val container = LocalContainer.current
    val vm: DownloadsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { DownloadsViewModel(container.downloadRepository, container.networkMonitor, container.settingsStore) }
        },
    )
    val items by vm.items.collectAsStateWithLifecycle()
    val net by vm.net.collectAsStateWithLifecycle()
    val wifiOnly by vm.wifiOnly.collectAsStateWithLifecycle()
    val total by vm.totalBytes.collectAsStateWithLifecycle()
    val gate = rememberFolderGate()
    var folderOk by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(Unit) { folderOk = container.downloadRepository.folderStatus() is FolderStatus.Ready }

    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var menu by remember { mutableStateOf(false) }
    var cardConfirm by remember { mutableStateOf<Pair<DownloadItem, Boolean>?>(null) } // true = eliminar, false = cancelar

    val all = items.orEmpty()
    // Una tarjeta por obra (no por capítulo): al entrar se ven sus capítulos.
    val groups = all.groupBy { it.mangaId }.values.map { WorkGroup(it) }
    val sections = listOf(
        DownloadState.DOWNLOADING to R.string.dl_sec_active,
        DownloadState.QUEUED to R.string.dl_sec_queued,
        DownloadState.PAUSED to R.string.dl_sec_paused,
        DownloadState.FAILED to R.string.dl_sec_failed,
        DownloadState.COMPLETED to R.string.dl_sec_completed,
    )
    val hasRunning = all.any { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED }
    val hasPaused = all.any { it.state == DownloadState.PAUSED }
    val hasFailed = all.any { it.state == DownloadState.FAILED }
    val hasFinished = all.any { it.state == DownloadState.COMPLETED || it.state == DownloadState.FAILED }
    val hasCancelable = hasRunning || hasPaused

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.dl_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.dl_summary_used, Formatters.bytes(total)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menu = true }, enabled = hasCancelable || hasFinished) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.dl_more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (hasCancelable) DropdownMenuItem(text = { Text(stringResource(R.string.dl_cancel_all)) }, onClick = { menu = false; confirm = Confirm.CancelAll })
                    if (hasFinished) DropdownMenuItem(text = { Text(stringResource(R.string.dl_clear_history)) }, onClick = { menu = false; confirm = Confirm.Clear })
                }
            }
        }

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!folderOk) item("b-folder") { Banner(stringResource(R.string.dl_banner_folder), action = stringResource(R.string.dl_gate_pick)) { gate.require { folderOk = true } } }
            if (!net.online) item("b-off") { Banner(stringResource(R.string.dl_banner_offline)) }
            else if (wifiOnly && !net.unmetered) item("b-wifi") { Banner(stringResource(R.string.dl_banner_wifi)) }

            if (hasRunning || hasPaused || hasFailed) item("controls") {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasRunning) GlobalButton(DlIcons.Pause, R.string.dl_pause_all, vm::pauseAll)
                    if (hasPaused) GlobalButton(Icons.Filled.PlayArrow, R.string.dl_resume_all, vm::resumeAll)
                    if (hasFailed) GlobalButton(Icons.Filled.Refresh, R.string.dl_retry_failed, vm::retryFailed)
                }
            }
            if (groups.isNotEmpty()) item("chips") {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("${stringResource(R.string.dl_title)} ${groups.size}") })
                    sections.forEach { (st, label) ->
                        val n = groups.count { it.state == st }
                        if (n > 0) FilterChip(selected = filter == st.name, onClick = { filter = if (filter == st.name) null else st.name }, label = { Text("${stringResource(label)} $n") })
                    }
                }
            }
            if (items != null && all.isEmpty()) item("empty") {
                EmptyState(DlIcons.Download, stringResource(R.string.dl_empty_title) + "\n" + stringResource(R.string.dl_empty_text))
            }
            sections.forEach { (st, label) ->
                val list = groups.filter { it.state == st }
                if (list.isNotEmpty() && (filter == null || filter == st.name)) {
                    item("h-${st.name}") {
                        Text("${stringResource(label)} · ${list.size}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
                    }
                    items(list, key = { it.mangaId }) { g ->
                        WorkGroupCard(
                            g, onOpen = { onOpenWork(g.mangaId) },
                            onPause = { vm.pauseWork(g.items) }, onResume = { vm.resumeWork(g.items) },
                        )
                    }
                }
            }
        }
    }

    cardConfirm?.let { (item, isDelete) ->
        com.lyria.reader.ui.common.LyriaAlert(
            onDismissRequest = { cardConfirm = null },
            title = stringResource(if (isDelete) R.string.dl_confirm_delete_title else R.string.dl_confirm_cancel_title),
            text = {
                Text(if (isDelete) stringResource(R.string.dl_confirm_delete_text, item.workTitle, item.chapterNumber) else stringResource(R.string.dl_confirm_cancel_text))
            },
            confirmButton = { TextButton(onClick = { if (isDelete) vm.delete(item) else vm.cancel(item); cardConfirm = null }) { Text(stringResource(if (isDelete) R.string.dl_delete else R.string.dl_cancel)) } },
            dismissButton = { TextButton(onClick = { cardConfirm = null }) { Text(stringResource(R.string.dl_keep)) } },
        )
    }
    confirm?.let { c ->
        val (t, x) = if (c == Confirm.CancelAll) R.string.dl_confirm_cancel_all_title to R.string.dl_confirm_cancel_all_text else R.string.dl_confirm_clear_title to R.string.dl_confirm_clear_text
        com.lyria.reader.ui.common.LyriaAlert(
            onDismissRequest = { confirm = null },
            title = stringResource(t), text = { Text(stringResource(x)) },
            confirmButton = {
                TextButton(onClick = { if (c == Confirm.CancelAll) vm.cancelAll() else vm.clearHistory(); confirm = null }) {
                    Text(stringResource(if (c == Confirm.CancelAll) R.string.dl_cancel_all else R.string.dl_clear_history))
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.dl_keep)) } },
        )
    }
}

@Composable
private fun GlobalButton(icon: ImageVector, label: Int, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, shape = RoundedCornerShape(14.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(label), modifier = Modifier.padding(start = 6.dp), maxLines = 1)
    }
}

@Composable
private fun Banner(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            if (action != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
internal fun DownloadCard(
    item: DownloadItem, onPause: () -> Unit, onResume: () -> Unit, onRetry: () -> Unit, onCancel: () -> Unit, onDelete: () -> Unit,
    onClick: (() -> Unit)? = null,
) {
    val live = item.live
    val stateColor = when (item.state) {
        DownloadState.DOWNLOADING -> MaterialTheme.colorScheme.primary
        DownloadState.FAILED -> MaterialTheme.colorScheme.error
        DownloadState.COMPLETED -> Color(0xFF4CAF50)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val stateLabel = when (item.state) {
        DownloadState.DOWNLOADING -> R.string.dl_state_downloading
        DownloadState.QUEUED -> R.string.dl_state_queued
        DownloadState.PAUSED -> R.string.dl_state_paused
        DownloadState.COMPLETED -> R.string.dl_state_completed
        DownloadState.FAILED -> R.string.dl_state_failed
    }
    FxCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = item.cover, contentDescription = item.workTitle, contentScale = ContentScale.Crop,
                modifier = Modifier.width(56.dp).height(80.dp).clip(RoundedCornerShape(10.dp)),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.workTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.dl_chapter_label, item.chapterNumber) + if (item.isNovel) " · " + stringResource(R.string.dl_novel_label) else "",
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(stateLabel), style = MaterialTheme.typography.labelMedium, color = stateColor)
                if (item.state != DownloadState.COMPLETED && item.state != DownloadState.FAILED) {
                    val p = item.percent
                    if (item.state == DownloadState.DOWNLOADING && item.totalPages == 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth(), strokeCap = androidx.compose.ui.graphics.StrokeCap.Round)
                    val parts = buildList {
                        add("$p%")
                        if (item.totalPages > 0) add(stringResource(R.string.dl_pages_progress, item.donePages, item.totalPages))
                        if (live != null && live.bytesPerSec > 0) add(Formatters.speed(live.bytesPerSec))
                    }
                    Text(parts.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val bytes = live?.bytes ?: item.bytes
                    val sizeLine = buildList {
                        if (bytes > 0) add(live?.estTotalBytes?.let { stringResource(R.string.dl_size_of, Formatters.bytes(bytes), Formatters.bytes(it)) } ?: Formatters.bytes(bytes))
                        live?.etaSeconds?.let { add(stringResource(R.string.dl_eta, Formatters.eta(it))) }
                    }
                    if (sizeLine.isNotEmpty()) Text(sizeLine.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (item.state == DownloadState.COMPLETED) {
                    Text(
                        listOfNotNull(
                            if (item.isNovel) null else stringResource(R.string.dl_pages_progress, item.totalPages, item.totalPages),
                            Formatters.bytes(item.bytes),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (item.error != null) {
                    Text(item.error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (item.state) {
                    DownloadState.DOWNLOADING, DownloadState.QUEUED -> { Act(DlIcons.Pause, R.string.dl_pause, onPause); Act(Icons.Filled.Close, R.string.dl_cancel, onCancel, subtle = true) }
                    DownloadState.PAUSED -> { Act(Icons.Filled.PlayArrow, R.string.dl_resume, onResume); Act(Icons.Filled.Close, R.string.dl_cancel, onCancel, subtle = true) }
                    DownloadState.FAILED -> { Act(Icons.Filled.Refresh, R.string.dl_retry, onRetry); Act(Icons.Filled.Close, R.string.dl_cancel, onCancel, subtle = true) }
                    DownloadState.COMPLETED -> Act(Icons.Filled.Delete, R.string.dl_delete, onDelete, subtle = true)
                }
            }
        }
    }
}

@Composable
private fun Act(icon: ImageVector, label: Int, onClick: () -> Unit, subtle: Boolean = false) {
    if (subtle) IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) { Icon(icon, contentDescription = stringResource(label)) }
    else FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(40.dp)) { Icon(icon, contentDescription = stringResource(label)) }
}


/** Capítulos de una misma obra dentro del Centro de descargas. */
internal class WorkGroup(val items: List<DownloadItem>) {
    val mangaId = items.first().mangaId
    val title = items.first().workTitle
    val cover = items.firstOrNull { it.cover != null }?.cover
    fun count(s: DownloadState) = items.count { it.state == s }
    /** Estado que manda sobre la obra: lo activo primero, lo terminado al final. */
    val state: DownloadState = when {
        count(DownloadState.DOWNLOADING) > 0 -> DownloadState.DOWNLOADING
        count(DownloadState.QUEUED) > 0 -> DownloadState.QUEUED
        count(DownloadState.PAUSED) > 0 -> DownloadState.PAUSED
        count(DownloadState.FAILED) > 0 -> DownloadState.FAILED
        else -> DownloadState.COMPLETED
    }
}

@Composable
internal fun WorkGroupCard(g: WorkGroup, onOpen: () -> Unit, onPause: () -> Unit, onResume: () -> Unit) {
    val unfinished = g.items.filter { it.state != DownloadState.COMPLETED }
    val speed = g.items.sumOf { it.live?.bytesPerSec ?: 0L }
    val bytes = g.items.sumOf { it.live?.bytes ?: it.bytes }
    val pct = if (unfinished.isEmpty()) 100 else unfinished.sumOf { it.percent } / unfinished.size
    val labels = listOf(
        DownloadState.DOWNLOADING to R.string.dl_state_downloading, DownloadState.QUEUED to R.string.dl_state_queued,
        DownloadState.PAUSED to R.string.dl_state_paused, DownloadState.FAILED to R.string.dl_state_failed,
        DownloadState.COMPLETED to R.string.dl_state_completed,
    )
    val summary = labels.mapNotNull { (st, l) -> g.count(st).takeIf { it > 0 }?.let { "$it ${stringResource(l).lowercase()}" } }.joinToString(" · ")
    val stateColor = when (g.state) {
        DownloadState.DOWNLOADING -> MaterialTheme.colorScheme.primary
        DownloadState.FAILED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    FxCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = g.cover, contentDescription = g.title, contentScale = ContentScale.Crop,
                modifier = Modifier.width(64.dp).height(92.dp).clip(RoundedCornerShape(12.dp)),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(g.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(summary, style = MaterialTheme.typography.labelMedium, color = stateColor, maxLines = 2)
                if (unfinished.isNotEmpty() && g.state != DownloadState.FAILED) {
                    LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth(), strokeCap = androidx.compose.ui.graphics.StrokeCap.Round)
                    Text(
                        listOfNotNull("$pct%", if (speed > 0) Formatters.speed(speed) else null, if (bytes > 0) Formatters.bytes(bytes) else null).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        stringResource(R.string.dl_summary_used, Formatters.bytes(g.items.sumOf { it.bytes })),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when (g.state) {
                DownloadState.DOWNLOADING, DownloadState.QUEUED -> Act(DlIcons.Pause, R.string.dl_pause, onPause)
                DownloadState.PAUSED -> Act(Icons.Filled.PlayArrow, R.string.dl_resume, onResume)
                DownloadState.FAILED -> Act(Icons.Filled.Refresh, R.string.dl_retry, onResume)
                DownloadState.COMPLETED -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ───────────────────────── Capítulos de una obra ─────────────────────────

class WorkDownloadsViewModel(private val repo: DownloadRepository, private val mangaId: String) : ViewModel() {
    val items: StateFlow<List<DownloadItem>?> = repo.chapterItems(mangaId)
        .map { m -> m.values.sortedByDescending { it.chapterNumber.toDoubleOrNull() ?: 0.0 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private fun run(block: suspend () -> Unit) { viewModelScope.launch { block() } }
    fun pause(i: DownloadItem) = run { repo.pause(i.mangaId, i.chapterId) }
    fun resume(i: DownloadItem) = run { repo.resume(i.mangaId, i.chapterId) }
    fun cancel(i: DownloadItem) = run { repo.cancel(i.mangaId, i.chapterId) }
    fun delete(i: DownloadItem) = run { repo.delete(i.mangaId, i.chapterId) }
    fun deleteWork() = run { repo.deleteWork(mangaId) }
}

@Composable
fun WorkDownloadsScreen(mangaId: String, onBack: () -> Unit, onOpenWork: (String) -> Unit, onOpenChapter: (String, String) -> Unit) {
    val container = LocalContainer.current
    val vm: WorkDownloadsViewModel = viewModel(
        key = "wd-$mangaId",
        factory = viewModelFactory { initializer { WorkDownloadsViewModel(container.downloadRepository, mangaId) } },
    )
    val list by vm.items.collectAsStateWithLifecycle()
    var cardConfirm by remember { mutableStateOf<Pair<DownloadItem, Boolean>?>(null) }
    var confirmWork by remember { mutableStateOf(false) }
    val chapters = list.orEmpty()
    val first = chapters.firstOrNull()

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
            Text(first?.workTitle.orEmpty(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = { confirmWork = true }, enabled = chapters.isNotEmpty()) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.dl_delete_work))
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item("open") {
                OutlinedButton(onClick = { onOpenWork(mangaId) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(R.string.dl_open_work))
                }
            }
            items(chapters, key = { it.chapterId }) { c ->
                DownloadCard(
                    c, onPause = { vm.pause(c) }, onResume = { vm.resume(c) }, onRetry = { vm.resume(c) },
                    onCancel = { cardConfirm = c to false }, onDelete = { cardConfirm = c to true },
                    onClick = if (c.state == DownloadState.COMPLETED) ({ onOpenChapter(c.mangaId, c.chapterId) }) else null,
                )
            }
        }
    }

    cardConfirm?.let { (item, isDelete) ->
        LyriaDialog(
            onDismiss = { cardConfirm = null }, icon = Icons.Filled.Delete,
            title = stringResource(if (isDelete) R.string.dl_confirm_delete_title else R.string.dl_confirm_cancel_title),
            actions = {
                TextButton(onClick = { cardConfirm = null }) { Text(stringResource(R.string.dl_keep)) }
                Button(onClick = { if (isDelete) vm.delete(item) else vm.cancel(item); cardConfirm = null }) { Text(stringResource(if (isDelete) R.string.dl_delete else R.string.dl_cancel)) }
            },
        ) {
            Text(if (isDelete) stringResource(R.string.dl_confirm_delete_text, item.workTitle, item.chapterNumber) else stringResource(R.string.dl_confirm_cancel_text))
        }
    }
    if (confirmWork) {
        LyriaDialog(
            onDismiss = { confirmWork = false }, icon = Icons.Filled.Delete, title = stringResource(R.string.dl_delete_work),
            actions = {
                TextButton(onClick = { confirmWork = false }) { Text(stringResource(R.string.dl_keep)) }
                Button(onClick = { vm.deleteWork(); confirmWork = false; onBack() }) { Text(stringResource(R.string.dl_delete)) }
            },
        ) { Text(stringResource(R.string.dl_confirm_delete_work_text, first?.workTitle.orEmpty())) }
    }
}
