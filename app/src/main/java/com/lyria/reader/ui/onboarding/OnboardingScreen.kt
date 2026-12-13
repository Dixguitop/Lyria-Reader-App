package com.lyria.reader.ui.onboarding

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyria.reader.R
import com.lyria.reader.core.GenreCatalog
import com.lyria.reader.core.datastore.SettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class Step { Welcome, Features, Folder, Genres, Ai, Done }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(settings: SettingsStore, onFinished: () -> Unit) {
    val steps = Step.entries
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[index]
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var genres by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var aiChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var folderError by rememberSaveable { mutableStateOf(false) }
    val folderUri by settings.downloadTreeUri.collectAsStateWithLifecycle(initialValue = null)
    val folderName = remember(folderUri) { folderUri?.let { folderDisplayName(context, it) } }

    // Si se repite el onboarding desde Ajustes, parte de lo ya guardado.
    LaunchedEffect(Unit) {
        if (genres.isEmpty()) genres = settings.favoriteGenres.first().toList()
    }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val ok = persistAndCheckWritable(context, uri)
            folderError = !ok
            if (ok) scope.launch { settings.setDownloadTreeUri(uri.toString()) }
        }
    }

    BackHandler(enabled = index > 0) { index-- }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
    ) {
        Text(
            stringResource(R.string.ob_step, index + 1, steps.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                Step.Welcome -> {
                    Title(R.string.ob_welcome_title)
                    Body(R.string.ob_welcome_body)
                }
                Step.Features -> {
                    Title(R.string.ob_features_title)
                    Body(R.string.ob_feature_read)
                    Body(R.string.ob_feature_library)
                    Body(R.string.ob_feature_download)
                    Body(R.string.ob_feature_ai)
                }
                Step.Folder -> {
                    Title(R.string.ob_folder_title)
                    Body(R.string.ob_folder_body)
                    if (folderName != null) {
                        Text(
                            stringResource(R.string.ob_folder_selected, folderName),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        Body(R.string.ob_folder_later)
                    }
                    if (folderError) {
                        Text(stringResource(R.string.ob_folder_error), color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = { pickFolder.launch(null) }) {
                        Text(stringResource(if (folderName == null) R.string.ob_folder_pick else R.string.ob_folder_change))
                    }
                }
                Step.Genres -> {
                    Title(R.string.ob_genres_title)
                    Body(R.string.ob_genres_body)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GenreCatalog.all.forEach { (name, id) ->
                            FilterChip(
                                selected = id in genres,
                                onClick = { genres = if (id in genres) genres - id else genres + id },
                                label = { Text(name) },
                            )
                        }
                    }
                }
                Step.Ai -> {
                    Title(R.string.ob_ai_title)
                    Body(R.string.ob_ai_body)
                    Body(R.string.ob_ai_can_1)
                    Body(R.string.ob_ai_can_2)
                    Body(R.string.ob_ai_can_3)
                    Text(
                        stringResource(R.string.ob_ai_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { aiChoice = true; scope.launch { settings.setAiConsent(true) } }) {
                            Text(stringResource(R.string.ob_ai_accept))
                        }
                        OutlinedButton(onClick = { aiChoice = false; scope.launch { settings.setAiConsent(false) } }) {
                            Text(stringResource(R.string.ob_ai_decline))
                        }
                    }
                    when (aiChoice) {
                        true -> Text(stringResource(R.string.ob_ai_accepted), color = MaterialTheme.colorScheme.primary)
                        false -> Text(stringResource(R.string.ob_ai_declined), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        null -> Unit
                    }
                }
                Step.Done -> {
                    Title(R.string.ob_done_title)
                    Body(R.string.ob_done_body)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (index > 0) {
                TextButton(onClick = { index-- }) { Text(stringResource(R.string.ob_back)) }
            } else {
                Spacer(Modifier.height(0.dp))
            }
            if (step == Step.Done) {
                Button(onClick = {
                    scope.launch {
                        settings.setOnboardingDone(true)
                        onFinished()
                    }
                }) { Text(stringResource(R.string.ob_finish)) }
            } else {
                Button(onClick = {
                    if (step == Step.Genres) scope.launch { settings.setFavoriteGenres(genres.toSet()) }
                    index++
                }) {
                    val skippable = (step == Step.Folder && folderName == null) || (step == Step.Ai && aiChoice == null)
                    Text(stringResource(if (skippable) R.string.ob_skip else R.string.ob_next))
                }
            }
        }
    }
}

@Composable private fun Title(res: Int) =
    Text(stringResource(res), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)

@Composable private fun Body(res: Int) =
    Text(stringResource(res), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)

private fun folderDisplayName(context: Context, uriString: String): String? =
    runCatching { DocumentFile.fromTreeUri(context, Uri.parse(uriString))?.name }.getOrNull()

/** Conserva el permiso (SAF) y comprueba que realmente se pueda escribir en la carpeta. */
private fun persistAndCheckWritable(context: Context, uri: Uri): Boolean = try {
    context.contentResolver.takePersistableUriPermission(
        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
    )
    DocumentFile.fromTreeUri(context, uri)?.canWrite() == true
} catch (e: SecurityException) {
    false
}
