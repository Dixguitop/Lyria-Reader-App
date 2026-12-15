package com.lyria.reader.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Solo endpoints verificados y necesarios en Fase 1. El catálogo y el resto se añaden en Fase 3. */
interface LyriaApi {
    @GET("app/version") suspend fun appVersion(): AppVersionDto
    @POST("auth/solicitar-codigo") suspend fun requestCode(@Body body: RequestCodeBody): RequestCodeResponse
    @POST("auth/verificar-codigo") suspend fun verifyCode(@Body body: VerifyCodeBody): VerifyCodeResponse
    @GET("auth/me") suspend fun me(): MeResponse

    /** Sin paginación en el servidor: `limit` máx. 200, sin offset. Géneros: ver LYRIA_API_INTEGRATION (filtro roto en servidor). */
    @GET("manhwa") suspend fun catalog(
        @Query("title") title: String? = null,
        @Query("origin") origin: String? = null,
        @Query("status") status: String? = null,
        @Query("demographic") demographic: String? = null,
        @Query("sort") sort: String? = null,
        @Query("limit") limit: Int? = null,
    ): CatalogResponse

    @GET("manhwa/{id}") suspend fun work(@Path("id") id: String): MangaDto

    @GET("listas/biblioteca") suspend fun library(): Map<String, List<LibraryItemDto>>
    @POST("listas/estado") suspend fun setListStatus(@Body body: ListStatusBody)
    @POST("listas/favorito") suspend fun setFavorite(@Body body: FavoriteBody): FavoriteResponse

    @GET("manhwa/{id}/chapter/{chapter}")
    suspend fun chapterPages(@Path("id") id: String, @Path("chapter") chapter: String): ChapterPagesDto

    /** Marca un capítulo como leído (requiere sesión). La respuesta no se usa. */
    @POST("progreso") suspend fun markRead(@Body body: ProgressBody)

    /** Ids de capítulos leídos de una obra (requiere sesión). */
    @GET("progreso/{mangaId}") suspend fun readChapters(@Path("mangaId") mangaId: String): List<String>

    /** Marca o desmarca varios capítulos de una obra (requiere sesión). */
    @POST("progreso/lote") suspend fun markReadBatch(@Body body: ProgressBatchBody): ProgressBatchResponse

    /** Actualiza username, bio, avatar (data URL) o activeTitle. */
    @PATCH("auth/profile") suspend fun updateProfile(@Body body: UpdateProfileBody): ProfileUpdateResponse

    /** Estadísticas, logros, títulos y actividad del perfil. */
    @GET("perfil/resumen") suspend fun profileResumen(
        @Query("tz") tz: Int? = null,
        @Query("dias") dias: Int? = null,
    ): ProfileResumenDto

    /** Desbloquea logros/títulos cumplidos y suma XP de recompensa. */
    @POST("perfil/sincronizar") suspend fun profileSync(
        @Query("tz") tz: Int? = null,
        @Query("dias") dias: Int? = null,
    ): ProfileSyncResponse

    /** Reporte de problema (no exige sesión; si hay token el servidor añade el correo). 5 envíos / 10 min por IP. */
    @POST("feedback/report") suspend fun sendReport(@Body body: ReportBody): FeedbackResponse

    /** Sugerencia con título, descripción y cómo ayudaría. */
    @POST("feedback/suggestion") suspend fun sendSuggestion(@Body body: SuggestionBody): FeedbackResponse
}
