package com.lyria.reader.data

import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.failureOrNull
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.core.network.RequestCodeBody
import com.lyria.reader.core.network.UserDto
import com.lyria.reader.core.network.VerifyCodeBody
import com.lyria.reader.core.security.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    data class LoggedIn(val user: UserDto) : SessionState
    /** Hay token pero no se pudo comprobar (sin red, servidor dormido…). El token NO se borra. */
    data class Failed(val error: ApiResult<Nothing>) : SessionState
}

class AuthRepository(private val api: LyriaApi, private val session: SessionStore) {
    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    suspend fun restore() {
        val token = withContext(Dispatchers.IO) { session.token() }
        if (token == null) { _state.value = SessionState.LoggedOut; return }
        _state.value = SessionState.Loading
        when (val r = safeApiCall { api.me().usuario }) {
            is ApiResult.Success -> _state.value = SessionState.LoggedIn(r.data)
            ApiResult.Unauthorized -> onSessionExpired()
            else -> _state.value = SessionState.Failed(r.failureOrNull()!!)
        }
    }

    suspend fun requestCode(email: String): ApiResult<Unit> =
        safeApiCall { api.requestCode(RequestCodeBody(normalize(email))) }.let { r ->
            if (r is ApiResult.Success) ApiResult.Success(Unit) else r.failureOrNull()!!
        }

    /** Un 401 aquí significa código incorrecto o vencido (no "sesión expirada"). */
    suspend fun verify(email: String, code: String): ApiResult<UserDto> {
        val r = safeApiCall { api.verifyCode(VerifyCodeBody(normalize(email), code.trim())) }
        if (r is ApiResult.Success) {
            withContext(Dispatchers.IO) { session.save(r.data.token) }
            _state.value = SessionState.LoggedIn(r.data.usuario)
            return ApiResult.Success(r.data.usuario)
        }
        return r.failureOrNull()!!
    }

    suspend fun logout() {
        withContext(Dispatchers.IO) { session.clear() }
        _state.value = SessionState.LoggedOut
    }

    suspend fun onSessionExpired() = logout()

    private fun normalize(email: String) = email.trim().lowercase()
}
