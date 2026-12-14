package com.lyria.reader.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.failureOrNull
import com.lyria.reader.core.database.ReadingHistoryEntity
import com.lyria.reader.core.datastore.ReaderPrefs
import com.lyria.reader.core.datastore.SettingsStore
import com.lyria.reader.core.download.DownloadRepository
import com.lyria.reader.core.download.LocalContent
import com.lyria.reader.data.CatalogRepository
import com.lyria.reader.data.ChapterRepository
import com.lyria.reader.data.HistoryRepository
import com.lyria.reader.data.ProgressRepository
import com.lyria.reader.domain.Chapter
import com.lyria.reader.domain.ChapterContent
import com.lyria.reader.domain.ChapterNavigation
import com.lyria.reader.domain.ChapterOrdering
import com.lyria.reader.domain.Neighbors
import com.lyria.reader.domain.ReadingProgress
import com.lyria.reader.domain.Work
import com.lyria.reader.ui.common.UiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class StartPosition(val index: Int = 0, val offsetPx: Int = 0, val percent: Int = 0)

data class ReaderData(
    val work: Work,
    val chapter: Chapter,
    val neighbors: Neighbors,
    val content: ChapterContent,
    val start: StartPosition,
)

class ReaderViewModel(
    private val mangaId: String,
    private val chapterId: String,
    private val catalog: CatalogRepository,
    private val chapters: ChapterRepository,
    private val progress: ProgressRepository,
    private val history: HistoryRepository,
    private val settings: SettingsStore,
    /** Vive más que el ViewModel: permite guardar la posición al salir del lector. */
    private val appScope: CoroutineScope,
    /** Descargas: si el capítulo está descargado se lee de la carpeta local, sin tocar la red. */
    private val downloads: DownloadRepository? = null,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<ReaderData>>(UiState.Loading)
    val state: StateFlow<UiState<ReaderData>> = _state.asStateFlow()

    val prefs: StateFlow<ReaderPrefs> = settings.readerPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderPrefs())

    private var pending: ReadingHistoryEntity? = null
    private var lastWriteAt = 0L
    private var markedRead = false

    init { load() }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            // 1) ¿Está descargado? Entonces las páginas salen del dispositivo y la red solo aporta la ficha (opcional).
            val local = downloads?.localContent(mangaId, chapterId)
            val localContent: ChapterContent? = when (local) {
                is LocalContent.Images -> ChapterContent.Images(full = local.pages, saver = local.pages)
                is LocalContent.Novel -> ChapterContent.Novel(local.paragraphs)
                else -> null
            }

            val work: Work?
            var failure: ApiResult<Nothing>? = null
            if (localContent != null) {
                // Sin esperar a una red lenta: 3 s para la ficha online; si no llega, la ficha sale de las descargas.
                work = withTimeoutOrNull(3_000) { (catalog.work(mangaId) as? ApiResult.Success)?.data }
                    ?: downloads?.offlineWork(mangaId)
            } else {
                val workResult = catalog.work(mangaId)
                work = (workResult as? ApiResult.Success)?.data
                if (work == null) failure = workResult.failureOrNull()
            }
            if (work == null) { _state.value = UiState.Failed(failure ?: ApiResult.HttpError(404, "Obra no encontrada")); return@launch }

            val display = ChapterOrdering.forDisplay(work.chapters)
            val chapter = display.firstOrNull { it.id == chapterId } ?: work.chapters.firstOrNull { it.id == chapterId }
            if (chapter == null) {
                _state.value = UiState.Failed(ApiResult.HttpError(404, "Capítulo no encontrado"))
                return@launch
            }

            val content: ChapterContent
            if (localContent != null) {
                content = localContent
            } else {
                val contentResult = chapters.content(mangaId, chapter.number)
                content = (contentResult as? ApiResult.Success)?.data
                    ?: run { _state.value = UiState.Failed(contentResult.failureOrNull()!!); return@launch }
            }

            val saved = history.get(mangaId, chapterId)
            // Un capítulo ya terminado se reabre desde el principio.
            val start = if (saved != null && saved.percent < ReadingProgress.READ_THRESHOLD)
                StartPosition(saved.itemIndex, saved.itemOffsetPx, saved.percent) else StartPosition()
            markedRead = saved != null && saved.percent >= ReadingProgress.READ_THRESHOLD

            _state.value = UiState.Content(
                ReaderData(work, chapter, ChapterNavigation.neighbors(display, chapterId), content, start),
            )
        }
    }

    /** Llamado en cada cambio de posición. Escribe como máximo una vez cada 1,2 s (igual que la web). */
    fun onPosition(index: Int, offsetPx: Int, percent: Int) {
        val data = (_state.value as? UiState.Content)?.data ?: return
        val entry = ReadingHistoryEntity(
            mangaId = mangaId, chapterId = chapterId, mangaTitle = data.work.title, coverRaw = data.work.coverRaw,
            chapterNumber = data.chapter.number, percent = percent, itemIndex = index, itemOffsetPx = offsetPx, updatedAt = now(),
        )
        pending = entry
        if (percent >= ReadingProgress.READ_THRESHOLD && !markedRead) {
            markedRead = true
            viewModelScope.launch { progress.markRead(mangaId, chapterId) }
        }
        if (now() - lastWriteAt >= WRITE_INTERVAL_MS) flushPending(appScope)
    }

    /** Guarda lo pendiente ya mismo (al salir del lector o cambiar de capítulo). */
    fun saveNow() = flushPending(appScope)

    private fun flushPending(scope: CoroutineScope) {
        val entry = pending ?: return
        pending = null
        lastWriteAt = now()
        scope.launch { history.record(entry) }
    }

    fun updatePrefs(transform: (ReaderPrefs) -> ReaderPrefs) {
        viewModelScope.launch { settings.updateReaderPrefs(transform) }
    }

    override fun onCleared() {
        saveNow()
        super.onCleared()
    }

    private companion object { const val WRITE_INTERVAL_MS = 1_200L }
}
