package com.lyria.reader.core.download

import java.util.Locale

/** Formatos de tamaño, velocidad y tiempo para el Centro de descargas y las notificaciones. */
object Formatters {
    fun bytes(b: Long): String = when {
        b < 1024 -> "$b B"
        b < 1024L * 1024 -> String.format(Locale.US, "%.0f KB", b / 1024.0)
        b < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024))
        else -> String.format(Locale.US, "%.2f GB", b / (1024.0 * 1024 * 1024))
    }

    fun speed(bytesPerSec: Long): String = bytes(bytesPerSec) + "/s"

    /** "45 s", "3 min 20 s", "1 h 05 min". */
    fun eta(seconds: Long): String = when {
        seconds < 60 -> "$seconds s"
        seconds < 3600 -> "${seconds / 60} min ${seconds % 60} s"
        else -> "${seconds / 3600} h ${String.format(Locale.US, "%02d", (seconds % 3600) / 60)} min"
    }
}
