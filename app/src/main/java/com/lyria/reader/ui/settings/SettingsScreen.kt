package com.lyria.reader.ui.settings

import androidx.compose.material3.Card
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lyria.reader.BuildConfig
import com.lyria.reader.R
import com.lyria.reader.ui.common.LocalContainer

@Composable
fun SettingsScreen(onBack: () -> Unit, section: String? = null) {
    val container = LocalContainer.current
    val vm: SettingsViewModel = viewModel(factory = viewModelFactory {
        initializer { SettingsViewModel(container.settingsStore, container.api) }
    })
    val consent by vm.aiConsent.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    Column(Modifier.fillMaxSize()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (section) {
                "personalization" -> {
                    Text(
                        stringResource(R.string.personalization_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.personalization_appearance),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.personalization_reader),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.personalization_coming),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                "lyria_ai" -> {
                    Text(
                        stringResource(R.string.lyria_ai_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.settings_ai_consent), modifier = Modifier.weight(1f))
                        Switch(checked = consent, onCheckedChange = vm::setAiConsent)
                    }
                    Text(
                        stringResource(R.string.settings_ai_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.lyria_ai_coming),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    Text(
                        stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.settings_ai), style = MaterialTheme.typography.titleMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.settings_ai_consent), modifier = Modifier.weight(1f))
                        Switch(checked = consent, onCheckedChange = vm::setAiConsent)
                    }
                    Text(
                        stringResource(R.string.settings_ai_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    }
                    }
                    OutlinedButton(onClick = vm::redoOnboarding, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.settings_redo_onboarding))
                    }

                    HorizontalDivider()
                    Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME))
                    Button(onClick = vm::checkUpdate, enabled = update != UpdateUi.Checking) {
                        Text(stringResource(R.string.settings_check_update))
                    }
                    when (val u = update) {
                        UpdateUi.UpToDate -> Text(stringResource(R.string.settings_up_to_date))
                        UpdateUi.Error -> Text(
                            stringResource(R.string.settings_update_error),
                            color = MaterialTheme.colorScheme.error,
                        )
                        is UpdateUi.Available -> {
                            Text(
                                stringResource(
                                    if (u.required) R.string.settings_update_required
                                    else R.string.settings_update_available,
                                    u.version,
                                ),
                            )
                            if (u.message.isNotBlank()) {
                                Text(u.message, style = MaterialTheme.typography.bodySmall)
                            }
                            if (u.url.startsWith("https://")) {
                                OutlinedButton(onClick = { uriHandler.openUri(u.url) }) {
                                    Text(stringResource(R.string.settings_open_download))
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
