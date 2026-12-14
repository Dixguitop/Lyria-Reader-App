package com.lyria.reader.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Metadatos LOCALES de una obra con descargas. Los archivos reales (portada y páginas) viven en la carpeta que eligió
 * el usuario (SAF); aquí solo se guardan referencias y datos para mostrar la biblioteca sin conexión.
 */
@Entity(tableName = "downloaded_works")
data class DownloadedWorkEntity(
    @PrimaryKey val mangaId: String,
    val title: String,
    /** Ruta tal como la devuelve el servidor (relativa). Sirve de respaldo si no hay portada local. */
    val coverRaw: String?,
    /** URI de documento (content://…) de la portada guardada en la carpeta de descargas. */
    val coverUri: String?,
    val synopsis: String,
    val status: String,
    val author: String,
    val artist: String,
    /** Etiquetas separadas por salto de línea. */
    val tags: String,
    val origin: String?,
    val year: Int?,
    val demographic: String?,
    val lastChapter: String?,
    val updatedAt: Long,
)

/**
 * Una fila por capítulo pedido. Es a la vez la "tarea" (estado, progreso) y el registro del contenido descargado
 * cuando [state] == COMPLETED. [visible] solo controla si aparece en el Centro de descargas: limpiar el historial
 * oculta las completadas pero NO borra sus archivos ni deja de mostrarlas en la biblioteca sin conexión.
 */
@Entity(
    tableName = "download_chapters",
    primaryKeys = ["mangaId", "chapterId"],
    indices = [Index("state"), Index("mangaId")],
)
data class DownloadChapterEntity(
    val mangaId: String,
    val chapterId: String,
    val chapterNumber: String,
    val chapterTitle: String,
    val lang: String,
    val groupName: String,
    val publishAt: String?,
    val workTitle: String,
    val coverRaw: String?,
    /** [com.lyria.reader.core.download.DownloadState] por nombre. */
    val state: String,
    val isNovel: Boolean,
    /** 0 mientras no se conozca (antes de pedir la lista de páginas al servidor). */
    val totalPages: Int,
    val donePages: Int,
    /** Bytes de las páginas ya completadas. */
    val bytes: Long,
    /** Carpeta raíz (árbol SAF) elegida cuando se encoló. */
    val rootUri: String,
    val workDirName: String,
    val chapterDirName: String,
    val workDirUri: String?,
    val dirUri: String?,
    val error: String?,
    val visible: Boolean,
    /** Orden de la cola (menor = antes). */
    val sortKey: Long,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Página (o texto, en novelas) ya guardada en la carpeta. [idx] empieza en 0. */
@Entity(tableName = "download_pages", primaryKeys = ["mangaId", "chapterId", "idx"])
data class DownloadPageEntity(
    val mangaId: String,
    val chapterId: String,
    val idx: Int,
    val name: String,
    val uri: String,
    val bytes: Long,
)

/** Capítulos leídos sin conexión que aún no se enviaron a la cuenta. */
@Entity(tableName = "pending_progress", primaryKeys = ["mangaId", "chapterId"])
data class PendingProgressEntity(
    val mangaId: String,
    val chapterId: String,
    val createdAt: Long,
)

/** Fila de la biblioteca sin conexión (resultado de una consulta, no una tabla). */
data class OfflineWorkRow(
    val mangaId: String,
    val title: String,
    val coverRaw: String?,
    val coverUri: String?,
    val author: String,
    val status: String,
    val chapterCount: Int,
    val totalBytes: Long,
    val readCount: Int,
    val lastReadNumber: String?,
    val lastReadPercent: Int?,
    val updatedAt: Long,
)
