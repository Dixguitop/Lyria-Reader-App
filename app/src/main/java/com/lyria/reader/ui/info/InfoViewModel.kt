package com.lyria.reader.ui.info

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.BuildConfig
import com.lyria.reader.R
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.network.LyriaApi
import com.lyria.reader.core.network.ReportBody
import com.lyria.reader.core.network.SuggestionBody
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Resultado de un envío. `message` es un recurso de texto para mostrarlo tal cual. */
data class SendState(
    val sending: Boolean = false,
    @StringRes val message: Int? = null,
    val success: Boolean = false,
)

class InfoViewModel(private val api: LyriaApi) : ViewModel() {
    private val _report = MutableStateFlow(SendState())
    val report: StateFlow<SendState> = _report.asStateFlow()

    private val _suggestion = MutableStateFlow(SendState())
    val suggestion: StateFlow<SendState> = _suggestion.asStateFlow()

    fun clearReport() { _report.value = SendState() }
    fun clearSuggestion() { _suggestion.value = SendState() }

    fun sendReport(text: String) {
        val clean = text.trim()
        if (clean.length < 5) {
            _report.value = SendState(message = R.string.info_report_short)
            return
        }
        if (_report.value.sending) return
        _report.value = SendState(sending = true)
        viewModelScope.launch {
            val r = safeApiCall {
                api.sendReport(ReportBody(clean, PLATFORM, BuildConfig.VERSION_NAME, LANG))
            }
            _report.value = r.toState(R.string.info_report_sent)
        }
    }

    fun sendSuggestion(title: String, desc: String, help: String) {
        val t = title.trim()
        val d = desc.trim()
        if (t.length < 3 || d.length < 5) {
            _suggestion.value = SendState(message = R.string.info_sug_missing)
            return
        }
        if (_suggestion.value.sending) return
        _suggestion.value = SendState(sending = true)
        viewModelScope.launch {
            val r = safeApiCall {
                api.sendSuggestion(SuggestionBody(t, d, help.trim(), PLATFORM, BuildConfig.VERSION_NAME, LANG))
            }
            _suggestion.value = r.toState(R.string.info_sug_sent)
        }
    }

    private fun ApiResult<*>.toState(@StringRes okMessage: Int): SendState = when (this) {
        is ApiResult.Success -> SendState(message = okMessage, success = true)
        is ApiResult.NetworkError -> SendState(message = R.string.info_err_network)
        is ApiResult.RateLimited -> SendState(message = R.string.info_err_rate)
        else -> SendState(message = R.string.info_err_server)
    }

    private companion object {
        const val PLATFORM = "app-android"
        const val LANG = "es"
    }
}
