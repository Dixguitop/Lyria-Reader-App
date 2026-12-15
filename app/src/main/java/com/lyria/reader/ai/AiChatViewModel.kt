package com.lyria.reader.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.core.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

enum class MsgStatus { Streaming, Done, Error, Cancelled }

data class ConfirmItem(val key: String, val action: AiAction, val status: String = "pending") // pending|done|rejected|failed

data class UiMsg(
    val key: String,
    val role: String,            // user | assistant
    val text: String = "",
    val cards: List<AiCard> = emptyList(),
    val confirms: List<ConfirmItem> = emptyList(),
    val tools: List<String> = emptyList(),
    val notice: String? = null,
    val status: MsgStatus = MsgStatus.Done,
    val error: String? = null,
    val retryable: Boolean = false,
    val images: Int = 0,
)

class AiChatViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.aiRepository
    val state = repo.state

    private val _messages = MutableStateFlow<List<UiMsg>>(emptyList())
    val messages: StateFlow<List<UiMsg>> = _messages.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _attachments = MutableStateFlow<List<AiImage>>(emptyList())
    val attachments: StateFlow<List<AiImage>> = _attachments.asStateFlow()
    private val _conversations = MutableStateFlow<List<AiConversationSummary>?>(null)
    val conversations: StateFlow<List<AiConversationSummary>?> = _conversations.asStateFlow()
    /** Segundos que lleva trabajando la respuesta actual (0 si está libre). */
    private val _elapsed = MutableStateFlow(0)
    val elapsed: StateFlow<Int> = _elapsed.asStateFlow()
    private var tickJob: Job? = null
    private fun startTicker() { tickJob?.cancel(); _elapsed.value = 0; tickJob = viewModelScope.launch { while (true) { kotlinx.coroutines.delay(1000); _elapsed.value += 1 } } }
    private fun stopTicker() { tickJob?.cancel(); _elapsed.value = 0 }
    fun setThinking(level: String) { viewModelScope.launch { repo.setThinking(level).onFailure { _toast.tryEmit(it.message ?: "No se pudo cambiar el nivel.") } } }
    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toast: SharedFlow<String> = _toast.asSharedFlow()
    private val _spoken = MutableSharedFlow<String>(extraBufferCapacity = 2)
    /** Texto final de cada respuesta, para leerlo en voz alta si "Respuestas habladas" está activa. */
    val spoken: SharedFlow<String> = _spoken.asSharedFlow()

    /** Estado visual de Lyria (ilustración). Idle por defecto; thinking/working mientras trabaja; flashes breves del servidor. */
    private val _mood = MutableStateFlow(LyriaMood.Idle)
    val mood: StateFlow<LyriaMood> = _mood.asStateFlow()
    private var moodJob: Job? = null
    private fun flash(m: LyriaMood, ms: Long = 2600) {
        moodJob?.cancel()
        _mood.value = m
        moodJob = viewModelScope.launch { kotlinx.coroutines.delay(ms); if (!_busy.value) _mood.value = LyriaMood.Idle }
    }

    /** Aviso a pantalla completa (worried por errores graves) si el usuario tiene activadas las notificaciones visuales. */
    data class Special(val mood: LyriaMood, val message: String, val retry: Boolean)
    private val _special = MutableStateFlow<Special?>(null)
    val special: StateFlow<Special?> = _special.asStateFlow()
    fun dismissSpecial() { _special.value = null }

    var executor: AiActionExecutor? = null
    var currentPage: String? = null
    private var conversationId: String? = null
    private var job: Job? = null
    private var counter = 0
    private var last: Pair<String, List<AiImage>>? = null
    private fun key() = "m${System.nanoTime()}_${counter++}"

    init { viewModelScope.launch { repo.refresh() } }

    private fun patch(k: String, f: (UiMsg) -> UiMsg) = _messages.update { l -> l.map { if (it.key == k) f(it) else it } }

    fun send(text: String, retry: Boolean = false) {
        val t = text.trim()
        if (_busy.value || (t.isEmpty() && _attachments.value.isEmpty())) return
        val imgs = if (retry) last?.second.orEmpty() else _attachments.value
        val msg = if (retry) last?.first.orEmpty() else t
        last = msg to imgs
        _attachments.value = emptyList()
        val ak = key()
        _messages.update { l ->
            (if (retry) l.dropLastWhile { it.role == "assistant" } else l + UiMsg(key(), "user", msg, images = imgs.size)) +
                UiMsg(ak, "assistant", status = MsgStatus.Streaming)
        }
        _busy.value = true
        startTicker()
        moodJob?.cancel(); _mood.value = LyriaMood.Thinking
        job = viewModelScope.launch {
            var got = StringBuilder()
            try {
                repo.chat(msg, conversationId, imgs, currentPage, retry, state.value?.settings?.thinking).collect { ev ->
                    when (ev) {
                        is AiEvent.Meta -> conversationId = ev.conversationId
                        is AiEvent.Visual -> when (ev.state.lowercase()) {
                            "working" -> _mood.value = LyriaMood.Working
                            "thinking" -> _mood.value = LyriaMood.Thinking
                            else -> LyriaMood.from(ev.state)?.takeIf { !it.special }?.let { flash(it) }
                        }
                        is AiEvent.Delta -> {
                            if (got.isEmpty() && _mood.value == LyriaMood.Thinking) _mood.value = LyriaMood.Idle
                            got.append(ev.text); patch(ak) { it.copy(text = it.text + ev.text) }
                        }
                        is AiEvent.Tool -> {
                            _mood.value = if (ev.status == "running") LyriaMood.Working else LyriaMood.Thinking
                            if (ev.status != "running" && !ev.summary.isNullOrBlank()) patch(ak) { it.copy(tools = it.tools + ev.summary) }
                        }
                        is AiEvent.Cards -> patch(ak) { m -> m.copy(cards = (m.cards + ev.items).distinctBy { it.id }) }
                        is AiEvent.UiAction -> {
                            if (ev.action.requiresConfirmation) patch(ak) { it.copy(confirms = it.confirms + ConfirmItem(key(), ev.action)) }
                            else {
                                executor?.run(ev.action)?.let { err -> patch(ak) { it.copy(notice = err) } }
                            }
                        }
                        is AiEvent.Done -> patch(ak) { it.copy(status = MsgStatus.Done) }
                        is AiEvent.Failure -> {
                            patch(ak) { it.copy(status = MsgStatus.Error, error = ev.message, retryable = ev.retryable) }
                            val grave = ev.code in setOf("network", "auth", "model_unavailable", "no_key")
                            if (grave && state.value?.settings?.visualNotifications != false) _special.value = Special(LyriaMood.Worried, ev.message, ev.retryable)
                            else flash(LyriaMood.Apologizing, 4000)
                        }
                    }
                }
                _messages.value.firstOrNull { it.key == ak }?.let { m ->
                    if (m.status == MsgStatus.Streaming) patch(ak) { it.copy(status = MsgStatus.Done) }
                    if (m.status != MsgStatus.Error && got.isNotEmpty()) _spoken.tryEmit(got.toString())
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                patch(ak) { it.copy(status = MsgStatus.Cancelled) }
                throw e
            } finally {
                _busy.value = false
                stopTicker()
                if (_mood.value == LyriaMood.Thinking || _mood.value == LyriaMood.Working) _mood.value = LyriaMood.Idle
                withContext(kotlinx.coroutines.NonCancellable) { repo.refresh() }
            }
        }
    }

    fun cancel() { job?.cancel() }
    fun retry() = send("", retry = true)

    fun newChat() {
        job?.cancel(); conversationId = null; last = null
        _messages.value = emptyList(); _attachments.value = emptyList()
    }

    fun confirm(msgKey: String, itemKey: String, accept: Boolean) {
        val item = _messages.value.firstOrNull { it.key == msgKey }?.confirms?.firstOrNull { it.key == itemKey } ?: return
        if (item.status != "pending") return
        fun set(st: String) = patch(msgKey) { m -> m.copy(confirms = m.confirms.map { if (it.key == itemKey) it.copy(status = st) else it }) }
        viewModelScope.launch {
            val desc = describeAction(item.action)
            if (!accept) { set("rejected"); repo.logAction("confirmation_result", "Rechazada: $desc", "rejected"); return@launch }
            val err = executor?.run(item.action)
            if (err == null && executor != null) { set("done"); repo.logAction("confirmation_result", "Confirmada: $desc", "ok") }
            else { set("failed"); patch(msgKey) { it.copy(notice = err ?: "No se pudo completar la acción.") }; repo.logAction("confirmation_result", "Error: $desc", "error") }
        }
    }

    // ── Historial ──
    fun loadConversations() { viewModelScope.launch { _conversations.value = repo.conversations().getOrNull().orEmpty() } }
    fun openConversation(id: String) {
        job?.cancel()
        viewModelScope.launch {
            repo.conversation(id).onSuccess { list ->
                conversationId = id
                _messages.value = list.filter { it.role == "user" || it.role == "assistant" }.map { UiMsg(key(), it.role, it.text, cards = it.cards) }
            }.onFailure { _toast.tryEmit(it.message ?: "No se pudo abrir la conversación.") }
        }
    }
    fun deleteConversation(id: String) {
        viewModelScope.launch {
            repo.deleteConversation(id).onSuccess { if (conversationId == id) newChat(); loadConversations() }
                .onFailure { _toast.tryEmit(it.message ?: "No se pudo eliminar.") }
        }
    }
    fun renameConversation(id: String, title: String) {
        viewModelScope.launch { repo.renameConversation(id, title.trim()).onSuccess { loadConversations() }.onFailure { _toast.tryEmit(it.message ?: "No se pudo renombrar.") } }
    }

    // ── Imágenes ──
    fun removeAttachment(i: Int) = _attachments.update { l -> l.filterIndexed { idx, _ -> idx != i } }

    fun attach(context: Context, uri: Uri) {
        val st = state.value ?: return
        if (_attachments.value.size >= st.limits.imagesPerMessage) { _toast.tryEmit("Máximo ${st.limits.imagesPerMessage} imágenes por mensaje."); return }
        viewModelScope.launch {
            val img = withContext(Dispatchers.IO) { prepare(context, uri, st.limits.imageBytes) }
            if (img == null) _toast.tryEmit("No se pudo leer la imagen o es demasiado grande.") else _attachments.update { it + img }
        }
    }

    private fun prepare(context: Context, uri: Uri, maxBytes: Long): AiImage? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        var q = 85
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, q, out); bytes = out.toByteArray(); q -= 15
        } while (bytes.size > maxBytes * 3 / 4 && q > 20)
        if (bytes.size > maxBytes * 3 / 4) return null
        AiImage("image/jpeg", Base64.encodeToString(bytes, Base64.NO_WRAP), Bitmap.createScaledBitmap(bmp, 96, (96f * bmp.height / bmp.width).toInt().coerceAtLeast(1), true))
    }.getOrNull()

    fun acceptImageNotice() { viewModelScope.launch { repo.acceptImageNotice() } }
}
