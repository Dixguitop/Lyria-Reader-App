package com.lyria.reader.domain

/** Lógica pura del lector (sin Android) para poder probarla. */
object ReadingProgress {
    /** Mismo umbral que la web (useReaderProgress.js). */
    const val READ_THRESHOLD = 95

    fun vertical(firstIndex: Int, firstOffsetPx: Int, firstItemSizePx: Int, total: Int): Int {
        if (total <= 0) return 0
        val fraction = if (firstItemSizePx > 0) (firstOffsetPx.toFloat() / firstItemSizePx).coerceIn(0f, 1f) else 0f
        return (((firstIndex + fraction) / total) * 100).toInt().coerceIn(0, 100)
    }

    fun paged(page: Int, total: Int): Int =
        if (total <= 0) 0 else (((page + 1) * 100) / total).coerceIn(0, 100)
}

data class Neighbors(val previous: Chapter?, val next: Chapter?)

object ChapterNavigation {
    /**
     * [displayList] = capítulos en orden de pantalla (mayor número primero, ver ChapterOrdering.forDisplay).
     * "Siguiente" es el de número mayor; "anterior", el de número menor.
     */
    fun neighbors(displayList: List<Chapter>, currentId: String): Neighbors {
        val i = displayList.indexOfFirst { it.id == currentId }
        if (i < 0) return Neighbors(null, null)
        return Neighbors(previous = displayList.getOrNull(i + 1), next = displayList.getOrNull(i - 1))
    }
}

sealed interface ChapterContent {
    data class Images(val full: List<String>, val saver: List<String>) : ChapterContent {
        fun urls(useSaver: Boolean): List<String> = if (useSaver && saver.isNotEmpty()) saver else full
    }
    data class Novel(val paragraphs: List<String>) : ChapterContent
}
