package com.lyria.reader.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lyria_settings")

class SettingsStore(private val context: Context) {
    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[ONBOARDING_DONE] ?: false }
    val downloadTreeUri: Flow<String?> = context.dataStore.data.map { it[DOWNLOAD_TREE_URI] }
    val lastIntroIndex: Flow<Int?> = context.dataStore.data.map { it[LAST_INTRO_INDEX] }
    val aiConsent: Flow<Boolean> = context.dataStore.data.map { it[AI_CONSENT] ?: false }
    /** Posición del botón flotante de Lyria AI como fracción (0..1) del área disponible; null = posición por defecto. */
    val aiFabX: Flow<Float?> = context.dataStore.data.map { it[AI_FAB_X] }
    val aiFabY: Flow<Float?> = context.dataStore.data.map { it[AI_FAB_Y] }
    suspend fun setAiFab(x: Float, y: Float) = context.dataStore.edit { it[AI_FAB_X] = x.coerceIn(0f, 1f); it[AI_FAB_Y] = y.coerceIn(0f, 1f) }
    suspend fun resetAiFab() = context.dataStore.edit { it.remove(AI_FAB_X); it.remove(AI_FAB_Y) }

    /** Posición del botón flotante de comunidad (corazón). */
    val socialFabX: Flow<Float?> = context.dataStore.data.map { it[SOCIAL_FAB_X] }
    val socialFabY: Flow<Float?> = context.dataStore.data.map { it[SOCIAL_FAB_Y] }
    suspend fun setSocialFab(x: Float, y: Float) = context.dataStore.edit {
        it[SOCIAL_FAB_X] = x.coerceIn(0f, 1f)
        it[SOCIAL_FAB_Y] = y.coerceIn(0f, 1f)
    }

    val favoriteGenres: Flow<Set<String>> = context.dataStore.data.map { it[FAVORITE_GENRES] ?: emptySet() }

    /** Capítulos que se descargan a la vez (1–3). */
    val downloadParallel: Flow<Int> = context.dataStore.data.map { (it[DOWNLOAD_PARALLEL] ?: 2).coerceIn(1, 3) }
    val downloadWifiOnly: Flow<Boolean> = context.dataStore.data.map { it[DOWNLOAD_WIFI_ONLY] ?: false }
    /**
     * Calidad de las páginas al descargar: 360 / 480 / 720 / 1080 / full.
     * Valores bajos reescalan y pesan menos; `full` guarda el original del servidor.
     */
    val downloadQuality: Flow<String> = context.dataStore.data.map { it[DOWNLOAD_QUALITY] ?: "720" }
    suspend fun setDownloadParallel(n: Int) = context.dataStore.edit { it[DOWNLOAD_PARALLEL] = n.coerceIn(1, 3) }
    suspend fun setDownloadWifiOnly(v: Boolean) = context.dataStore.edit { it[DOWNLOAD_WIFI_ONLY] = v }
    suspend fun setDownloadQuality(q: String) = context.dataStore.edit {
        it[DOWNLOAD_QUALITY] = when (q) {
            "360", "480", "720", "1080", "full" -> q
            else -> "720"
        }
    }

    suspend fun setLastIntroIndex(index: Int) = context.dataStore.edit { it[LAST_INTRO_INDEX] = index }
    suspend fun setAiConsent(consent: Boolean) = context.dataStore.edit { it[AI_CONSENT] = consent }
    suspend fun setFavoriteGenres(ids: Set<String>) = context.dataStore.edit { it[FAVORITE_GENRES] = ids }
    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[ONBOARDING_DONE] = done }
    suspend fun setDownloadTreeUri(uri: String?) = context.dataStore.edit {
        if (uri == null) it.remove(DOWNLOAD_TREE_URI) else it[DOWNLOAD_TREE_URI] = uri
    }

    val readerPrefs: Flow<ReaderPrefs> = context.dataStore.data.map { it.toReaderPrefs() }

    suspend fun updateReaderPrefs(transform: (ReaderPrefs) -> ReaderPrefs) {
        context.dataStore.edit { p ->
            val n = transform(p.toReaderPrefs())
            p[R_MODE] = n.mode.name
            p[R_RTL] = n.rtl
            p[R_FIT] = n.fit.name
            p[R_QUALITY] = n.quality.name
            p[R_THEME] = n.theme.name
            p[R_ZOOM] = n.zoom.coerceIn(ReaderPrefs.ZOOM_MIN, ReaderPrefs.ZOOM_MAX)
            p[R_AUTO] = n.autoScroll
            p[R_SPEED] = n.scrollSpeed.coerceIn(ReaderPrefs.SPEED_MIN, ReaderPrefs.SPEED_MAX)
            p[R_KEEP_ON] = n.keepScreenOn
            p[R_IMMERSIVE] = n.immersive
            p[R_FONT] = n.novelFontSp.coerceIn(ReaderPrefs.FONT_MIN, ReaderPrefs.FONT_MAX)
            p[R_SERIF] = n.novelSerif
        }
    }

    private fun Preferences.toReaderPrefs(): ReaderPrefs {
        val d = ReaderPrefs()
        return ReaderPrefs(
            mode = enumOrNull<ReaderMode>(this[R_MODE]) ?: d.mode,
            rtl = this[R_RTL] ?: d.rtl,
            fit = enumOrNull<ReaderFit>(this[R_FIT]) ?: d.fit,
            quality = enumOrNull<ImageQuality>(this[R_QUALITY]) ?: d.quality,
            theme = enumOrNull<ReaderTheme>(this[R_THEME]) ?: d.theme,
            zoom = (this[R_ZOOM] ?: d.zoom).coerceIn(ReaderPrefs.ZOOM_MIN, ReaderPrefs.ZOOM_MAX),
            autoScroll = this[R_AUTO] ?: d.autoScroll,
            scrollSpeed = (this[R_SPEED] ?: d.scrollSpeed).coerceIn(ReaderPrefs.SPEED_MIN, ReaderPrefs.SPEED_MAX),
            keepScreenOn = this[R_KEEP_ON] ?: d.keepScreenOn,
            immersive = this[R_IMMERSIVE] ?: d.immersive,
            novelFontSp = (this[R_FONT] ?: d.novelFontSp).coerceIn(ReaderPrefs.FONT_MIN, ReaderPrefs.FONT_MAX),
            novelSerif = this[R_SERIF] ?: d.novelSerif,
        )
    }

    val appearance: Flow<AppAppearance> = context.dataStore.data.map { it.toAppearance() }

    suspend fun updateAppearance(transform: (AppAppearance) -> AppAppearance) {
        context.dataStore.edit { p ->
            val n = transform(p.toAppearance())
            p[A_PRESET] = n.preset.id
            p[A_AMOLED] = n.amoled
            p[A_DENSITY] = n.density.name
            p[A_FONT] = n.font.name
            p[A_ACCENT] = n.accent.name
            p[A_CORNERS] = n.corners.name
        }
    }

    private fun Preferences.toAppearance(): AppAppearance {
        val d = AppAppearance()
        val preset = AppThemePreset.entries.firstOrNull { it.id == this[A_PRESET] } ?: d.preset
        return AppAppearance(
            preset = preset,
            amoled = this[A_AMOLED] ?: d.amoled,
            density = enumOrNull<AppDensity>(this[A_DENSITY]) ?: d.density,
            font = enumOrNull<AppFont>(this[A_FONT]) ?: d.font,
            accent = enumOrNull<AppAccent>(this[A_ACCENT]) ?: d.accent,
            corners = enumOrNull<AppCorners>(this[A_CORNERS]) ?: d.corners,
        )
    }

    private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } }

    private companion object {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val DOWNLOAD_TREE_URI = stringPreferencesKey("download_tree_uri")
        val LAST_INTRO_INDEX = intPreferencesKey("last_intro_index")
        val DOWNLOAD_PARALLEL = intPreferencesKey("download_parallel")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val AI_FAB_X = floatPreferencesKey("ai_fab_x")
        val AI_FAB_Y = floatPreferencesKey("ai_fab_y")
        val SOCIAL_FAB_X = floatPreferencesKey("social_fab_x")
        val SOCIAL_FAB_Y = floatPreferencesKey("social_fab_y")
        val AI_CONSENT = booleanPreferencesKey("ai_consent")
        val FAVORITE_GENRES = stringSetPreferencesKey("favorite_genres")

        val R_MODE = stringPreferencesKey("reader_mode")
        val R_RTL = booleanPreferencesKey("reader_rtl")
        val R_FIT = stringPreferencesKey("reader_fit")
        val R_QUALITY = stringPreferencesKey("reader_quality")
        val R_THEME = stringPreferencesKey("reader_theme")
        val R_ZOOM = floatPreferencesKey("reader_zoom")
        val R_AUTO = booleanPreferencesKey("reader_auto_scroll")
        val R_SPEED = intPreferencesKey("reader_scroll_speed")
        val R_KEEP_ON = booleanPreferencesKey("reader_keep_screen_on")
        val R_IMMERSIVE = booleanPreferencesKey("reader_immersive")
        val R_FONT = intPreferencesKey("reader_font_sp")
        val R_SERIF = booleanPreferencesKey("reader_serif")

        val A_PRESET = stringPreferencesKey("app_theme_preset")
        val A_AMOLED = booleanPreferencesKey("app_amoled")
        val A_ACCENT = stringPreferencesKey("app_accent")
        val A_CORNERS = stringPreferencesKey("app_corners")
        val A_FONT = stringPreferencesKey("app_font")
        val A_DENSITY = stringPreferencesKey("app_density")
    }
}
