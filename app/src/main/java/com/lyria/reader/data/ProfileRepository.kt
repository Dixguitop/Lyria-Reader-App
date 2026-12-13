package com.lyria.reader.data

import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.failureOrNull
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.core.network.ProfileResumenDto
import com.lyria.reader.core.network.ProfileSyncResponse
import java.util.TimeZone

class ProfileRepository(private val api: LyriaApi, private val auth: AuthRepository) {
    private fun tzOffsetMinutes(): Int = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000 * -1
    // getTimezoneOffset en JS es positivo al oeste; TimeZone.getOffset es inverso → coincidir con web.

    suspend fun resumen(): ApiResult<ProfileResumenDto> {
        if (auth.state.value !is SessionState.LoggedIn) return ApiResult.Unauthorized
        val r = safeApiCall { api.profileResumen(tz = tzOffsetMinutes(), dias = 30) }
        if (r == ApiResult.Unauthorized) auth.onSessionExpired()
        return r
    }

    suspend fun sincronizar(): ApiResult<ProfileSyncResponse> {
        if (auth.state.value !is SessionState.LoggedIn) return ApiResult.Unauthorized
        val r = safeApiCall { api.profileSync(tz = tzOffsetMinutes(), dias = 30) }
        if (r is ApiResult.Success) {
            // Mantener sesión alineada con XP/títulos nuevos
            // Session update se hace en ViewModel vía auth si hace falta
        }
        if (r == ApiResult.Unauthorized) auth.onSessionExpired()
        return r
    }
}
