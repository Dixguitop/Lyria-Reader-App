package com.lyria.reader.core.common

/** Compara versiones tipo "1.2.10" numéricamente (no como texto). Ignora sufijos como "-debug". */
object VersionComparator {
    fun parse(version: String): List<Int> =
        version.trim().removePrefix("v").substringBefore('-').substringBefore('+')
            .split('.')
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

    fun compare(a: String, b: String): Int {
        val pa = parse(a)
        val pb = parse(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val c = (pa.getOrElse(i) { 0 }).compareTo(pb.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    fun isOlder(installed: String, other: String) = compare(installed, other) < 0
}
