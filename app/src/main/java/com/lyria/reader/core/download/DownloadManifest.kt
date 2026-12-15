package com.lyria.reader.core.download

import kotlinx.serialization.Serializable

/**
 * Archivos de metadatos que la app deja JUNTO a lo descargado (en la carpeta del usuario). Gracias a ellos, si se
 * desinstala la app o se borra su base de datos pero NO la carpeta, al elegirla de nuevo se recupera todo.
 * - <Obra>/obra.json            → datos de la obra
 * - <Obra>/<Capítulo>/capitulo.json → datos del capítulo y lista ordenada de páginas
 */
@Serializable
data class WorkManifest(
    val v: Int = 1,
    val mangaId: String,
    val title: String,
    val coverRaw: String? = null,
    val synopsis: String = "",
    val status: String = "",
    val author: String = "",
    val artist: String = "",
    val tags: List<String> = emptyList(),
    val origin: String? = null,
    val year: Int? = null,
    val demographic: String? = null,
    val lastChapter: String? = null,
)

@Serializable
data class ChapterManifest(
    val v: Int = 1,
    val mangaId: String,
    val chapterId: String,
    val number: String,
    val title: String = "",
    val lang: String = "",
    val group: String = "",
    val publishAt: String? = null,
    val isNovel: Boolean = false,
    /** Nombres de archivo en orden de lectura. */
    val pages: List<String>,
    val bytes: List<Long> = emptyList(),
)

object ManifestNames {
    const val WORK = "obra.json"
    const val CHAPTER = "capitulo.json"
}
