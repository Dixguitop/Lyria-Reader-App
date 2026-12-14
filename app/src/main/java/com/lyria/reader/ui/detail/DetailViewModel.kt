package com.lyria.reader.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.R
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.download.DownloadItem
import com.lyria.reader.core.download.DownloadRepository
import com.lyria.reader.core.download.EnqueueResult
import com.lyria.reader.domain.Chapter
import com.lyria.reader.data.AuthRepository
import com.lyria.reader.data.CatalogRepository
import com.lyria.reader.core.database.ReadingHistoryEntity
import com.lyria.reader.data.HistoryRepository
import com.lyria.reader.data.LibraryRepository
import com.lyria.reader.data.ProgressRepository
import com.lyria.reader.data.SessionState
import com.lyria.reader.domain.Work
import com.lyria.reader.ui.common.UiState
import com.lyria.reader.ui.common.toUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailViewModel(
    private val workId: String,
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val auth: AuthRepository,
    private val progress: ProgressRepository,
    private val history: HistoryRepository,
    private val downloads: DownloadRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<Work>>(UiState.Loading)
    val state: StateFlow<UiState<Work>> = _state.asStateFlow()

    val isFavorite: StateFlow<Boolean> = library.lists
        .map { lists -> lists?.get("favoritos")?.any { it.id == workId } == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Último capítulo leído de esta obra (historial local) para "Continuar". */
    val resume: StateFlow<ReadingHistoryEntity?> = history.lastFor(workId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val serverRead = MutableStateFlow<Set<String>>(emptySet())
    /** Capítulos leídos: historial local (≥95 %) más los de la cuenta, si hay sesión. */
    val readIds: StateFlow<Set<String>> = combine(history.readIds(workId), serverRead) { local, server -> local.toSet() + server }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Estado de descarga de cada capítulo de la obra (por id de capítulo). */
    val downloadStates: StateFlow<Map<String, DownloadItem>> = downloads.chapterItems(workId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _enqueued = MutableSharedFlow<EnqueueResult>(extraBufferCapacity = 1)
    val enqueued: SharedFlow<EnqueueResult> = _enqueued.asSharedFlow()

    /** La carpeta ya se comprobó en la UI (FolderGate); aun así el repositorio la valida y lo notifica si falla. */
    fun download(chapters: List<Chapter>) {
        val work = (_state.value as? UiState.Content)?.data ?: return
        if (chapters.isEmpty()) return
        viewModelScope.launch { _enqueued.emit(downloads.enqueue(work, chapters)) }
    }

    fun pauseDownload(c: String) { viewModelScope.launch { downloads.pause(workId, c) } }
    fun resumeDownload(c: String) { viewModelScope.launch { downloads.resume(workId, c) } }
    fun cancelDownload(c: String) { viewModelScope.launch { downloads.cancel(workId, c) } }
    fun deleteDownload(c: String) { viewModelScope.launch { downloads.delete(workId, c) } }

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    /** IDs de string para mostrar en el Snackbar. */
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    init {
        load()
        viewModelScope.launch { (progress.readIds(workId) as? ApiResult.Success)?.data?.let { serverRead.value = it } }
    }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch { _state.value = catalog.work(workId).toUiState() }
    }

    fun toggleFavorite() {
        val work = (_state.value as? UiState.Content)?.data ?: return
        if (auth.state.value !is SessionState.LoggedIn) {
            _messages.tryEmit(R.string.login_for_fav)
            return
        }
        viewModelScope.launch {
            val r = library.setFavorite(work, favorite = !isFavorite.value)
            if (r !is ApiResult.Success) _messages.tryEmit(R.string.fav_error)
        }
    }



    fun markBatchRead(chapterIds: Collection<String>, read: Boolean) {
        if (chapterIds.isEmpty()) return
        if (auth.state.value !is SessionState.LoggedIn) {
            _messages.tryEmit(R.string.login_for_progress)
            return
        }
        viewModelScope.launch {
            val r = progress.markBatch(workId, chapterIds, read)
            if (r is ApiResult.Success) {
                // Refrescar ids del servidor
                (progress.readIds(workId) as? ApiResult.Success)?.data?.let { serverRead.value = it }
                _messages.tryEmit(if (read) R.string.selection_marked_read else R.string.selection_marked_unread)
            } else {
                _messages.tryEmit(R.string.selection_mark_error)
            }
        }
    }
}
