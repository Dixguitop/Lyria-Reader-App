package com.lyria.reader.core.download

import java.util.Locale

/** Nombres de carpetas y archivos seguros para cualquier sistema de archivos (SAF, FAT, exFAT, ext4). Lógica pura. */
object FileNaming {
    private const val MAX_NAME = 60
    private val FORBIDDEN = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F\\u007F]")
    private val SPACES = Regex("\\s+")
    private val RESERVED = setOf(
        "con", "prn", "aux", "nul", "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
        "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9",
    )

    /** Quita caracteres no permitidos, colapsa espacios, recorta puntos/espacios de los extremos y limita la longitud. */
    fun sanitize(raw: String, fallback: String = "Sin titulo"): String {
        var s = FORBIDDEN.replace(raw, " ")
        s = SPACES.replace(s, " ").trim().trim('.', ' ')
        if (s.length > MAX_NAME) s = s.take(MAX_NAME).trim().trim('.', ' ')
        if (s.isEmpty()) return fallback
        if (s.lowercase(Locale.ROOT) in RESERVED) s = "_$s"
        return s
    }

    /** Sufijo corto y estable derivado del id de la obra, para desambiguar títulos iguales. */
    fun idSuffix(mangaId: String): String {
        val clean = mangaId.filter { it.isLetterOrDigit() }
        return clean.takeLast(6).ifEmpty { Integer.toHexString(mangaId.hashCode()) }
    }

    fun workDirName(title: String, mangaId: String, collides: Boolean): String {
        val base = sanitize(title)
        return if (collides) "$base [${idSuffix(mangaId)}]" else base
    }

    /**
     * "Capítulo 012", "Capítulo 012.5". Los números se rellenan a 3 cifras en la parte entera para que el orden
     * alfabético de la carpeta coincida con el de lectura. Si el identificador no es numérico, se usa saneado.
     */
    fun chapterDirName(number: String): String {
        val n = number.trim().replace(',', '.')
        val numeric = Regex("^(\\d{1,6})(?:\\.(\\d{1,3}))?$").matchEntire(n)
        val label = if (numeric != null) {
            val whole = numeric.groupValues[1].padStart(3, '0')
            val frac = numeric.groupValues[2]
            if (frac.isEmpty()) whole else "$whole.$frac"
        } else sanitize(n, fallback = "extra")
        return "Capítulo $label"
    }

    /** Variante cuando dos capítulos distintos darían la misma carpeta (mismo número en idiomas/grupos distintos). */
    fun disambiguate(dirName: String, chapterId: String): String = "$dirName [${idSuffix(chapterId)}]"

    /** "001.jpg". El ancho se adapta al total (mínimo 3). */
    fun pageName(index: Int, total: Int, extension: String): String {
        val width = maxOf(3, total.toString().length)
        return (index + 1).toString().padStart(width, '0') + "." + extension
    }

    /** Extensión y MIME a partir de la cabecera Content-Type (o la URL como respaldo). */
    fun imageTypeFor(contentType: String?, url: String): Pair<String, String> {
        val ct = contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        when (ct) {
            "image/jpeg", "image/jpg" -> return "jpg" to "image/jpeg"
            "image/png" -> return "png" to "image/png"
            "image/webp" -> return "webp" to "image/webp"
            "image/gif" -> return "gif" to "image/gif"
            "image/avif" -> return "avif" to "image/avif"
        }
        val path = url.substringBefore('?').lowercase(Locale.ROOT)
        return when {
            path.endsWith(".png") -> "png" to "image/png"
            path.endsWith(".webp") -> "webp" to "image/webp"
            path.endsWith(".gif") -> "gif" to "image/gif"
            path.endsWith(".avif") -> "avif" to "image/avif"
            else -> "jpg" to "image/jpeg"
        }
    }
}
