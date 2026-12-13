package com.lyria.reader.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.network.ProfileResumenDto
import com.lyria.reader.data.AuthRepository
import com.lyria.reader.data.ProfileRepository
import com.lyria.reader.ui.common.UiState
import com.lyria.reader.ui.common.toUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val profile: ProfileRepository,
    private val auth: AuthRepository,
) : ViewModel() {
    private val _resumen = MutableStateFlow<UiState<ProfileResumenDto>>(UiState.Loading)
    val resumen: StateFlow<UiState<ProfileResumenDto>> = _resumen.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    init { refresh(sync = true) }

    fun refresh(sync: Boolean = false) {
        viewModelScope.launch {
            _resumen.value = UiState.Loading
            if (sync) {
                _syncing.value = true
                when (val s = profile.sincronizar()) {
                    is ApiResult.Success -> {
                        auth.applyUser(s.data.usuario)
                        _resumen.value = UiState.Content(
                            ProfileResumenDto(
                                usuario = s.data.usuario,
                                stats = s.data.stats,
                                actividad = s.data.actividad,
                                titulos = s.data.titulos,
                                logros = s.data.logros,
                                categorias = s.data.categorias,
                            ),
                        )
                        _syncing.value = false
                        return@launch
                    }
                    else -> Unit
                }
                _syncing.value = false
            }
            when (val r = profile.resumen()) {
                is ApiResult.Success -> {
                    auth.applyUser(r.data.usuario)
                    _resumen.value = UiState.Content(r.data)
                }
                else -> _resumen.value = r.toUiState()
            }
        }
    }

    fun setActiveTitle(title: String?) {
        viewModelScope.launch {
            // Backend acepta null/"" para quitar título activo
            val value = title?.takeIf { it.isNotBlank() } ?: ""
            when (auth.updateProfile(activeTitle = value)) {
                is ApiResult.Success -> refresh(sync = false)
                else -> Unit
            }
        }
    }
}
