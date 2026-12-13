package com.lyria.reader.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lyria_settings")

class SettingsStore(private val context: Context) {
    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[ONBOARDING_DONE] ?: false }
    /** URI persistente (SAF) de la carpeta de descargas; se usa a partir de la Fase 2/5. */
    val downloadTreeUri: Flow<String?> = context.dataStore.data.map { it[DOWNLOAD_TREE_URI] }

    /** Índice de la última imagen de intro mostrada (para no repetirla en el siguiente inicio). */
    val lastIntroIndex: Flow<Int?> = context.dataStore.data.map { it[LAST_INTRO_INDEX] }
    /** Consentimiento explícito para Lyria AI (se aplica en la Fase 6). */
    val aiConsent: Flow<Boolean> = context.dataStore.data.map { it[AI_CONSENT] ?: false }
    /** IDs de género elegidos (ver GenreCatalog). Solo locales: el servidor no tiene este dato. */
    val favoriteGenres: Flow<Set<String>> = context.dataStore.data.map { it[FAVORITE_GENRES] ?: emptySet() }

    suspend fun setLastIntroIndex(index: Int) = context.dataStore.edit { it[LAST_INTRO_INDEX] = index }
    suspend fun setAiConsent(consent: Boolean) = context.dataStore.edit { it[AI_CONSENT] = consent }
    suspend fun setFavoriteGenres(ids: Set<String>) = context.dataStore.edit { it[FAVORITE_GENRES] = ids }

    val readerPrefs: Flow<ReaderPrefs> = context.dataStore.data.map { it.toReaderPrefs() }

    /** Lee las preferencias actuales, aplica [transform] y las guarda de forma atómica. */
    suspend fun updateReaderPrefs(transform: (ReaderPrefs) -> ReaderPrefs) {
        context.dataStore.edit { p ->
            val n = transform(p.toReaderPrefs())
            p[R_MODE] = n.mode.name
            p[R_RTL] = n.rtl
            p[R_QUALITY] = n.quality.name
            p[R_THEME] = n.theme.name
            p[R_FONT] = n.novelFontSp.coerceIn(ReaderPrefs.FONT_MIN, ReaderPrefs.FONT_MAX)
            p[R_SERIF] = n.novelSerif
        }
    }

    private fun Preferences.toReaderPrefs(): ReaderPrefs {
        val d = ReaderPrefs()
        return ReaderPrefs(
            mode = enumOrNull<ReaderMode>(this[R_MODE]) ?: d.mode,
            rtl = this[R_RTL] ?: d.rtl,
            quality = enumOrNull<ImageQuality>(this[R_QUALITY]) ?: d.quality,
            theme = enumOrNull<ReaderTheme>(this[R_THEME]) ?: d.theme,
            novelFontSp = (this[R_FONT] ?: d.novelFontSp).coerceIn(ReaderPrefs.FONT_MIN, ReaderPrefs.FONT_MAX),
            novelSerif = this[R_SERIF] ?: d.novelSerif,
        )
    }

    private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } }

    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[ONBOARDING_DONE] = done }
    suspend fun setDownloadTreeUri(uri: String?) = context.dataStore.edit {
        if (uri == null) it.remove(DOWNLOAD_TREE_URI) else it[DOWNLOAD_TREE_URI] = uri
    }

    private companion object {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val DOWNLOAD_TREE_URI = stringPreferencesKey("download_tree_uri")
        val LAST_INTRO_INDEX = intPreferencesKey("last_intro_index")
        val AI_CONSENT = booleanPreferencesKey("ai_consent")
        val R_MODE = stringPreferencesKey("reader_mode")
        val R_RTL = booleanPreferencesKey("reader_rtl")
        val R_QUALITY = stringPreferencesKey("reader_quality")
        val R_THEME = stringPreferencesKey("reader_theme")
        val R_FONT = intPreferencesKey("reader_font_sp")
        val R_SERIF = booleanPreferencesKey("reader_serif")
        val FAVORITE_GENRES = stringSetPreferencesKey("favorite_genres")
    }
}
