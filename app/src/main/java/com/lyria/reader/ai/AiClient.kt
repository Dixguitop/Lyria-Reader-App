package com.lyria.reader.ai

import com.lyria.reader.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Cliente HTTP de Lyria AI. Se usa OkHttp directo (y no Retrofit) para conservar el `code` del servidor
 * (no_key, quota, rate_limit…) y leer el stream SSE de /ai/chat. La sesión viaja en la cabecera Authorization
 * (interceptor del cliente). Las API keys solo se envían al guardarlas/validarlas y nunca se vuelven a recibir.
 */
class AiClient(private val http: OkHttpClient, baseUrl: String) {
    private val root = baseUrl.trimEnd('/')
    private val base = "$root/ai"
    private val json = NetworkFactory.json
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    class Reply(val status: Int, val body: JsonObject?)

    private fun parseObj(text: String?): JsonObject? =
        runCatching { text?.takeIf { it.isNotBlank() }?.let { json.parseToJsonElement(it).jsonObject } }.getOrNull()

    private fun request(method: String, path: String, body: JsonElement?): Request {
        val rb = body?.let { json.encodeToString(JsonElement.serializer(), it).toRequestBody(jsonType) }
        return Request.Builder().url(base + path).method(method, rb ?: if (method == "GET" || method == "DELETE") null else "{}".toRequestBody(jsonType)).build()
    }

    /** Llamada normal. No lanza por códigos HTTP: devuelve el estado y el cuerpo. Lanza [AiException] solo sin conexión. */
    suspend fun call(method: String, path: String, body: JsonElement? = null): Reply = withContext(Dispatchers.IO) {
        try {
            http.newCall(request(method, path, body)).execute().use { r -> Reply(r.code, parseObj(r.body?.string())) }
        } catch (e: IOException) {
            throw AiException(0, "network", "No se pudo conectar con el servidor.")
        }
    }

    /** Como [call] pero convierte cualquier estado no 2xx en [AiException] con el mensaje del servidor. */
    suspend fun ok(method: String, path: String, body: JsonElement? = null): JsonObject {
        val r = call(method, path, body)
        if (r.status !in 200..299) throw errorOf(r)
        return r.body ?: JsonObject(emptyMap())
    }

    fun errorOf(r: Reply): AiException {
        val msg = r.body?.get("error")?.jsonPrimitive?.contentOrNull
            ?: if (r.status == 401) "Inicia sesión para usar Lyria AI." else "Error ${r.status}"
        return AiException(r.status, r.body?.get("code")?.jsonPrimitive?.contentOrNull ?: if (r.status == 401) "login_required" else null, msg)
    }

    fun <T> decode(el: JsonElement, ser: kotlinx.serialization.KSerializer<T>): T = json.decodeFromJsonElement(ser, el)

    /** Despierta el servidor (Render se duerme). Devuelve true si respondió. */
    private fun wakeServer(): Boolean = try {
        http.newBuilder().readTimeout(70, java.util.concurrent.TimeUnit.SECONDS).build()
            .newCall(Request.Builder().url("$root/health").get().build()).execute().use { it.isSuccessful }
    } catch (e: IOException) { false }

    /** Chat con respuestas progresivas (SSE sobre POST). Se cancela al cancelar la colección del flujo. */
    fun chat(body: JsonObject): Flow<AiEvent> = flow {
        val call = http.newCall(request("POST", "/chat", body))
        currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
        // Si el servidor estaba dormido la conexión falla o tarda: se le despierta y se reintenta UNA vez.
        val resp = try { call.execute() } catch (e: IOException) {
            if (!currentCoroutineContext().job.isActive) return@flow
            wakeServer()
            val again = http.newCall(request("POST", "/chat", body))
            currentCoroutineContext().job.invokeOnCompletion { again.cancel() }
            try { again.execute() } catch (e2: IOException) {
                emit(AiEvent.Failure("network", "No se pudo conectar con el servidor. Revisa tu conexión.", true)); return@flow
            }
        }
        resp.use { r ->
            if (!r.isSuccessful) {
                val err = errorOf(Reply(r.code, parseObj(r.body?.string())))
                emit(AiEvent.Failure(err.code, err.message, err.code != "login_required")); return@flow
            }
            val source = r.body?.source() ?: return@flow
            var event = ""
            var finished = false
            val data = StringBuilder()
            try {
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.startsWith(":") -> Unit // latido del servidor (": ping"): solo mantiene viva la conexión
                        line.startsWith("event:") -> event = line.substring(6).trim()
                        line.startsWith("data:") -> { if (data.isNotEmpty()) data.append('\n'); data.append(line.substring(5).trimStart()) }
                        line.isEmpty() -> {
                            if (event.isNotEmpty() || data.isNotEmpty()) parseEvent(event, data.toString())?.let {
                                if (it is AiEvent.Done || it is AiEvent.Failure) finished = true
                                emit(it)
                            }
                            event = ""; data.clear()
                        }
                    }
                }
            } catch (e: IOException) {
                if (currentCoroutineContext().job.isActive) {
                    val msg = if (e is SocketTimeoutException) "El servidor no responde. Puede estar despertando: reintenta en unos segundos." else "Se interrumpió la conexión."
                    emit(AiEvent.Failure("network", msg, true)); finished = true
                }
            }
            // El stream se cerró sin «done»/«error» (servidor reiniciado o red cortada): antes quedaba una respuesta vacía marcada como hecha.
            if (!finished && currentCoroutineContext().job.isActive) emit(AiEvent.Failure("network", "Se interrumpió la conexión.", true))
        }
    }.flowOn(Dispatchers.IO)

    private fun parseEvent(type: String, raw: String): AiEvent? {
        val o = parseObj(raw) ?: return null
        fun s(k: String) = o[k]?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.jsonPrimitive?.contentOrNull
        return when (type) {
            "meta" -> s("conversationId")?.let { AiEvent.Meta(it) }
            "delta" -> AiEvent.Delta(s("text").orEmpty())
            "tool" -> AiEvent.Tool(s("name").orEmpty(), s("status").orEmpty(), s("summary"))
            "cards" -> o["items"]?.let { AiEvent.Cards(runCatching { json.decodeFromJsonElement(kotlinx.serialization.builtins.ListSerializer(AiCard.serializer()), it) }.getOrDefault(emptyList())) }
            "ui_action" -> o["action"]?.let { runCatching { json.decodeFromJsonElement(AiAction.serializer(), it) }.getOrNull() }?.let { AiEvent.UiAction(it) }
            "done" -> AiEvent.Done(s("messageId"))
            "error" -> AiEvent.Failure(s("code"), s("message") ?: "No se pudo completar la solicitud.", o["retryable"]?.jsonPrimitive?.booleanOrNull == true)
            "state" -> s("visual")?.let { AiEvent.Visual(it) }
            else -> null
        }
    }

    companion object {
        fun obj(block: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit): JsonObject = buildJsonObject(block)
        fun images(list: List<AiImage>): JsonElement = buildJsonArray {
            list.forEach { add(buildJsonObject { put("mime", it.mime); put("data", it.data) }) }
        }
        fun str(v: String?): JsonElement = if (v == null) kotlinx.serialization.json.JsonNull else JsonPrimitive(v)
    }
}
