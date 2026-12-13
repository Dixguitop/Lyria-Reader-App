package com.lyria.reader.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// Contratos verificados leyendo el backend (ver LYRIA_API_INTEGRATION.md). No ejecutados contra el servidor real.

@Serializable
data class AppVersionDto(
    val latestVersion: String = "1.0.0",
    val minVersion: String = "1.0.0",
    val downloadUrl: String = "",
    val message: String = "",
)

@Serializable data class RequestCodeBody(val correo: String)
@Serializable data class RequestCodeResponse(val ok: Boolean = false, val mensaje: String? = null)

@Serializable data class VerifyCodeBody(val correo: String, val codigo: String)

@Serializable
data class UserDto(
    val id: String,
    val correo: String,
    val username: String? = null,
    val bio: String = "",
    val avatar: String? = null,
    val xp: Int = 0,
    val level: Int = 1,
    /** El servidor guarda JSON libre: no se asume el tipo de los elementos. */
    val titles: List<JsonElement> = emptyList(),
    val activeTitle: String? = null,
    val logros: List<JsonElement> = emptyList(),
    val prefs: JsonElement? = null,
    val creadoEn: String? = null,
)

@Serializable data class VerifyCodeResponse(val ok: Boolean = false, val token: String, val usuario: UserDto)
@Serializable data class MeResponse(val usuario: UserDto)

// ── Catálogo (verificado en manhwa.js: toManga / sanitizeChapters) ──
@Serializable
data class ChapterDto(
    val id: String? = null,
    /** Puede llegar como texto o número. */
    val chapter: JsonElement? = null,
    val title: String = "",
    val lang: String = "es",
    val pages: Double? = null,
    val publishAt: String? = null,
    val readableAt: String? = null,
    val group: String = "—",
    val link: String? = null,
)

@Serializable
data class MangaDto(
    val id: String,
    val slug: String? = null,
    val title: String = "",
    val altTitles: List<String> = emptyList(),
    val synopsis: String = "",
    val status: String = "ongoing",
    val year: Double? = null,
    val demographic: String? = null,
    val origin: String? = null,
    val tags: List<String> = emptyList(),
    val lastChapter: JsonElement? = null,
    val contentRating: String? = null,
    val author: String = "Desconocido",
    val artist: String = "Desconocido",
    /** Ruta relativa tipo "/api/manhwa/image?url=..." (hay que resolverla contra la base de la API). */
    val cover: String? = null,
    val tipo: String? = null,
    val hiatus: Boolean = false,
    val capitulos: List<ChapterDto> = emptyList(),
)

@Serializable data class CatalogResponse(val data: List<MangaDto> = emptyList(), val total: Int = 0)

// ── Biblioteca (listas.js) ──
@Serializable
data class LibraryItemDto(val id: String, val title: String = "", val cover: String? = null, val updatedAt: Long? = null)

@Serializable
data class FavoriteBody(val mangaId: String, val titulo: String, val cover: String? = null, val favorito: Boolean)

@Serializable data class FavoriteResponse(val ok: Boolean = false, val favorito: Boolean = false)

// ── Lector (manhwa.js: /:id/chapter/:chapter; progreso.js) ──
@Serializable
data class ChapterPagesDto(
    val type: String? = null,
    val full: List<String> = emptyList(),
    val saver: List<String> = emptyList(),
    val paragraphs: List<String> = emptyList(),
    val source: String? = null,
)

@Serializable data class ProgressBody(val mangaId: String, val chapterId: String)
