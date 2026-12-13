package com.lyria.reader.ui.settings

import androidx.compose.foundation.horizontalScroll
import com.lyria.reader.core.datastore.AppAccent
import com.lyria.reader.core.datastore.AppCorners
import com.lyria.reader.core.datastore.AppFont
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyria.reader.R
import com.lyria.reader.core.datastore.AppAppearance
import com.lyria.reader.core.datastore.AppDensity
import com.lyria.reader.core.datastore.AppThemePreset
import com.lyria.reader.core.datastore.ImageQuality
import com.lyria.reader.core.datastore.ReaderFit
import com.lyria.reader.core.datastore.ReaderMode
import com.lyria.reader.core.datastore.ReaderPrefs
import com.lyria.reader.core.datastore.ReaderTheme
import com.lyria.reader.ui.common.LocalContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationScreen(onBack: () -> Unit) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    val appearance by container.settingsStore.appearance.collectAsStateWithLifecycle(initialValue = AppAppearance())
    val reader by container.settingsStore.readerPrefs.collectAsStateWithLifecycle(initialValue = ReaderPrefs())

    Column(Modifier.fillMaxSize()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.personalization_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)

            Text(stringResource(R.string.personalization_themes), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.personalization_themes_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemePreset.entries.forEach { preset ->
                    val selected = appearance.preset == preset
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .clickable {
                                scope.launch {
                                    container.settingsStore.updateAppearance { it.copy(preset = preset) }
                                }
                            }
                            .padding(10.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(Modifier.size(48.dp, 28.dp).clip(RoundedCornerShape(6.dp))) {
                                Box(Modifier.weight(1f).fillMaxSize().background(presetSwatch(preset).first))
                                Box(Modifier.weight(1f).fillMaxSize().background(presetSwatch(preset).second))
                            }
                            Text(preset.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }

            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.personalization_amoled))
                    Text(stringResource(R.string.personalization_amoled_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = appearance.amoled,
                    onCheckedChange = { v ->
                        scope.launch { container.settingsStore.updateAppearance { it.copy(amoled = v) } }
                    },
                )
            }

            Text(stringResource(R.string.personalization_density), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DensityChip(AppDensity.Compact, R.string.personalization_density_compact, appearance.density) {
                    scope.launch { container.settingsStore.updateAppearance { a -> a.copy(density = it) } }
                }
                DensityChip(AppDensity.Comfortable, R.string.personalization_density_comfortable, appearance.density) {
                    scope.launch { container.settingsStore.updateAppearance { a -> a.copy(density = it) } }
                }
                DensityChip(AppDensity.Spacious, R.string.personalization_density_spacious, appearance.density) {
                    scope.launch { container.settingsStore.updateAppearance { a -> a.copy(density = it) } }
                }
            }

            Text("Color de acento", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppAccent.entries.forEach { option ->
                    FilterChip(
                        selected = appearance.accent == option,
                        onClick = { scope.launch { container.settingsStore.updateAppearance { it.copy(accent = option) } } },
                        label = { Text(option.label) },
                    )
                }
            }

            Text("Esquinas", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppCorners.entries.forEach { option ->
                    FilterChip(
                        selected = appearance.corners == option,
                        onClick = { scope.launch { container.settingsStore.updateAppearance { it.copy(corners = option) } } },
                        label = { Text(option.label) },
                    )
                }
            }

            Text("Tipografía", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppFont.entries.forEach { f ->
                    FilterChip(
                        selected = appearance.font == f,
                        onClick = { scope.launch { container.settingsStore.updateAppearance { it.copy(font = f) } } },
                        label = { Text(f.label) },
                    )
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.personalization_reader_defaults), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.personalization_reader_defaults_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text(stringResource(R.string.reader_mode), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = reader.mode == ReaderMode.Vertical, onClick = {
                    scope.launch { container.settingsStore.updateReaderPrefs { it.copy(mode = ReaderMode.Vertical) } }
                }, label = { Text(stringResource(R.string.reader_mode_vertical)) })
                FilterChip(selected = reader.mode == ReaderMode.Paged, onClick = {
                    scope.launch { container.settingsStore.updateReaderPrefs { it.copy(mode = ReaderMode.Paged) } }
                }, label = { Text(stringResource(R.string.reader_mode_paged)) })
            }
            Text(stringResource(R.string.reader_fit), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = reader.fit == ReaderFit.Width, onClick = {
                    scope.launch { container.settingsStore.updateReaderPrefs { it.copy(fit = ReaderFit.Width) } }
                }, label = { Text(stringResource(R.string.reader_fit_width)) })
                FilterChip(selected = reader.fit == ReaderFit.Height, onClick = {
                    scope.launch { container.settingsStore.updateReaderPrefs { it.copy(fit = ReaderFit.Height) } }
                }, label = { Text(stringResource(R.string.reader_fit_height)) })
            }
            Text(stringResource(R.string.reader_quality), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = reader.quality == ImageQuality.Full, onClick = {
                    scope.launch { container.settingsStore.updateReaderPrefs { it.copy(quality = ImageQuality.Full) } }
                }, label = { Text(stringResource(R.string.reader_quality_full)) })
                FilterChip(selected = reader.quality == ImageQuality.Saver, onClick = {
                    scope.launch { container.settingsStore.updateReaderPrefs { it.copy(quality = ImageQuality.Saver) } }
                }, label = { Text(stringResource(R.string.reader_quality_saver)) })
            }
            Text(stringResource(R.string.reader_theme), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ReaderTheme.Dark to R.string.reader_theme_dark, ReaderTheme.Light to R.string.reader_theme_light, ReaderTheme.Sepia to R.string.reader_theme_sepia).forEach { (th, label) ->
                    FilterChip(selected = reader.theme == th, onClick = {
                        scope.launch { container.settingsStore.updateReaderPrefs { it.copy(theme = th) } }
                    }, label = { Text(stringResource(label)) })
                }
            }
        }
    }
}

@Composable
private fun DensityChip(value: AppDensity, label: Int, current: AppDensity, onSelect: (AppDensity) -> Unit) {
    FilterChip(selected = current == value, onClick = { onSelect(value) }, label = { Text(stringResource(label)) })
}

private fun presetSwatch(preset: AppThemePreset): Pair<Color, Color> = when (preset) {
    AppThemePreset.Tinta -> Color(0xFF0F1115) to Color(0xFFE8543E)
    AppThemePreset.Sumi -> Color(0xFF121212) to Color(0xFFD4AF37)
    AppThemePreset.Sakura -> Color(0xFFFFF7F8) to Color(0xFFE8547A)
    AppThemePreset.Midnight -> Color(0xFF0B0F1A) to Color(0xFF5B7CFA)
    AppThemePreset.Forest -> Color(0xFF0E1512) to Color(0xFF4FCB8E)
    AppThemePreset.Paper -> Color(0xFFF7F4EC) to Color(0xFFB05A2E)
    AppThemePreset.Neon -> Color(0xFF08080D) to Color(0xFFFF3D8A)
    AppThemePreset.Ocean -> Color(0xFF081319) to Color(0xFF37C9C1)
    AppThemePreset.Obsidiana -> Color(0xFF000000) to Color(0xFFF5F5F5)
    AppThemePreset.Vino -> Color(0xFF150A0D) to Color(0xFFD6455E)
    AppThemePreset.Lyria -> Color(0xFF0B0709) to Color(0xFFE5173F)
}
