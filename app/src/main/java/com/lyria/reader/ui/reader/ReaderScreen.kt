package com.lyria.reader.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lyria.reader.R
import com.lyria.reader.core.datastore.ReaderMode
import com.lyria.reader.core.datastore.ReaderPrefs
import com.lyria.reader.core.datastore.ReaderTheme
import com.lyria.reader.domain.Chapter
import com.lyria.reader.domain.ChapterContent
import com.lyria.reader.ui.common.ErrorState
import com.lyria.reader.ui.common.LoadingBox
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.UiState

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun readerBackground(theme: ReaderTheme) = when (theme) {
    ReaderTheme.Dark -> Color(0xFF0B0709)
    ReaderTheme.Light -> Color(0xFFFFFFFF)
    ReaderTheme.Sepia -> Color(0xFFF4ECD8)
}

private fun textColor(theme: ReaderTheme) = when (theme) {
    ReaderTheme.Dark -> Color(0xFFE6E0E1)
    ReaderTheme.Light -> Color(0xFF1A1A1A)
    ReaderTheme.Sepia -> Color(0xFF5B4636)
}

@Composable
fun ReaderScreen(
    mangaId: String,
    chapterId: String,
    onBack: () -> Unit,
    onOpenChapter: (Chapter) -> Unit,
) {
    val container = LocalContainer.current
    val vm: ReaderViewModel = viewModel(
        key = "reader-$mangaId-$chapterId",
        factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    mangaId, chapterId, container.catalogRepository, container.chapterRepository,
                    container.progressRepository, container.historyRepository, container.settingsStore, container.appScope, container.downloadRepository,
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()

    // Guarda la posición al salir de la pantalla.
    DisposableEffect(vm) { onDispose { vm.saveNow() } }

    // Mantiene la pantalla encendida mientras se lee.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize().background(readerBackground(prefs.theme))) {
        when (val s = state) {
            UiState.Loading -> LoadingBox()
            is UiState.Failed -> Column(Modifier.fillMaxSize()) {
                IconButton(onClick = onBack, modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = MaterialTheme.colorScheme.onSurface)
                }
                ErrorState(s.error, onRetry = vm::load)
            }
            is UiState.Content -> ReaderBody(s.data, prefs, vm, onBack, onOpenChapter)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderBody(
    data: ReaderData,
    prefs: ReaderPrefs,
    vm: ReaderViewModel,
    onBack: () -> Unit,
    onOpenChapter: (Chapter) -> Unit,
) {
    var controls by rememberSaveable { mutableStateOf(true) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var percent by remember { mutableIntStateOf(data.start.percent) }
    // Posición actual: permite cambiar de modo sin perder el sitio.
    // (sin estado: no hace falta recomponer en cada fotograma del desplazamiento)
    val pos = remember { intArrayOf(data.start.index, data.start.offsetPx) }
    val view = LocalView.current

    // Barras del sistema: se ocultan si modo inmersivo y controles escondidos (paridad web).
    DisposableEffect(controls, prefs.immersive) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val hideBars = prefs.immersive && !controls
        if (hideBars) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    DisposableEffect(prefs.keepScreenOn) {
        val window = view.context.findActivity()?.window
        if (prefs.keepScreenOn) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    val onPosition: (Int, Int, Int) -> Unit = { i, o, p ->
        pos[0] = i
        pos[1] = o
        percent = p
        vm.onPosition(i, o, p)
    }
    val openChapter: (Chapter) -> Unit = { vm.saveNow(); onOpenChapter(it) }
    val toggle = { controls = !controls }
    val isNovel = data.content is ChapterContent.Novel

    Box(Modifier.fillMaxSize()) {
        when (val c = data.content) {
            is ChapterContent.Novel -> NovelText(
                c.paragraphs, prefs, textColor(prefs.theme), pos[0], pos[1],
                data.neighbors, onPosition, openChapter, toggle,
            )
            is ChapterContent.Images -> {
                val urls = c.urls(prefs.quality == com.lyria.reader.core.datastore.ImageQuality.Saver)
                // Sin variante ligera en el servidor, se reduce la resolución al decodificar.
                val lowRes = prefs.quality == com.lyria.reader.core.datastore.ImageQuality.Saver && urls == c.full
                key(prefs.mode, prefs.rtl, prefs.fit, prefs.zoom, prefs.autoScroll, urls) {
                    if (prefs.mode == ReaderMode.Vertical) {
                        VerticalImages(
                    urls, pos[0], pos[1], data.neighbors, onPosition, openChapter, toggle,
                    contentScale = if (prefs.fit == com.lyria.reader.core.datastore.ReaderFit.Height) androidx.compose.ui.layout.ContentScale.FillHeight else androidx.compose.ui.layout.ContentScale.FillWidth,
                    zoom = prefs.zoom,
                    lowRes = lowRes,
                    autoScroll = prefs.autoScroll,
                    scrollSpeed = prefs.scrollSpeed,
                )
                    } else {
                        PagedImages(
                    urls, pos[0], prefs.rtl, data.neighbors, onPosition, openChapter, toggle,
                    contentScale = if (prefs.fit == com.lyria.reader.core.datastore.ReaderFit.Height) androidx.compose.ui.layout.ContentScale.FillHeight else androidx.compose.ui.layout.ContentScale.Fit,
                    zoom = prefs.zoom,
                    lowRes = lowRes,
                )
                    }
                }
            }
        }

        AnimatedVisibility(visible = controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter)) {
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 4.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(data.work.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.detail_chapter_label, data.chapter.number),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.reader_settings))
                    }
                }
            }
        }

        AnimatedVisibility(visible = controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) {
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        val prevOn = data.neighbors.previous != null
                        val nextOn = data.neighbors.next != null
                        androidx.compose.material3.FilledTonalButton(
                            onClick = { data.neighbors.previous?.let(openChapter) }, enabled = prevOn,
                            modifier = Modifier.weight(1f).height(52.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, Modifier.size(26.dp))
                            Text(stringResource(R.string.reader_prev_short), style = MaterialTheme.typography.labelLarge)
                        }
                        Text("$percent %", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp))
                        androidx.compose.material3.Button(
                            onClick = { data.neighbors.next?.let(openChapter) }, enabled = nextOn,
                            modifier = Modifier.weight(1f).height(52.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                        ) {
                            Text(stringResource(R.string.reader_next_short), style = MaterialTheme.typography.labelLarge)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(26.dp))
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        ReaderSettingsSheet(prefs, isNovel, onChange = vm::updatePrefs, onDismiss = { showSettings = false })
    }
}
