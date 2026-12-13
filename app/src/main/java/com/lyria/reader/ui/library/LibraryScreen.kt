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
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // Al entrar a la pestaña se refresca (el servidor es la fuente de verdad).
    LaunchedEffect(session) {
        if (session is SessionState.LoggedIn) container.libraryRepository.refresh()
    }

    if (session !is SessionState.LoggedIn) {
        EmptyState(Icons.Filled.Lock, stringResource(R.string.library_login))
        return
    }
    val data = lists ?: run { LoadingBox(); return }

    Column(Modifier.fillMaxSize()) {
        PageHeader("Tu biblioteca", "Tus listas, siempre a mano")
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            LibraryRepository.LIST_KEYS.forEachIndexed { i, key ->
                Tab(
                    selected = tab == i, onClick = { tab = i },
                    text = { Text("${stringResource(labelFor(key))} (${data[key].orEmpty().size})") },
                )
            }
        }
        val items = data[LibraryRepository.LIST_KEYS[tab]].orEmpty()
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
