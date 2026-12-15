package com.lyria.reader.ai

import com.lyria.reader.data.AuthRepository
import com.lyria.reader.data.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Mensaje guardado en una conversación (GET /ai/conversations/:id). */
data class AiStoredMessage(val id: String, val role: String, val text: String, val cards: List<AiCard>)

/** Resultado de comprobar/cambiar de proveedor (preflight del servidor). */
data class AiPreflight(val ok: Boolean, val message: String?, val warnings: List<String>, val lost: List<String>, val whoPays: String?, val needsKey: Boolean)

class AiRepository(
    private val client: AiClient,
    private val auth: AuthRepository,
    scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<AiState?>(null)
    /** Estado del asistente del usuario (ajustes, proveedor, capacidades efectivas). null = sin sesión o sin cargar. */
    val state: StateFlow<AiState?> = _state.asStateFlow()

    init {
        scope.launch {
            auth.state.map { (it as? SessionState.LoggedIn)?.user?.id }.distinctUntilChanged().collect { id ->
                if (id == null) _state.value = null else refresh()
            }
        }
    }

    private suspend fun <T> guard(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: AiException) {
        if (e.status == 401) auth.onSessionExpired()
        Result.failure(e)
    }

    suspend fun refresh(): Result<AiState> = guard {
        val st = client.decode(client.ok("GET", "/state"), AiState.serializer())
        _state.value = st
        st
    }

    /** `patch` sigue el formato de PUT /ai/settings (el servidor ignora claves desconocidas). Devuelve el estado fresco. */
    suspend fun updateSettings(patch: JsonObject): Result<AiState> = guard {
        val st = client.decode(client.ok("PUT", "/settings", AiClient.obj { put("settings", patch) }), AiState.serializer())
        _state.value = st
        st
    }

    suspend fun setSwitch(key: String, value: Boolean) = updateSettings(AiClient.obj { put(key, value) })
    suspend fun setCapability(key: String, value: Boolean) = updateSettings(AiClient.obj { putJsonObject("capabilities") { put(key, value) } })
    suspend fun setCharacterSize(size: String) = updateSettings(AiClient.obj { put("characterSize", size) })
    suspend fun setThinking(level: String) = updateSettings(AiClient.obj { put("thinking", level) })
    suspend fun setConfirmAll(value: Boolean) = updateSettings(AiClient.obj { putJsonObject("permissions") { put("confirmLowRisk", value) } })
    suspend fun setVoiceRate(rate: Double) = updateSettings(AiClient.obj { putJsonObject("voice") { put("rate", rate) } })
    suspend fun acceptImageNotice() = updateSettings(AiClient.obj { putJsonObject("privacy") { put("imageNoticeAccepted", true) } })

    // ── Claves y proveedor ──
    suspend fun validateKey(provider: String, key: String): Result<Unit> = guard { client.ok("POST", "/keys/validate", AiClient.obj { put("provider", provider); put("apiKey", key) }); Unit }
    suspend fun saveKey(provider: String, key: String): Result<Unit> = guard {
        client.ok("PUT", "/keys/$provider", AiClient.obj { put("apiKey", key) }); refresh(); Unit
    }
    suspend fun deleteKey(provider: String): Result<Unit> = guard { client.ok("DELETE", "/keys/$provider"); refresh(); Unit }
    suspend fun setKeyMode(provider: String, mode: String): Result<Unit> = guard { client.ok("PUT", "/keys/$provider/mode", AiClient.obj { put("mode", mode) }); refresh(); Unit }

    suspend fun models(provider: String): Result<List<AiModelOption>> = guard {
        val arr = client.ok("GET", "/provider/models?provider=$provider")["models"]?.jsonArray ?: JsonArray(emptyList())
        client.decode(arr, ListSerializer(AiModelOption.serializer()))
    }

    private fun preflightOf(o: JsonObject?): AiPreflight {
        fun strs(k: String) = o?.get(k)?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
        return AiPreflight(
            ok = o?.get("ok")?.jsonPrimitive?.booleanOrNull == true,
            message = o?.get("problem")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull,
            warnings = strs("warnings"),
            lost = o?.get("lost")?.jsonArray?.mapNotNull { it.jsonObject["label"]?.jsonPrimitive?.contentOrNull }.orEmpty(),
            whoPays = o?.get("whoPays")?.jsonPrimitive?.contentOrNull,
            needsKey = o?.get("needsKey")?.jsonPrimitive?.booleanOrNull == true,
        )
    }

    /** "Probar conexión": comprueba clave y modelo del proveedor SIN cambiar nada. */
    suspend fun preflight(provider: String, model: String?): Result<AiPreflight> = guard {
        preflightOf(client.ok("POST", "/provider/preflight", AiClient.obj { put("provider", provider); put("model", AiClient.str(model)) }))
    }

    /** Cambia de proveedor/modelo tras validarlo. Si falla, el proveedor anterior se conserva. */
    suspend fun switchProvider(provider: String, model: String?): Result<AiPreflight> = guard {
        val r = client.call("POST", "/provider/switch", AiClient.obj { put("provider", provider); put("model", AiClient.str(model)); put("confirm", true) })
        if (r.status == 401) throw client.errorOf(r)
        if (r.status == 200) { refresh(); AiPreflight(true, null, emptyList(), emptyList(), null, false) }
        else if (r.status == 409) preflightOf(r.body?.get("preflight")?.jsonObject)
        else throw client.errorOf(r)
    }

    // ── Conversaciones ──
    suspend fun conversations(): Result<List<AiConversationSummary>> = guard {
        client.decode(client.ok("GET", "/conversations")["conversations"] ?: JsonArray(emptyList()), ListSerializer(AiConversationSummary.serializer()))
    }

    suspend fun conversation(id: String): Result<List<AiStoredMessage>> = guard {
        val arr = client.ok("GET", "/conversations/$id")["messages"]?.jsonArray ?: JsonArray(emptyList())
        arr.map { m ->
            val o = m.jsonObject
            AiStoredMessage(
                id = o["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                role = o["role"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                text = o["text"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                cards = o["cards"]?.let { c -> runCatching { client.decode(c, ListSerializer(AiCard.serializer())) }.getOrNull() }.orEmpty(),
            )
        }
    }

    suspend fun renameConversation(id: String, title: String): Result<Unit> = guard { client.ok("PATCH", "/conversations/$id", AiClient.obj { put("title", title) }); Unit }
    suspend fun deleteConversation(id: String): Result<Unit> = guard { client.ok("DELETE", "/conversations/$id"); Unit }
    suspend fun deleteAllConversations(): Result<Unit> = guard { client.ok("DELETE", "/conversations"); Unit }

    // ── Historial de acciones, memoria y familiaridad ──
    suspend fun actions(): Result<List<AiActionLog>> = guard {
        client.decode(client.ok("GET", "/actions")["actions"] ?: JsonArray(emptyList()), ListSerializer(AiActionLog.serializer()))
    }
    suspend fun clearActions(): Result<Unit> = guard { client.ok("DELETE", "/actions"); Unit }
    suspend fun clearMemory(): Result<Unit> = guard { client.ok("DELETE", "/memory"); Unit }
    suspend fun resetFamiliarity(): Result<Unit> = guard { client.ok("POST", "/familiarity/reset"); refresh(); Unit }

    /** Registra el resultado de una confirmación (types permitidos por el servidor: confirmation_result, navigation, work_opened, chapter_opened). */
    suspend fun logAction(type: String, description: String, status: String = "ok") {
        guard { client.ok("POST", "/actions", AiClient.obj { put("type", type); put("description", description); put("status", status) }) }
    }

    // ── Chat ──
    fun chat(
        text: String, conversationId: String?, images: List<AiImage>, page: String?, retry: Boolean, thinking: String? = null,
    ): Flow<AiEvent> = client.chat(AiClient.obj {
        put("text", text)
        if (conversationId != null) put("conversationId", conversationId)
        if (retry) put("retry", true)
        if (thinking != null) put("thinking", thinking)
        if (images.isNotEmpty()) put("images", AiClient.images(images))
        if (page != null) putJsonObject("clientContext") { put("page", page) }
    })
}
