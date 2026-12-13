package com.lyria.reader.ui.reader

import coil.size.Dimension
import coil.size.Size
import androidx.compose.runtime.withFrameNanos
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.lyria.reader.R
import com.lyria.reader.domain.Chapter
import com.lyria.reader.domain.Neighbors
import com.lyria.reader.domain.ReadingProgress
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Una página. Mientras carga reserva altura (evita componer cientos de imágenes a la vez); si falla, permite reintentar. */
@Composable
private fun PageImage(url: String, pageNumber: Int, contentScale: ContentScale, lowRes: Boolean, modifier: Modifier = Modifier) {
    var attempt by remember(url) { mutableIntStateOf(0) }
    val request = ImageRequest.Builder(LocalContext.current)
        .data(url)
        .setParameter("retry", attempt) // cambiar el parámetro fuerza una solicitud nueva
        .setParameter("lowRes", lowRes)
        .apply { if (lowRes) size(Size(Dimension(720), Dimension.Undefined)) }
        .build()
    SubcomposeAsyncImage(
        model = request,
        contentDescription = stringResource(R.string.reader_page_n, pageNumber),
        contentScale = contentScale,
        modifier = modifier,
        loading = {
            Box(Modifier.fillMaxWidth().height(360.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        },
        error = {
            Column(
                Modifier.fillMaxWidth().height(220.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.reader_image_error, pageNumber), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                OutlinedButton(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
            }
        },
    )
}

@Composable
fun ChapterEndNav(neighbors: Neighbors, onOpen: (Chapter) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        neighbors.next?.let { n ->
            Button(onClick = { onOpen(n) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reader_next_chapter, n.number))
            }
        } ?: Text(stringResource(R.string.reader_last_chapter), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        neighbors.previous?.let { p ->
            OutlinedButton(onClick = { onOpen(p) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reader_prev_chapter, p.number))
            }
        }
    }
}

/** Modo vertical continuo. Recuerda índice y desplazamiento de la primera imagen visible. */
@Composable
fun VerticalImages(
    urls: List<String>,
    startIndex: Int,
    startOffsetPx: Int,
    neighbors: Neighbors,
    onPosition: (index: Int, offsetPx: Int, percent: Int) -> Unit,
    onOpenChapter: (Chapter) -> Unit,
    onTap: () -> Unit,
    contentScale: ContentScale = ContentScale.FillWidth,
    zoom: Float = 1f,
    autoScroll: Boolean = false,
    scrollSpeed: Int = 30,
    lowRes: Boolean = false,
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = startIndex.coerceIn(0, urls.size),
        initialFirstVisibleItemScrollOffset = startOffsetPx.coerceAtLeast(0),
    )
    LaunchedEffect(listState, urls.size) {
        snapshotFlow {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            val atEnd = !listState.canScrollForward
            Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, if (atEnd) -1 else (first?.size ?: 0))
        }.collect { (i, o, size) ->
            val percent = if (size == -1) 100 else ReadingProgress.vertical(i, o, size, urls.size)
            onPosition(i.coerceAtMost(urls.lastIndex.coerceAtLeast(0)), o, percent)
        }
    }
    val density = LocalDensity.current.density
    LaunchedEffect(autoScroll, scrollSpeed, urls.size, density) {
        if (!autoScroll || urls.isEmpty()) return@LaunchedEffect
        // Curva cuadrática: 1 = 15 dp/s, 100 = 2015 dp/s.
        val pxPerSec = (15f + scrollSpeed * scrollSpeed * 0.2f) * density
        var last = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val delta = pxPerSec * ((now - last) / 1e9f).coerceAtMost(0.1f)
            last = now
            try {
                listState.scrollBy(delta)
            } catch (e: CancellationException) {
                // El dedo tiene prioridad sobre el auto-scroll; se reanuda al soltar.
                if (!isActive) throw e
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) },
    ) {
        itemsIndexed(urls, key = { i, u -> "$i|$u" }) { i, url ->
            PageImage(url, i + 1, contentScale, lowRes, Modifier.fillMaxWidth().graphicsLayer { scaleX = zoom; scaleY = zoom; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) })
        }
        item(key = "end") { ChapterEndNav(neighbors, onOpenChapter) }
    }
}

/** Modo página a página con zonas táctiles: bordes pasan página, centro muestra/oculta controles. */
@Composable
fun PagedImages(
    urls: List<String>,
    startIndex: Int,
    rtl: Boolean,
    neighbors: Neighbors,
    onPosition: (index: Int, offsetPx: Int, percent: Int) -> Unit,
    onOpenChapter: (Chapter) -> Unit,
    onTap: () -> Unit,
    contentScale: ContentScale = ContentScale.Fit,
    zoom: Float = 1f,
    lowRes: Boolean = false,
) {
    // Una página extra al final con la navegación entre capítulos.
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, urls.size)) { urls.size + 1 }
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState, urls.size) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            val shown = page.coerceAtMost(urls.lastIndex.coerceAtLeast(0))
            val percent = if (page >= urls.size) 100 else ReadingProgress.paged(page, urls.size)
            onPosition(shown, 0, percent)
        }
    }

    fun go(delta: Int) {
        val target = (pagerState.currentPage + delta).coerceIn(0, urls.size)
        scope.launch { pagerState.animateScrollToPage(target) }
    }

    Box(
        Modifier.fillMaxSize().pointerInput(rtl) {
            detectTapGestures { offset ->
                val third = size.width / 3f
                when {
                    offset.x < third -> go(if (rtl) +1 else -1)
                    offset.x > 2 * third -> go(if (rtl) -1 else +1)
                    else -> onTap()
                }
            }
        },
    ) {
        HorizontalPager(state = pagerState, reverseLayout = rtl, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
            if (page < urls.size) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    PageImage(urls[page], page + 1, contentScale, lowRes, Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom })
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ChapterEndNav(neighbors, onOpenChapter) }
            }
        }
    }
}
