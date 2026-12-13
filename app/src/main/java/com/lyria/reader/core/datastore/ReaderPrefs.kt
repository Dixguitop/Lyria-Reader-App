package com.lyria.reader.core.datastore

enum class ReaderMode { Vertical, Paged }
enum class ReaderTheme { Dark, Light, Sepia }
enum class ImageQuality { Full, Saver }
enum class ReaderFit { Width, Height }

/**
 * Ajustes del lector — paridad con la web:
 * mode, direction (rtl), fit, quality, theme, zoom, auto-scroll, velocidad, novel font.
 */
data class ReaderPrefs(
    val mode: ReaderMode = ReaderMode.Vertical,
    /** Solo modo página: pasar de derecha a izquierda. */
    val rtl: Boolean = false,
    val fit: ReaderFit = ReaderFit.Width,
    val quality: ImageQuality = ImageQuality.Full,
    val theme: ReaderTheme = ReaderTheme.Dark,
    /** 0.5 … 2.5 (web). */
    val zoom: Float = 1f,
    val autoScroll: Boolean = false,
    /** 1…100 como en la web (aprox. px/s derivados). */
    val scrollSpeed: Int = 30,
    val keepScreenOn: Boolean = false,
    val immersive: Boolean = false,
    val novelFontSp: Int = 18,
    val novelSerif: Boolean = true,
) {
    companion object {
        const val FONT_MIN = 14
        const val FONT_MAX = 28
        const val ZOOM_MIN = 0.5f
        const val ZOOM_MAX = 2.5f
        const val SPEED_MIN = 1
        const val SPEED_MAX = 100
    }
}

/** Apariencia global de la app (personalización). */
enum class AppThemePreset(val id: String, val label: String) {
    Tinta("tinta", "Tinta"),
    Sumi("sumi", "Sumi-e"),
    Sakura("sakura", "Sakura"),
    Midnight("midnight", "Medianoche"),
    Forest("forest", "Bosque"),
    Paper("paper", "Papel"),
    Neon("neon", "Neo Tokio"),
    Ocean("ocean", "Océano"),
    Obsidiana("obsidiana", "Obsidiana"),
    Vino("vino", "Vino"),
    Lyria("lyria", "Lyria"),
}

enum class AppDensity { Compact, Comfortable, Spacious }

enum class AppFont(val label: String) { Poppins("Poppins"), Lora("Lora"), System("Sistema") }

enum class AppAccent(val label: String, val argb: Long?) {
    Theme("Del tema", null), Carmesi("Carmesí", 0xFFD90429), Rosa("Rosa", 0xFFFF2E78),
    Violeta("Violeta", 0xFF9D4EDD), Ambar("Ámbar", 0xFFD97706)
}

enum class AppCorners(val label: String, val dp: Int) { Rectas("Rectas", 4), Suaves("Suaves", 16), Redondas("Redondas", 26) }

data class AppAppearance(
    val preset: AppThemePreset = AppThemePreset.Lyria,
    val amoled: Boolean = false,
    val density: AppDensity = AppDensity.Comfortable,
    val font: AppFont = AppFont.Poppins,
    val accent: AppAccent = AppAccent.Theme,
    val corners: AppCorners = AppCorners.Suaves,
)
