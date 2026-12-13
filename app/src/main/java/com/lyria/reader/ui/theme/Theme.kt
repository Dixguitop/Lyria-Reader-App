package com.lyria.reader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LyriaRed = Color(0xFFE5173F)
val LyriaRedDark = Color(0xFF8E0F28)
val LyriaBlack = Color(0xFF0B0709)
val LyriaSurface = Color(0xFF150D10)
val LyriaSurfaceHigh = Color(0xFF241519)
val LyriaOnDark = Color(0xFFF5E9EC)

private val Scheme = darkColorScheme(
    primary = LyriaRed,
    onPrimary = Color.White,
    primaryContainer = LyriaRedDark,
    onPrimaryContainer = LyriaOnDark,
    secondary = Color(0xFFFF7A93),
    background = LyriaBlack,
    onBackground = LyriaOnDark,
    surface = LyriaSurface,
    onSurface = LyriaOnDark,
    surfaceVariant = LyriaSurfaceHigh,
    onSurfaceVariant = Color(0xFFD1B8BE),
    error = Color(0xFFFF6B6B),
)

@Composable
fun LyriaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
