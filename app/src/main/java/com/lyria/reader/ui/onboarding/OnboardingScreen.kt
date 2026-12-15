package com.lyria.reader.ui.onboarding

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

    val primary = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.background

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bg, primary.copy(alpha = 0.14f), bg)))
            .background(Brush.radialGradient(listOf(primary.copy(alpha = 0.22f), Color.Transparent), radius = 900f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            ProgressHeader(index = index, total = steps.size)
            Spacer(Modifier.height(18.dp))

            AnimatedContent(
                targetState = index,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState > initialState
                    (fadeIn(tween(280)) + slideInHorizontally(tween(320)) { if (forward) it / 5 else -it / 5 }) togetherWith
                        (fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { if (forward) -it / 5 else it / 5 })
                },
                label = "paso",
            ) { i ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (steps[i]) {
                        Step.Welcome -> {
                            HeroBadge(Icons.Filled.Favorite)
                            StepTitle(R.string.ob_welcome_title)
                            StepBody(R.string.ob_welcome_body)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill(R.string.ob_welcome_pill_1)
                                Pill(R.string.ob_welcome_pill_2)
                                Pill(R.string.ob_welcome_pill_3)
                            }
                        }
                        Step.Features -> {
                            HeroBadge(Icons.Filled.Star)
                            StepTitle(R.string.ob_features_title)
                            FeatureCard(Icons.Filled.PlayArrow, R.string.ob_ft_read, R.string.ob_feature_read)
                            FeatureCard(Icons.Filled.List, R.string.ob_ft_library, R.string.ob_feature_library)
                            FeatureCard(Icons.Filled.KeyboardArrowDown, R.string.ob_ft_download, R.string.ob_feature_download)
                            FeatureCard(Icons.Filled.Face, R.string.ob_ft_ai, R.string.ob_feature_ai)
                        }
                        Step.Folder -> {
                            HeroBadge(Icons.Filled.Place)
                            StepTitle(R.string.ob_folder_title)
                            StepBody(R.string.ob_folder_body)
                            LyriaCard(selected = folderName != null, modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(
                                        if (folderName != null) Icons.Filled.CheckCircle else Icons.Filled.Place,
                                        contentDescription = null,
                                        tint = if (folderName != null) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        if (folderName != null) stringResource(R.string.ob_folder_selected, folderName)
                                        else stringResource(R.string.ob_folder_later),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            if (folderError) {
                                LyriaCard(error = true, modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        Text(stringResource(R.string.ob_folder_error), color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            BigButton(
                                label = stringResource(if (folderName == null) R.string.ob_folder_pick else R.string.ob_folder_change),
                                onClick = { pickFolder.launch(null) },
                                outlined = folderName != null,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stringResource(R.string.ob_folder_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Step.Genres -> {
                            HeroBadge(Icons.Filled.Star)
                            StepTitle(R.string.ob_genres_title)
                            StepBody(R.string.ob_genres_body)
                            Pill(text = if (genres.isEmpty()) stringResource(R.string.ob_genres_none) else stringResource(R.string.ob_genres_count, genres.size), highlighted = genres.isNotEmpty())
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                GenreCatalog.all.forEach { (name, id) ->
                                    val selected = id in genres
                                    FilterChip(
                                        selected = selected,
                                        onClick = { genres = if (selected) genres - id else genres + id },
                                        label = { Text(name) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                }
                            }
                        }
                        Step.Ai -> {
                            com.lyria.reader.ai.LyriaPortrait(com.lyria.reader.ai.LyriaMood.Greeting, Modifier.fillMaxWidth().height(180.dp), floating = true)
                            StepTitle(R.string.ob_ai_title)
                            StepBody(R.string.ob_ai_body)
                            LyriaCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CheckRow(R.string.ob_ai_can_1)
                                    CheckRow(R.string.ob_ai_can_2)
                                    CheckRow(R.string.ob_ai_can_3)
                                }
                            }
                            LyriaCard(modifier = Modifier.fillMaxWidth()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        stringResource(R.string.ob_ai_privacy),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Text(stringResource(R.string.ob_ai_choose), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            ChoiceCard(
                                title = R.string.ob_ai_accept, hint = R.string.ob_ai_accept_hint,
                                selected = aiChoice == true,
                                onClick = { aiChoice = true; scope.launch { settings.setAiConsent(true) } },
                            )
                            ChoiceCard(
                                title = R.string.ob_ai_decline, hint = R.string.ob_ai_decline_hint,
                                selected = aiChoice == false,
                                onClick = { aiChoice = false; scope.launch { settings.setAiConsent(false) } },
                            )
                        }
                        Step.Done -> {
                            HeroBadge(Icons.Filled.CheckCircle)
                            StepTitle(R.string.ob_done_title)
                            StepBody(R.string.ob_done_body)
                            LyriaCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(stringResource(R.string.ob_sum_title), style = MaterialTheme.typography.titleMedium, color = primary)
                                    SummaryRow(R.string.ob_sum_folder, folderName ?: stringResource(R.string.ob_sum_none))
                                    SummaryRow(
                                        R.string.ob_sum_genres,
                                        if (genres.isEmpty()) stringResource(R.string.ob_sum_none) else stringResource(R.string.ob_sum_genres_value, genres.size),
                                    )
                                    SummaryRow(
                                        R.string.ob_sum_ai,
                                        when (aiChoice) {
                                            true -> stringResource(R.string.ob_sum_on)
                                            false -> stringResource(R.string.ob_sum_off)
                                            null -> stringResource(R.string.ob_sum_none)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(12.dp))
            val step = steps[index]
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (index > 0) {
                    OutlinedButton(
                        onClick = { index-- },
                        modifier = Modifier.height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, primary.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.ob_back), modifier = Modifier.padding(start = 6.dp))
                    }
                }
                val skippable = (step == Step.Folder && folderName == null) || (step == Step.Ai && aiChoice == null)
                Button(
                    onClick = {
                        if (step == Step.Done) {
                            scope.launch { settings.setOnboardingDone(true); onFinished() }
                        } else {
                            if (step == Step.Genres) scope.launch { settings.setFavoriteGenres(genres.toSet()) }
                            index++
                        }
                    },
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        stringResource(
                            when {
                                step == Step.Done -> R.string.ob_finish
                                skippable -> R.string.ob_skip
                                else -> R.string.ob_next
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Icon(
                        if (step == Step.Done) Icons.Filled.CheckCircle else Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.padding(start = 8.dp).size(20.dp),
                    )
                }
            }
        }
    }
}

// ── Componentes ──────────────────────────────────────────────────────────

@Composable
private fun ProgressHeader(index: Int, total: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i ->
                val color by animateColorAsState(
                    if (i <= index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    tween(300), label = "segmento",
                )
                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(50)).background(color))
            }
        }
        Text(
            stringResource(R.string.ob_step, index + 1, total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Icono grande con halo y anillo pulsante. */
@Composable
private fun HeroBadge(icon: ImageVector) {
    val primary = MaterialTheme.colorScheme.primary
    val t = rememberInfiniteTransition(label = "pulso")
    val s by t.animateFloat(
        initialValue = 1f, targetValue = 1.16f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "escala",
    )
    val a by t.animateFloat(
        initialValue = 0.40f, targetValue = 0.08f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "alfa",
    )
    Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(108.dp).scale(s).border(2.dp, primary.copy(alpha = a), CircleShape))
        Box(
            Modifier
                .size(90.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(primary.copy(alpha = 0.38f), primary.copy(alpha = 0.08f))))
                .border(2.dp, Brush.linearGradient(listOf(primary, primary.copy(alpha = 0.25f))), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = primary, modifier = Modifier.size(42.dp))
        }
    }
}

@Composable
private fun StepTitle(res: Int) = Text(
    stringResource(res),
    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    color = MaterialTheme.colorScheme.onSurface,
    textAlign = TextAlign.Center,
)

@Composable
private fun StepBody(res: Int) = Text(
    stringResource(res),
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)

@Composable
private fun Pill(res: Int) = Pill(stringResource(res), highlighted = true)

@Composable
private fun Pill(text: String, highlighted: Boolean = false) {
    val primary = MaterialTheme.colorScheme.primary
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (highlighted) primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (highlighted) primary.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.dp, if (highlighted) primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

/** Tarjeta con borde: resaltada cuando está seleccionada y en rojo de error si `error`. */
@Composable
private fun LyriaCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    error: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = when {
        error -> scheme.error
        selected -> scheme.primary
        else -> scheme.outlineVariant
    }
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .clip(shape)
            .background(
                when {
                    error -> scheme.error.copy(alpha = 0.10f)
                    selected -> scheme.primary.copy(alpha = 0.12f)
                    else -> scheme.surfaceVariant.copy(alpha = 0.35f)
                },
            )
            .border(if (selected || error) 2.dp else 1.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
    ) {
        // Sin esto el texto toma el color de contenido por defecto (negro) y no se lee sobre superficies oscuras.
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides scheme.onSurface,
        ) { content() }
    }
}

@Composable
private fun FeatureCard(icon: ImageVector, title: Int, text: Int) {
    val primary = MaterialTheme.colorScheme.primary
    LyriaCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(primary.copy(alpha = 0.15f))
                    .border(1.dp, primary.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = primary) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CheckRow(text: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ChoiceCard(title: Int, hint: Int, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    LyriaCard(selected = selected, onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (selected) primary else Color.Transparent)
                    .border(2.dp, if (selected) primary else MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SummaryRow(label: Int, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End)
    }
}

@Composable
private fun BigButton(label: String, onClick: () -> Unit, outlined: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    if (outlined) {
        OutlinedButton(
            onClick = onClick, shape = shape,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(label, style = MaterialTheme.typography.titleMedium) }
    } else {
        Button(onClick = onClick, shape = shape, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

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
