package com.lyria.reader.domain

import com.lyria.reader.core.network.AssetUrls

data class Chapter(
    val id: String,
    /** Número tal como lo da el servidor ("12", "12.5"). */
    val number: String,
    val title: String,
    val lang: String,
    val group: String,
    val publishAt: String?,
)

data class Work(
    val id: String,
    val slug: String?,
    val title: String,
    val synopsis: String,
    /** ongoing | completed | hiatus | cancelled */
    val status: String,
    val author: String,
    val artist: String,
    val coverRaw: String?,
    val tags: List<String>,
    val origin: String?,
    val year: Int?,
    val demographic: String?,
    val lastChapter: String?,
    val chapters: List<Chapter>,
    /** Portada guardada en la carpeta de descargas (content://…). Solo existe en obras reconstruidas sin conexión. */
    val localCover: String? = null,
    /** true = ficha reconstruida desde las descargas (sin conexión), con solo los capítulos descargados. */
    val offline: Boolean = false,
) {
    val cover: String? get() = localCover ?: AssetUrls.resolve(coverRaw)
}

data class LibraryItem(val id: String, val title: String, val coverRaw: String?) {
    val cover: String? get() = AssetUrls.resolve(coverRaw)
}
