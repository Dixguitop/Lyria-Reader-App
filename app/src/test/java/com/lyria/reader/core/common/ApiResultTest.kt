package com.lyria.reader.core.common

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ApiResultTest {
    private fun http(code: Int, body: String = "{}", retryAfter: String? = null): HttpException {
        val raw = okhttp3.Response.Builder()
            .request(okhttp3.Request.Builder().url("http://localhost/").build())
            .protocol(okhttp3.Protocol.HTTP_1_1).code(code).message("x")
            .apply { if (retryAfter != null) header("Retry-After", retryAfter) }
            .build()
        return HttpException(Response.error<Any>(body.toResponseBody("application/json".toMediaType()), raw))
    }

    @Test fun successIsWrapped() = runBlocking {
        assertEquals(ApiResult.Success(5), safeApiCall { 5 })
    }

    @Test fun http401IsUnauthorized() = runBlocking {
        assertEquals(ApiResult.Unauthorized, safeApiCall<Int> { throw http(401) })
    }

    @Test fun http503WithMaintenanceFlagIsMaintenance() = runBlocking {
        assertEquals(ApiResult.Maintenance, safeApiCall<Int> { throw http(503, """{"maintenance":true}""") })
    }

    @Test fun plain503IsNotMaintenance() = runBlocking {
        val r = safeApiCall<Int> { throw http(503, """{"error":"caído"}""") }
        assertEquals(ApiResult.HttpError(503, "caído"), r)
    }

    @Test fun http429KeepsRetryAfter() = runBlocking {
        assertEquals(ApiResult.RateLimited(7L), safeApiCall<Int> { throw http(429, retryAfter = "7") })
    }

    @Test fun ioExceptionIsNetworkError() = runBlocking {
        assertTrue(safeApiCall<Int> { throw IOException("timeout") } is ApiResult.NetworkError)
    }

    @Test fun mapDataKeepsFailures() {
        val failed: ApiResult<Int> = ApiResult.Maintenance
        assertEquals(ApiResult.Maintenance, failed.mapData { it + 1 })
        assertEquals(ApiResult.Success(6), (ApiResult.Success(5) as ApiResult<Int>).mapData { it + 1 })
    }
}
