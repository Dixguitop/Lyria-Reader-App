package com.lyria.reader.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lyria.reader.R
import com.lyria.reader.core.common.ApiResult

/** Abre el centro de descargas desde cualquier pantalla de error de red (lo provee LyriaRoot). */
val LocalOpenDownloads = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

@Composable
fun failureMessage(error: ApiResult<Nothing>): String = when (error) {
    ApiResult.Unauthorized -> stringResource(R.string.error_session)
    ApiResult.Maintenance -> stringResource(R.string.maintenance_title)
    is ApiResult.RateLimited ->
        error.retryAfterSeconds?.let { stringResource(R.string.error_rate_limited_secs, it.toInt()) }
            ?: stringResource(R.string.error_rate_limited)
    is ApiResult.HttpError -> stringResource(R.string.error_http, error.code, error.message)
    is ApiResult.NetworkError -> stringResource(R.string.error_network)
    is ApiResult.Success -> ""
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
    }
}

@Composable
fun ErrorState(error: ApiResult<Nothing>, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (error == ApiResult.Maintenance) {
        MaintenanceState(onRetry, modifier)
        return
    }
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(failureMessage(error), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        val openDownloads = LocalOpenDownloads.current
        if (error is ApiResult.NetworkError && openDownloads != null) {
            androidx.compose.material3.OutlinedButton(onClick = openDownloads) { Text(stringResource(R.string.dl_open_center)) }
        }
    }
}

@Composable
fun MaintenanceState(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.lyria_maintenance),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
        )
        Text(stringResource(R.string.maintenance_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.maintenance_body), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}
