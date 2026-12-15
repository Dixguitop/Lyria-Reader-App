package com.lyria.reader.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import com.lyria.reader.core.download.Formatters
import com.lyria.reader.ui.downloads.rememberFolderGate
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.lyria.reader.ui.common.appear
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.lyria.reader.BuildConfig
import com.lyria.reader.R
import com.lyria.reader.data.SessionState
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Ajustes: cuenta, apariencia, Lyria AI, almacenamiento, introducción, información y versión.
 * Solo contiene controles que ya funcionan; lo demás de Lyria AI llega con la Entrega 2.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsHub(
    vm: SettingsViewModel,
    consent: Boolean,
    update: UpdateUi,
    onNavigate: (String) -> Unit,
) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val session by container.authRepository.state.collectAsStateWithLifecycle()
    val user = (session as? SessionState.LoggedIn)?.user

    var cacheBytes by remember { mutableLongStateOf(-1L) }
    var clearing by remember { mutableStateOf(false) }
    LaunchedEffect(clearing) {
        if (!clearing) {
            cacheBytes = withContext(Dispatchers.IO) { context.imageLoader.diskCache?.size ?: 0L }
        }
    }

    Text(
        stringResource(R.string.settings_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
    )

    if (user != null) {
        SectionCard(R.string.settings_section_account) {
            Text(user.username?.takeIf { it.isNotBlank() } ?: user.correo, style = MaterialTheme.typography.titleMedium)
            Text(user.correo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(
                onClick = { scope.launch { container.authRepository.logout() } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.logout)) }
        }
    }

    SectionCard(R.string.settings_section_general) {
        NavRow(R.string.drawer_personalization) { onNavigate(Routes.PERSONALIZATION) }
        HorizontalDivider()
        NavRow(R.string.drawer_lyria_ai) { onNavigate(Routes.LYRIA_AI) }
        HorizontalDivider()
        NavRow(R.string.drawer_info) { onNavigate(Routes.INFO) }
    }

    SectionCard(R.string.settings_ai) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.settings_ai_consent), modifier = Modifier.weight(1f))
            Switch(checked = consent, onCheckedChange = vm::setAiConsent)
        }
        Text(
            stringResource(R.string.settings_ai_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val gate = rememberFolderGate()
    val treeUri by container.settingsStore.downloadTreeUri.collectAsStateWithLifecycle(initialValue = null)
    val parallel by container.settingsStore.downloadParallel.collectAsStateWithLifecycle(initialValue = 2)
    val wifiOnly by container.settingsStore.downloadWifiOnly.collectAsStateWithLifecycle(initialValue = false)
    val dlQuality by container.settingsStore.downloadQuality.collectAsStateWithLifecycle(initialValue = "720")
    val usedBytes by container.downloadRepository.totalBytes.collectAsStateWithLifecycle(initialValue = 0L)
    var folderName by remember { mutableStateOf<String?>(null) }
    var confirmChange by remember { mutableStateOf(false) }
    LaunchedEffect(treeUri) {
        folderName = treeUri?.let { withContext(Dispatchers.IO) { container.downloadFolder.displayName(it) } }
    }

    SectionCard(R.string.dl_set_section) {
        Text(stringResource(R.string.dl_set_folder), style = MaterialTheme.typography.bodyMedium)
        Text(
            folderName ?: stringResource(if (treeUri == null) R.string.dl_set_folder_none else R.string.dl_gate_unavailable_title),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { if (treeUri == null) gate.pick() else confirmChange = true },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(if (treeUri == null) R.string.dl_gate_pick else R.string.dl_set_change)) }
        HorizontalDivider()
        Text(stringResource(R.string.dl_set_parallel), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..3).forEach { n ->
                FilterChip(
                    selected = parallel == n,
                    onClick = { scope.launch { container.settingsStore.setDownloadParallel(n) } },
                    label = { Text(n.toString()) },
                )
            }
        }
        Text(stringResource(R.string.dl_set_parallel_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.dl_set_wifi))
                Text(stringResource(R.string.dl_set_wifi_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = wifiOnly,
                onCheckedChange = { v ->
                    scope.launch {
                        container.settingsStore.setDownloadWifiOnly(v)
                        // La restricción de red es del Worker: se relanza si hay algo pendiente (lo ya descargado se conserva).
                        if (container.database.downloadDao().queuedCount() > 0) container.downloadScheduler.ensureRunning(replace = true)
                    }
                },
            )
        }
        HorizontalDivider()
        Text(stringResource(R.string.dl_set_quality), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.dl_set_quality_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("360", "480", "720", "1080", "full").forEach { q ->
                FilterChip(
                    selected = dlQuality == q,
                    onClick = { scope.launch { container.settingsStore.setDownloadQuality(q) } },
                    label = { Text(if (q == "full") stringResource(R.string.dl_set_quality_full) else "${q}p") },
                )
            }
        }
        HorizontalDivider()
        Text(
            stringResource(R.string.dl_set_size) + ": " + Formatters.bytes(usedBytes),
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(onClick = { onNavigate(Routes.DOWNLOADS) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.dl_open_center))
        }
    }
    if (confirmChange) {
        com.lyria.reader.ui.common.LyriaAlert(
            onDismissRequest = { confirmChange = false },
            title = stringResource(R.string.dl_change_title),
            text = { Text(stringResource(R.string.dl_change_text)) },
            confirmButton = { TextButton(onClick = { confirmChange = false; gate.pick() }) { Text(stringResource(R.string.dl_set_change)) } },
            dismissButton = { TextButton(onClick = { confirmChange = false }) { Text(stringResource(R.string.dl_keep)) } },
        )
    }

    SectionCard(R.string.settings_section_storage) {
        Text(
            stringResource(R.string.settings_cache_size, if (cacheBytes < 0) "…" else formatBytes(cacheBytes)),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(R.string.settings_cache_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            enabled = !clearing,
            onClick = {
                clearing = true
                scope.launch {
                    withContext(Dispatchers.IO) {
                        context.imageLoader.memoryCache?.clear()
                        context.imageLoader.diskCache?.clear()
                    }
                    clearing = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(if (clearing) R.string.settings_cache_clearing else R.string.settings_cache_clear)) }
    }

    OutlinedButton(onClick = vm::redoOnboarding, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_redo_onboarding))
    }

    SectionCard(R.string.settings_section_version) {
        Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME))
        Button(
            onClick = vm::checkUpdate,
            enabled = update != UpdateUi.Checking,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.settings_check_update)) }
        when (val u = update) {
            UpdateUi.Checking -> Text(stringResource(R.string.info_sending), style = MaterialTheme.typography.bodySmall)
            UpdateUi.UpToDate -> Text(stringResource(R.string.settings_up_to_date))
            UpdateUi.Error -> Text(stringResource(R.string.settings_update_error), color = MaterialTheme.colorScheme.error)
            is UpdateUi.Available -> {
                Text(
                    stringResource(
                        if (u.required) R.string.settings_update_required else R.string.settings_update_available,
                        u.version,
                    ),
                )
                if (u.message.isNotBlank()) Text(u.message, style = MaterialTheme.typography.bodySmall)
                if (u.url.startsWith("https://")) {
                    OutlinedButton(onClick = { uriHandler.openUri(u.url) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.settings_open_download))
                    }
                }
            }
            UpdateUi.Idle -> Unit
        }
    }
}

@Composable
private fun SectionCard(title: Int, content: @Composable () -> Unit) {
    com.lyria.reader.ui.common.FxCard(Modifier.fillMaxWidth().then(Modifier.appear())) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun NavRow(label: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
}
