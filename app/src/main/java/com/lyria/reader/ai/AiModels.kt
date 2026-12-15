package com.lyria.reader.ai

import kotlinx.serialization.Serializable

/** Modelos de /api/ai/… (servidor: src/ai/routes.js, service.js, settings.js). Solo campos que el servidor realmente envía. */

@Serializable
data class AiProviderSettings(
    val active: String = "gemini",
    val models: Map<String, String> = emptyMap(),
    val keyMode: Map<String, String> = emptyMap(),
)

@Serializable
data class AiVoiceSettings(
    val geminiVoice: String = "Kore",
    val rate: Double = 1.0,
    val interruption: Boolean = true,
)

@Serializable data class AiPermissions(val confirmLowRisk: Boolean = false)
@Serializable data class AiPrivacy(val imageNoticeAccepted: Boolean = false)

@Serializable
data class AiSettings(
    val enabled: Boolean = true,
    val fabVisible: Boolean = true,
    val animations: Boolean = true,
    val visualNotifications: Boolean = true,
    /** sm | md | lg */
    val characterSize: String = "md",
    /** fast | balanced | deep: cuánto razona el modelo antes de responder (servidor: settings.js). */
    val thinking: String = "fast",
    val capabilities: Map<String, Boolean> = emptyMap(),
    val provider: AiProviderSettings = AiProviderSettings(),
    val voice: AiVoiceSettings = AiVoiceSettings(),
    val permissions: AiPermissions = AiPermissions(),
    val privacy: AiPrivacy = AiPrivacy(),
)

@Serializable
data class AiKeyInfo(
    val hasOwnKey: Boolean = false,
    val masked: String? = null,
    val defaultAvailable: Boolean = false,
)

@Serializable
data class AiProviderInfo(
    val id: String,
    val label: String,
    val privacyUrl: String? = null,
    val dataNotice: String? = null,
    val defaultModel: String? = null,
    val keys: AiKeyInfo = AiKeyInfo(),
    /** auto | default */
    val keyMode: String = "auto",
    val selectedModel: String? = null,
)

@Serializable
data class AiActive(val provider: String = "", val model: String = "", val connected: Boolean = false, val keySource: String? = null)

@Serializable
data class AiEffective(val capabilities: Map<String, Boolean> = emptyMap(), val unavailable: Map<String, String> = emptyMap())

@Serializable
data class AiLimits(
    val defaultKeyPerDay: Int = 0,
    val usedToday: Int = 0,
    val messageChars: Int = 4000,
    val imagesPerMessage: Int = 4,
    val imageBytes: Long = 4L * 1024 * 1024,
)

@Serializable data class AiFamiliarity(val stage: String = "")

@Serializable
data class AiState(
    val settings: AiSettings = AiSettings(),
    val providers: List<AiProviderInfo> = emptyList(),
    val active: AiActive = AiActive(),
    val effective: AiEffective = AiEffective(),
    val limits: AiLimits = AiLimits(),
    val familiarity: AiFamiliarity = AiFamiliarity(),
) {
    fun can(cap: String) = effective.capabilities[cap] == true
}

@Serializable
data class AiModelOption(val id: String, val label: String = id)

@Serializable
data class AiConversationSummary(val id: String, val title: String = "", val updatedAt: String? = null)

@Serializable
data class AiActionLog(val id: String = "", val type: String = "", val description: String = "", val status: String = "ok", val createdAt: String? = null)

/** Tarjeta de obra que devuelven las herramientas (catalogService.js). */
@Serializable
data class AiCard(val id: String, val slug: String? = null, val title: String = "", val cover: String? = null)

/** ui_action emitida por el servidor ya validada (tools/controller.js). */
@Serializable
data class AiAction(
    val type: String,
    val workId: String? = null,
    val slug: String? = null,
    val title: String? = null,
    val cover: String? = null,
    val chapter: String? = null,
    val section: String? = null,
    val query: String? = null,
    val favorite: Boolean? = null,
    val status: String? = null,
    val requiresConfirmation: Boolean = false,
)

/** Eventos SSE de POST /ai/chat. */
sealed interface AiEvent {
    data class Meta(val conversationId: String) : AiEvent
    data class Visual(val state: String) : AiEvent
    data class Delta(val text: String) : AiEvent
    data class Tool(val name: String, val status: String, val summary: String?) : AiEvent
    data class Cards(val items: List<AiCard>) : AiEvent
    data class UiAction(val action: AiAction) : AiEvent
    data class Done(val messageId: String?) : AiEvent
    data class Failure(val code: String?, val message: String, val retryable: Boolean) : AiEvent
}

/** Imagen adjunta ya preparada (JPEG en base64, sin prefijo data:). */
class AiImage(val mime: String, val data: String, val preview: android.graphics.Bitmap?)

/** Error de las llamadas /ai/… con el código del servidor (no_key, quota, rate_limit…). */
class AiException(val status: Int, val code: String?, override val message: String) : Exception(message)
