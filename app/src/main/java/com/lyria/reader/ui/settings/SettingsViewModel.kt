package com.lyria.reader.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.BuildConfig
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.VersionComparator
import com.lyria.reader.core.common.safeApiCall
import com.lyria.reader.core.datastore.SettingsStore
import com.lyria.reader.core.network.LyriaApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data class Available(val version: String, val message: String, val url: String, val required: Boolean) : UpdateUi
    data object Error : UpdateUi
}

class SettingsViewModel(private val settings: SettingsStore, private val api: LyriaApi) : ViewModel() {
    val aiConsent: StateFlow<Boolean> = settings.aiConsent.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _update = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val update: StateFlow<UpdateUi> = _update.asStateFlow()

    fun setAiConsent(value: Boolean) { viewModelScope.launch { settings.setAiConsent(value) } }
    fun redoOnboarding() { viewModelScope.launch { settings.setOnboardingDone(false) } }

    fun checkUpdate() {
        _update.value = UpdateUi.Checking
        viewModelScope.launch {
            _update.value = when (val r = safeApiCall { api.appVersion() }) {
                is ApiResult.Success -> {
                    val v = r.data
                    val installed = BuildConfig.VERSION_NAME
                    when {
                        VersionComparator.isOlder(installed, v.minVersion) -> UpdateUi.Available(v.minVersion, v.message, v.downloadUrl, required = true)
                        VersionComparator.isOlder(installed, v.latestVersion) -> UpdateUi.Available(v.latestVersion, v.message, v.downloadUrl, required = false)
                        else -> UpdateUi.UpToDate
                    }
                }
                else -> UpdateUi.Error
            }
        }
    }
}
