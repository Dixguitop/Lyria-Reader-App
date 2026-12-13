package com.lyria.reader.ui.reader

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyria.reader.core.datastore.ReaderPrefs
import com.lyria.reader.domain.Chapter
import com.lyria.reader.domain.Neighbors
import com.lyria.reader.domain.ReadingProgress

@Composable
fun NovelText(
    paragraphs: List<String>,
    prefs: ReaderPrefs,
    textColor: Color,
    startIndex: Int,
    startOffsetPx: Int,
    neighbors: Neighbors,
    onPosition: (index: Int, offsetPx: Int, percent: Int) -> Unit,
    onOpenChapter: (Chapter) -> Unit,
    onTap: () -> Unit,
) {
    val listState = rememberLazyListState(startIndex.coerceIn(0, paragraphs.size), startOffsetPx.coerceAtLeast(0))
    LaunchedEffect(listState, paragraphs.size) {
        snapshotFlow {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, if (!listState.canScrollForward) -1 else (first?.size ?: 0))
        }.collect { (i, o, size) ->
            val percent = if (size == -1) 100 else ReadingProgress.vertical(i, o, size, paragraphs.size)
            onPosition(i.coerceAtMost(paragraphs.lastIndex.coerceAtLeast(0)), o, percent)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) },
    ) {
        itemsIndexed(paragraphs, key = { i, _ -> i }) { _, p ->
            Text(
                p,
                color = textColor,
                fontSize = prefs.novelFontSp.sp,
                lineHeight = (prefs.novelFontSp * 1.7f).sp,
                fontFamily = if (prefs.novelSerif) FontFamily.Serif else FontFamily.Default,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        item(key = "end") { ChapterEndNav(neighbors, onOpenChapter) }
    }
}
