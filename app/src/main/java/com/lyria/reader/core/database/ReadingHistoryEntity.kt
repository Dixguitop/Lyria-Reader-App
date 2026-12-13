package com.lyria.reader.core.database

import androidx.room.Entity

/**
 * Historial y posición de lectura LOCALES, una fila por capítulo. El servidor solo guarda "capítulo leído" (ids).
 * [itemIndex]/[itemOffsetPx] = primer elemento visible (imagen/párrafo/página) y su desplazamiento.
 */
@Entity(tableName = "reading_history", primaryKeys = ["mangaId", "chapterId"])
data class ReadingHistoryEntity(
    val mangaId: String,
    val chapterId: String,
    val mangaTitle: String,
    val coverRaw: String?,
    val chapterNumber: String,
    val percent: Int,
    val itemIndex: Int,
    val itemOffsetPx: Int,
    val updatedAt: Long,
)
