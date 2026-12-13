package com.lyria.reader.core.datastore

enum class ReaderMode { Vertical, Paged }
enum class ReaderTheme { Dark, Light, Sepia }
enum class ImageQuality { Full, Saver }

/** Ajustes del lector (equivalentes a los de la web: modo, dirección, calidad, tema, fuente de novelas). */
data class ReaderPrefs(
    val mode: ReaderMode = ReaderMode.Vertical,
    /** Solo modo página: pasar de derecha a izquierda. */
    val rtl: Boolean = false,
    val quality: ImageQuality = ImageQuality.Full,
    val theme: ReaderTheme = ReaderTheme.Dark,
    val novelFontSp: Int = 18,
    val novelSerif: Boolean = true,
) {
    companion object {
        const val FONT_MIN = 14
        const val FONT_MAX = 28
    }
}
