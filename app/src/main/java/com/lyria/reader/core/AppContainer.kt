package com.lyria.reader.core

import android.content.Context
import com.lyria.reader.core.database.LyriaDatabase
import com.lyria.reader.core.datastore.SettingsStore
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.core.network.NetworkFactory
import com.lyria.reader.core.security.SessionStore
import com.lyria.reader.data.AuthRepository
import com.lyria.reader.data.CatalogRepository
import com.lyria.reader.data.ChapterRepository
import com.lyria.reader.data.HistoryRepository
import com.lyria.reader.data.ProgressRepository
import com.lyria.reader.data.ProfileRepository
import com.lyria.reader.data.LibraryRepository
import com.lyria.reader.ui.intro.IntroSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Inyección manual de dependencias (sin Hilt; se reevaluará si el grafo crece). Vive lo que vive el proceso. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionStore: SessionStore by lazy { SessionStore(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val database: LyriaDatabase by lazy { LyriaDatabase.build(appContext) }
    val api: LyriaApi by lazy { NetworkFactory.createApi(sessionStore) }

    val catalogRepository: CatalogRepository by lazy { CatalogRepository(api) }
    val authRepository: AuthRepository by lazy { AuthRepository(api, sessionStore) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(api, authRepository, appScope) }

    val chapterRepository: ChapterRepository by lazy { ChapterRepository(api) }
    val progressRepository: ProgressRepository by lazy { ProgressRepository(api, authRepository) }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(database.readingHistoryDao()) }
    val profileRepository: ProfileRepository by lazy { ProfileRepository(api, authRepository) }

    /** Se crea al iniciar el proceso: la imagen elegida es fija durante toda la sesión. */
    val introSession: IntroSession = IntroSession(appContext, settingsStore, appScope)

    private val _introDismissed = MutableStateFlow(false)
    /** En memoria: vuelve a false en cada nueva sesión (proceso), de modo que la intro sale en cada inicio. */
    val introDismissed: StateFlow<Boolean> = _introDismissed
    fun dismissIntro() { _introDismissed.value = true }
}
