package com.lyria.reader.ui.library

import com.lyria.reader.ui.common.PageHeader
import com.lyria.reader.ui.common.EmptyState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyria.reader.R
import com.lyria.reader.data.LibraryRepository
import com.lyria.reader.data.SessionState
import com.lyria.reader.core.network.AssetUrls
import com.lyria.reader.ui.downloads.DlIcons
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.remember
import com.lyria.reader.ui.common.CoverCard
import com.lyria.reader.ui.common.LoadingBox
import com.lyria.reader.ui.common.LocalContainer

@StringRes
private fun labelFor(key: String): Int = when (key) {
    "favoritos" -> R.string.lib_favoritos
    "leyendo" -> R.string.lib_leyendo
    "pendientes" -> R.string.lib_pendientes
    "planeados" -> R.string.lib_planeados
    "completados" -> R.string.lib_completados
    "pausados" -> R.string.lib_pausados
    else -> R.string.lib_abandonados
}

@Composable
fun LibraryScreen(onOpenWork: (String) -> Unit) {
    val container = LocalContainer.current
    val session by container.authRepository.state.collectAsStateWithLifecycle()
    val lists by container.libraryRepository.lists.collectAsStateWithLifecycle()
    val net by container.networkMonitor.state.collectAsStateWithLifecycle()
    val offlineRows by container.downloadRepository.offlineLibrary.collectAsStateWithLifecycle(initialValue = emptyList())
    val loggedIn = session is SessionState.LoggedIn
    val keys = LibraryRepository.LIST_KEYS
    val downloadedTab = keys.size
    // Sin conexión, la pestaña inicial es la de descargas (se decide una sola vez al entrar).
    var tab by rememberSaveable { mutableIntStateOf(if (net.online) 0 else downloadedTab) }

    // Al entrar a la pestaña se refresca (el servidor es la fuente de verdad).
    LaunchedEffect(session) {
        if (loggedIn) container.libraryRepository.refresh()
    }

    // Sin sesión solo existe la pestaña de descargas (no necesita cuenta ni internet).
    val effectiveTab = if (loggedIn) tab.coerceIn(0, downloadedTab) else downloadedTab
    val tabKeys: List<Int> = if (loggedIn) (0..downloadedTab).toList() else listOf(downloadedTab)

    Column(Modifier.fillMaxSize()) {
        PageHeader("Tu biblioteca", "Tus listas, siempre a mano")
        ScrollableTabRow(selectedTabIndex = tabKeys.indexOf(effectiveTab).coerceAtLeast(0), edgePadding = 8.dp) {
            tabKeys.forEach { i ->
                val label = if (i == downloadedTab) "${stringResource(R.string.lib_tab_downloaded)} (${offlineRows.size})"
                else "${stringResource(labelFor(keys[i]))} (${lists?.get(keys[i]).orEmpty().size})"
                Tab(selected = effectiveTab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }
        if (!loggedIn) {
            Text(
                stringResource(R.string.library_login),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (effectiveTab == downloadedTab) {
            if (offlineRows.isEmpty()) {
                EmptyState(DlIcons.Download, stringResource(R.string.dl_lib_empty_title) + "\n" + stringResource(R.string.dl_lib_empty_text))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(110.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(offlineRows, key = { it.mangaId }) { row ->
                        val res = androidx.compose.ui.platform.LocalContext.current.resources
                        val sub = buildString {
                            append(res.getQuantityString(R.plurals.dl_chapters_count, row.chapterCount, row.chapterCount))
                            if (row.lastReadNumber != null && row.lastReadPercent != null) {
                                append(" · ").append(res.getString(R.string.dl_last_read, row.lastReadNumber, row.lastReadPercent))
                            }
                        }
                        CoverCard(row.title, row.coverUri ?: AssetUrls.resolve(row.coverRaw), onClick = { onOpenWork(row.mangaId) }, subtitle = sub)
                    }
                }
            }
            return@Column
        }
        val data = lists
        if (data == null) { LoadingBox(); return@Column }
        val items = data[keys[effectiveTab]].orEmpty()
        if (items.isEmpty()) {
            EmptyState(Icons.Filled.FavoriteBorder, stringResource(R.string.library_empty))
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(110.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    CoverCard(item.title, item.cover, onClick = { onOpenWork(item.id) })
                }
            }
        }
    }
}
