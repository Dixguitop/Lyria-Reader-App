package com.lyria.reader.core.common

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

/** Resultado tipado de una llamada de red. Nunca lanza para errores esperados. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    /** 401: sesión inexistente o expirada. No hay endpoint de refresh: hay que volver a pedir código. */
    data object Unauthorized : ApiResult<Nothing>
    /** 503 con {"maintenance":true}. Un 503 normal NO es mantenimiento. */
    data object Maintenance : ApiResult<Nothing>
    data class RateLimited(val retryAfterSeconds: Long?) : ApiResult<Nothing>
    data class HttpError(val code: Int, val message: String) : ApiResult<Nothing>
    /** Sin conexión, timeout o servidor dormido (cold start). */
    data class NetworkError(val cause: Throwable) : ApiResult<Nothing>
}

private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

suspend fun <T> safeApiCall(block: suspend () -> T): ApiResult<T> =
    try {
        ApiResult.Success(block())
    } catch (e: HttpException) {
        mapHttp(e)
    } catch (e: IOException) {
        ApiResult.NetworkError(e)
    }

private fun mapHttp(e: HttpException): ApiResult<Nothing> {
    val body: JsonObject? = runCatching {
        e.response()?.errorBody()?.string()?.let { lenientJson.parseToJsonElement(it).jsonObject }
    }.getOrNull()
    val message = body?.get("error")?.jsonPrimitive?.contentOrNull ?: "Error ${e.code()}"
    return when (e.code()) {
        401 -> ApiResult.Unauthorized
        429 -> ApiResult.RateLimited(e.response()?.headers()?.get("Retry-After")?.toLongOrNull())
        503 -> if (body?.get("maintenance")?.jsonPrimitive?.booleanOrNull == true) ApiResult.Maintenance
        else ApiResult.HttpError(503, message)
        else -> ApiResult.HttpError(e.code(), message)
    }
}

/** Devuelve el fallo tipado (sin dato) o null si fue éxito. */
fun ApiResult<*>.failureOrNull(): ApiResult<Nothing>? = when (this) {
    is ApiResult.Success -> null
    ApiResult.Unauthorized -> ApiResult.Unauthorized
    ApiResult.Maintenance -> ApiResult.Maintenance
    is ApiResult.RateLimited -> this
    is ApiResult.HttpError -> this
    is ApiResult.NetworkError -> this
}

inline fun <T, R> ApiResult<T>.mapData(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    else -> failureOrNull()!!
}
