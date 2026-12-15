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

/** estado = null quita la obra de las listas de estado (servidor: listas.js POST /estado). */
@Serializable data class ListStatusBody(val mangaId: String, val titulo: String, val cover: String?, val estado: String?)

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

@Serializable
data class UpdateProfileBody(
    val username: String? = null,
    val bio: String? = null,
    val avatar: String? = null,
    val activeTitle: String? = null,
    val prefs: JsonElement? = null,
)

@Serializable
data class ProfileUpdateResponse(val usuario: UserDto)

@Serializable
data class ProgressBatchBody(
    val mangaId: String,
    val chapterIds: List<String>,
    val leido: Boolean = true,
)

@Serializable
data class ProgressBatchResponse(val ok: Boolean = false, val count: Int = 0, val leido: Boolean = true)

@Serializable
data class ProfileStatsDto(
    val capitulos: Int = 0,
    val obras: Int = 0,
    val diasActivos: Int = 0,
    val rachaActual: Int = 0,
    val rachaMejor: Int = 0,
    val maxPorDia: Int = 0,
    val ultimos7: Int = 0,
    val ultimos30: Int = 0,
    val promedioPorDia: Double = 0.0,
    val primeraLectura: String? = null,
    val comentarios: Int = 0,
    val favoritos: Int = 0,
    val completadas: Int = 0,
    val obrasEnListas: Int = 0,
    val estadosUsados: Int = 0,
    val generos: Int = 0,
)

@Serializable
data class ProfileTitleDto(
    val id: String = "",
    val nombre: String = "",
    val categoria: String = "",
    val descripcion: String = "",
    val objetivo: Int = 0,
    val progreso: Int = 0,
    val desbloqueado: Boolean = false,
)

@Serializable
data class ProfileLogroDto(
    val id: String = "",
    val nombre: String = "",
    val categoria: String = "",
    val icono: String = "",
    val descripcion: String = "",
    val xp: Int = 0,
    val objetivo: Int = 0,
    val progreso: Int = 0,
    val desbloqueado: Boolean = false,
    val reclamado: Boolean = false,
)

@Serializable
data class ProfileActivityItemDto(
    val mangaId: String = "",
    val chapterId: String = "",
    val capitulo: Double? = null,
    val leidoEn: String? = null,
    val titulo: String = "",
    val cover: String? = null,
)

@Serializable
data class ProfileActividadDto(
    val recientes: List<ProfileActivityItemDto> = emptyList(),
)

@Serializable
data class ProfileCategoriaDto(
    val id: String = "",
    val nombre: String = "",
)

@Serializable
data class ProfileResumenDto(
    val usuario: UserDto,
    val stats: ProfileStatsDto = ProfileStatsDto(),
    val actividad: ProfileActividadDto = ProfileActividadDto(),
    val titulos: List<ProfileTitleDto> = emptyList(),
    val logros: List<ProfileLogroDto> = emptyList(),
    val categorias: List<ProfileCategoriaDto> = emptyList(),
)

@Serializable
data class ProfileSyncResponse(
    val usuario: UserDto,
    val stats: ProfileStatsDto = ProfileStatsDto(),
    val actividad: ProfileActividadDto = ProfileActividadDto(),
    val titulos: List<ProfileTitleDto> = emptyList(),
    val logros: List<ProfileLogroDto> = emptyList(),
    val categorias: List<ProfileCategoriaDto> = emptyList(),
)


/** Sin valores por defecto a propósito: el Json de la app no codifica los valores por defecto y el servidor necesita `platform`. */
@Serializable
data class ReportBody(val text: String, val platform: String, val appVersion: String, val lang: String)

@Serializable
data class SuggestionBody(
    val title: String,
    val desc: String,
    val help: String,
    val platform: String,
    val appVersion: String,
    val lang: String,
)

@Serializable data class FeedbackResponse(val ok: Boolean = false)
