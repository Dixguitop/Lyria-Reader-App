package com.lyria.reader.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lyria.reader.R
import com.lyria.reader.core.datastore.ImageQuality
import com.lyria.reader.core.datastore.ReaderMode
import com.lyria.reader.core.datastore.ReaderPrefs
import com.lyria.reader.core.datastore.ReaderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    prefs: ReaderPrefs,
    isNovel: Boolean,
    onChange: ((ReaderPrefs) -> ReaderPrefs) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.reader_settings), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)

            // Los ajustes que no aplican al tipo de contenido no se muestran (no hay controles que no hagan nada).
            if (!isNovel) {
                Group(R.string.reader_mode) {
                    Chip(prefs.mode == ReaderMode.Vertical, R.string.reader_mode_vertical) { onChange { it.copy(mode = ReaderMode.Vertical) } }
                    Chip(prefs.mode == ReaderMode.Paged, R.string.reader_mode_paged) { onChange { it.copy(mode = ReaderMode.Paged) } }
                }
                if (prefs.mode == ReaderMode.Paged) {
                    Group(R.string.reader_direction) {
                        Chip(!prefs.rtl, R.string.reader_ltr) { onChange { it.copy(rtl = false) } }
                        Chip(prefs.rtl, R.string.reader_rtl) { onChange { it.copy(rtl = true) } }
                    }
                }
                Group(R.string.reader_quality) {
                    Chip(prefs.quality == ImageQuality.Full, R.string.reader_quality_full) { onChange { it.copy(quality = ImageQuality.Full) } }
                    Chip(prefs.quality == ImageQuality.Saver, R.string.reader_quality_saver) { onChange { it.copy(quality = ImageQuality.Saver) } }
                }
            } else {
                Text(stringResource(R.string.reader_font_size, prefs.novelFontSp), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = prefs.novelFontSp.toFloat(),
                    onValueChange = { v -> onChange { it.copy(novelFontSp = v.toInt()) } },
                    valueRange = ReaderPrefs.FONT_MIN.toFloat()..ReaderPrefs.FONT_MAX.toFloat(),
                    steps = (ReaderPrefs.FONT_MAX - ReaderPrefs.FONT_MIN) / 2 - 1,
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.reader_serif))
                    Switch(checked = prefs.novelSerif, onCheckedChange = { v -> onChange { it.copy(novelSerif = v) } })
                }
            }
            Group(R.string.reader_theme) {
                Chip(prefs.theme == ReaderTheme.Dark, R.string.reader_theme_dark) { onChange { it.copy(theme = ReaderTheme.Dark) } }
                Chip(prefs.theme == ReaderTheme.Light, R.string.reader_theme_light) { onChange { it.copy(theme = ReaderTheme.Light) } }
                Chip(prefs.theme == ReaderTheme.Sepia, R.string.reader_theme_sepia) { onChange { it.copy(theme = ReaderTheme.Sepia) } }
            }
        }
    }
}

@Composable
private fun Group(@StringRes title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun Chip(selected: Boolean, @StringRes label: Int, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(stringResource(label)) })
}
