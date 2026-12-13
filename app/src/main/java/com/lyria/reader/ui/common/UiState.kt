package com.lyria.reader.ui.common

import androidx.compose.runtime.compositionLocalOf
import com.lyria.reader.core.AppContainer
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.common.failureOrNull

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Content<T>(val data: T) : UiState<T>
    data class Failed(val error: ApiResult<Nothing>) : UiState<Nothing>
}

fun <T> ApiResult<T>.toUiState(): UiState<T> = when (this) {
    is ApiResult.Success -> UiState.Content(data)
    else -> UiState.Failed(failureOrNull()!!)
}

val LocalContainer = compositionLocalOf<AppContainer> { error("AppContainer no provisto") }
