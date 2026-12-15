package com.lyria.reader.core

import android.content.Context
import com.lyria.reader.core.database.LyriaDatabase
import com.lyria.reader.core.download.DocStorage
import com.lyria.reader.core.download.DownloadEngine
import com.lyria.reader.core.download.DownloadFolder
import com.lyria.reader.core.download.DownloadNotifier
import com.lyria.reader.core.download.DownloadRepository
import com.lyria.reader.core.download.DownloadScheduler
import com.lyria.reader.core.download.NetworkMonitor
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow

/** Inyección manual de dependencias (sin Hilt; se reevaluará si el grafo crece). Vive lo que vive el proceso. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionStore: SessionStore by lazy { SessionStore(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val database: LyriaDatabase by lazy { LyriaDatabase.build(appContext) }
    val api: LyriaApi by lazy { NetworkFactory.createApi(sessionStore) }

    val catalogRepository: CatalogRepository by lazy { CatalogRepository(api, offlineWork = { id -> downloadRepository.offlineWork(id) }) }
    val aiRepository: com.lyria.reader.ai.AiRepository by lazy {
        com.lyria.reader.ai.AiRepository(
            com.lyria.reader.ai.AiClient(NetworkFactory.createAiClient(sessionStore), com.lyria.reader.BuildConfig.API_BASE_URL),
            authRepository, appScope,
        )
    }
    /** Texto de búsqueda pedido por Lyria AI (navigate_to_section/search); lo consume la pantalla Explorar. */
    val pendingSearchQuery = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val authRepository: AuthRepository by lazy { AuthRepository(api, sessionStore) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(api, authRepository, appScope) }

    val chapterRepository: ChapterRepository by lazy { ChapterRepository(api) }
    val progressRepository: ProgressRepository by lazy { ProgressRepository(api, authRepository, database.pendingProgressDao()) }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(database.readingHistoryDao()) }
    val profileRepository: ProfileRepository by lazy { ProfileRepository(api, authRepository) }

    // ── Descargas y modo sin conexión ──
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(appContext) }
    val docStorage: DocStorage by lazy { DocStorage(appContext) }
    val downloadNotifier: DownloadNotifier by lazy { DownloadNotifier(appContext) }
    val downloadFolder: DownloadFolder by lazy { DownloadFolder(appContext, settingsStore) }
    val downloadScheduler: DownloadScheduler by lazy { DownloadScheduler(appContext, settingsStore) }
    val downloadEngine: DownloadEngine by lazy {
        DownloadEngine(
            appContext, database.downloadDao(), chapterRepository, NetworkFactory.createDownloadClient(),
            settingsStore, networkMonitor, docStorage, downloadNotifier,
        )
    }
    val downloadRepository: DownloadRepository by lazy {
        DownloadRepository(appContext, database.downloadDao(), downloadEngine, downloadScheduler, downloadFolder, docStorage)
    }

    /** Ruta pedida desde fuera (tocar una notificación). La UI la consume una vez. */
    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute
    fun requestRoute(route: String?) { _pendingRoute.value = route }

    /** Tareas de arranque del proceso: reanudar descargas pendientes y sincronizar lo leído sin conexión. */
    fun start() {
        appScope.launch { runCatching { downloadRepository.resumeOnLaunch() } }
        // Cada vez que se elige una carpeta (onboarding, ajustes o tras reinstalar) se recupera lo que ya contenga.
        appScope.launch {
            settingsStore.downloadTreeUri.distinctUntilChanged().collect { uri ->
                if (uri != null) runCatching { downloadRepository.recover() }
            }
        }
        appScope.launch {
            combine(networkMonitor.state, authRepository.state) { net, session -> net.online && session is com.lyria.reader.data.SessionState.LoggedIn }
                .collect { ready -> if (ready) runCatching { progressRepository.syncPending() } }
        }
    }

    /** Se crea al iniciar el proceso: la imagen elegida es fija durante toda la sesión. */
    val introSession: IntroSession = IntroSession(appContext, settingsStore, appScope)

    private val _introDismissed = MutableStateFlow(false)
    /** En memoria: vuelve a false en cada nueva sesión (proceso), de modo que la intro sale en cada inicio. */
    val introDismissed: StateFlow<Boolean> = _introDismissed
    fun dismissIntro() { _introDismissed.value = true }
}
