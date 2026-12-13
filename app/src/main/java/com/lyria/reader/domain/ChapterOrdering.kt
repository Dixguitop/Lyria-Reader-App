package com.lyria.reader.domain

/** Port de `filterChaptersByLang("all")` + `sortChapters(desc)` de la web (utils/chapters.js). */
object ChapterOrdering {
    private val LANG_PRIORITY = mapOf("es" to 0, "es-la" to 1, "en" to 2)

    fun numeric(number: String): Double = number.replace(',', '.').toDoubleOrNull() ?: 0.0

    /** Una entrada por (número, título), prefiriendo es > es-la > en > otros; ordenadas de mayor a menor número. */
    fun forDisplay(chapters: List<Chapter>): List<Chapter> {
        val best = LinkedHashMap<String, Chapter>()
        for (c in chapters) {
            val key = c.number + "|" + c.title
            val prev = best[key]
            if (prev == null || priority(c.lang) < priority(prev.lang)) best[key] = c
        }
        return best.values.sortedByDescending { numeric(it.number) }
    }

    private fun priority(lang: String) = LANG_PRIORITY[lang] ?: 9
}
