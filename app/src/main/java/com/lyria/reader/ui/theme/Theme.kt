package com.lyria.reader.ui.theme

import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.lyria.reader.core.datastore.AppFont
import com.lyria.reader.R
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.lyria.reader.core.datastore.AppDensity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.lyria.reader.core.datastore.AppAppearance
import com.lyria.reader.core.datastore.AppThemePreset

val LyriaRed = Color(0xFFF00032)
val LyriaRedDark = Color(0xFF9C001F)
val LyriaBlack = Color(0xFF0B0709)
val LyriaSurface = Color(0xFF150D10)
val LyriaSurfaceHigh = Color(0xFF241519)
val LyriaOnDark = Color(0xFFF5E9EC)

private data class Palette(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val accent: Color,
    val text: Color,
    val muted: Color,
    val dark: Boolean,
)

private fun paletteFor(preset: AppThemePreset, amoled: Boolean): Palette {
    val base = when (preset) {
        AppThemePreset.Tinta -> Palette(Color(0xFF0F1115), Color(0xFF171A21), Color(0xFF1F232D), Color(0xFFE8543E), Color(0xFFECEAE6), Color(0xFF8B90A0), true)
        AppThemePreset.Sumi -> Palette(Color(0xFF121212), Color(0xFF1B1B1B), Color(0xFF242424), Color(0xFFD4AF37), Color(0xFFEDEDED), Color(0xFF8F8F8F), true)
        AppThemePreset.Sakura -> Palette(Color(0xFFFFF7F8), Color(0xFFFFFFFF), Color(0xFFFDEEF0), Color(0xFFE8547A), Color(0xFF2A1E22), Color(0xFF8A7075), false)
        AppThemePreset.Midnight -> Palette(Color(0xFF0B0F1A), Color(0xFF121729), Color(0xFF1A2038), Color(0xFF5B7CFA), Color(0xFFE7E9F5), Color(0xFF8188A8), true)
        AppThemePreset.Forest -> Palette(Color(0xFF0E1512), Color(0xFF151F1A), Color(0xFF1C2A23), Color(0xFF4FCB8E), Color(0xFFE4EEE8), Color(0xFF7E9689), true)
        AppThemePreset.Paper -> Palette(Color(0xFFF7F4EC), Color(0xFFFFFFFF), Color(0xFFEFEBDD), Color(0xFFB05A2E), Color(0xFF2B2620), Color(0xFF847A69), false)
        AppThemePreset.Neon -> Palette(Color(0xFF08080D), Color(0xFF121017), Color(0xFF1B1822), Color(0xFFFF3D8A), Color(0xFFF2EEFB), Color(0xFF8B85A0), true)
        AppThemePreset.Ocean -> Palette(Color(0xFF081319), Color(0xFF0E1E26), Color(0xFF132A34), Color(0xFF37C9C1), Color(0xFFE4F4F3), Color(0xFF7CA0A2), true)
        AppThemePreset.Obsidiana -> Palette(Color(0xFF000000), Color(0xFF0A0A0A), Color(0xFF141414), Color(0xFFF5F5F5), Color(0xFFF2F2F2), Color(0xFF7A7A7A), true)
        AppThemePreset.Vino -> Palette(Color(0xFF150A0D), Color(0xFF1E0F13), Color(0xFF28141A), Color(0xFFD6455E), Color(0xFFF1E4E6), Color(0xFF9C7E83), true)
        AppThemePreset.Lyria -> Palette(LyriaBlack, LyriaSurface, LyriaSurfaceHigh, LyriaRed, LyriaOnDark, Color(0xFFD1B8BE), true)
    }
    return if (amoled && base.dark) base.copy(bg = Color.Black, surface = Color(0xFF0A0A0A), surface2 = Color(0xFF141414)) else base
}

private fun typographyFor(font: AppFont): Typography {
    val family = when (font) {
        AppFont.Poppins -> FontFamily(
            Font(R.font.poppins_regular),
            Font(R.font.poppins_medium, FontWeight.Medium),
            Font(R.font.poppins_bold, FontWeight.Bold),
        )
        AppFont.Lora -> FontFamily(Font(R.font.lora))
        AppFont.System -> FontFamily.Default
    }
    fun TextStyle.f() = copy(fontFamily = family)
    val t = Typography()
    return Typography(
        t.displayLarge.f(), t.displayMedium.f(), t.displaySmall.f(),
        t.headlineLarge.f(), t.headlineMedium.f(), t.headlineSmall.f(),
        t.titleLarge.f(), t.titleMedium.f(), t.titleSmall.f(),
        t.bodyLarge.f(), t.bodyMedium.f(), t.bodySmall.f(),
        t.labelLarge.f(), t.labelMedium.f(), t.labelSmall.f(),
    )
}

@Composable
fun LyriaTheme(appearance: AppAppearance = AppAppearance(), content: @Composable () -> Unit) {
    val p = paletteFor(appearance.preset, appearance.amoled)
    val scheme = if (p.dark) {
        darkColorScheme(
            primary = p.accent,
            onPrimary = Color.White,
            primaryContainer = p.accent.copy(alpha = 0.35f),
            onPrimaryContainer = p.text,
            secondary = p.accent.copy(alpha = 0.85f),
            background = p.bg,
            onBackground = p.text,
            surface = p.surface,
            onSurface = p.text,
            surfaceVariant = p.surface2,
            onSurfaceVariant = p.muted,
            // Contenedores de superficie: la NavigationBar y chips los usan; sin esto no siguen el preset.
            surfaceContainerLowest = p.bg,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surface2,
            surfaceContainerHighest = p.surface2,
            outline = p.muted.copy(alpha = 0.45f),
            outlineVariant = p.muted.copy(alpha = 0.25f),
            error = Color(0xFFFF6B6B),
        )
    } else {
        lightColorScheme(
            primary = p.accent,
            onPrimary = Color.White,
            primaryContainer = p.accent.copy(alpha = 0.2f),
            onPrimaryContainer = p.text,
            secondary = p.accent,
            background = p.bg,
            onBackground = p.text,
            surface = p.surface,
            onSurface = p.text,
            surfaceVariant = p.surface2,
            onSurfaceVariant = p.muted,
            surfaceContainerLowest = p.bg,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surface2,
            surfaceContainerHighest = p.surface2,
            outline = p.muted.copy(alpha = 0.4f),
            outlineVariant = p.muted.copy(alpha = 0.22f),
            error = Color(0xFFB00020),
        )
    }
    // La densidad escala todos los dp/sp: espaciados, tarjetas, listas y texto.
    val base = LocalDensity.current
    val factor = when (appearance.density) {
        AppDensity.Compact -> 0.86f
        AppDensity.Comfortable -> 1f
        AppDensity.Spacious -> 1.12f
    }
    CompositionLocalProvider(LocalDensity provides Density(base.density * factor, base.fontScale)) {
        val tinted = appearance.accent.argb?.let {
            val c = Color(it)
            scheme.copy(primary = c, secondary = c, primaryContainer = c.copy(alpha = 0.3f))
        } ?: scheme
        val r = appearance.corners.dp
        val shapes = Shapes(
            extraSmall = RoundedCornerShape((r / 2).dp), small = RoundedCornerShape((r * 3 / 4).dp),
            medium = RoundedCornerShape(r.dp), large = RoundedCornerShape(r.dp), extraLarge = RoundedCornerShape((r + 4).dp),
        )
        MaterialTheme(colorScheme = tinted, shapes = shapes, typography = typographyFor(appearance.font), content = content)
    }
}
