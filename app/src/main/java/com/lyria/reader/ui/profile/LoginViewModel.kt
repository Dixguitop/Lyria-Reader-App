package com.lyria.reader.ui.profile

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.R
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.data.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUi(
    val email: String = "",
    val code: String = "",
    val codeSent: Boolean = false,
    val loading: Boolean = false,
    @StringRes val errorRes: Int? = null,
    /** Mensaje literal del servidor (p. ej. fallo al enviar el correo). */
    val errorText: String? = null,
)

class LoginViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _ui = MutableStateFlow(LoginUi())
    val ui: StateFlow<LoginUi> = _ui.asStateFlow()

    fun onEmail(v: String) = _ui.update { it.copy(email = v, errorRes = null, errorText = null) }
    fun onCode(v: String) = _ui.update { it.copy(code = v.filter(Char::isLetterOrDigit), errorRes = null, errorText = null) }
    fun changeEmail() = _ui.update { it.copy(codeSent = false, code = "", errorRes = null, errorText = null) }

    fun sendCode() {
        val email = _ui.value.email.trim()
        if (!EMAIL.matches(email)) { _ui.update { it.copy(errorRes = R.string.login_invalid_email) }; return }
        _ui.update { it.copy(loading = true, errorRes = null, errorText = null) }
        viewModelScope.launch {
            when (val r = auth.requestCode(email)) {
                is ApiResult.Success -> _ui.update { it.copy(loading = false, codeSent = true) }
                is ApiResult.HttpError -> _ui.update { it.copy(loading = false, errorText = r.message) }
                ApiResult.Maintenance, ApiResult.Unauthorized -> _ui.update { it.copy(loading = false, errorRes = R.string.maintenance_title) }
                is ApiResult.RateLimited -> _ui.update { it.copy(loading = false, errorRes = R.string.error_rate_limited) }
                is ApiResult.NetworkError -> _ui.update { it.copy(loading = false, errorRes = R.string.error_network) }
            }
        }
    }

    fun verify() {
        val s = _ui.value
        if (s.code.isBlank()) return
        _ui.update { it.copy(loading = true, errorRes = null, errorText = null) }
        viewModelScope.launch {
            when (val r = auth.verify(s.email, s.code)) {
                is ApiResult.Success -> _ui.value = LoginUi()
                ApiResult.Unauthorized -> _ui.update { it.copy(loading = false, errorRes = R.string.login_bad_code) }
                is ApiResult.HttpError -> _ui.update { it.copy(loading = false, errorText = r.message) }
                ApiResult.Maintenance -> _ui.update { it.copy(loading = false, errorRes = R.string.maintenance_title) }
                is ApiResult.RateLimited -> _ui.update { it.copy(loading = false, errorRes = R.string.error_rate_limited) }
                is ApiResult.NetworkError -> _ui.update { it.copy(loading = false, errorRes = R.string.error_network) }
            }
        }
    }

    private companion object { val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") }
}
