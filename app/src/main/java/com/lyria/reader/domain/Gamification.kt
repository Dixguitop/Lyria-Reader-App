package com.lyria.reader.domain

/** Paridad con LyriaWeb/constants/gamification.js y servidor. */
object Gamification {
    private const val MAX_LEVEL = 50

    private val thresholds: IntArray = IntArray(MAX_LEVEL + 1).also { t ->
        t[0] = 0
        for (i in 1..MAX_LEVEL) t[i] = t[i - 1] + 40 + i * 18
    }

    fun levelFromXp(xp: Int): Int {
        var lv = 1
        for (i in 1 until thresholds.size) {
            if (xp >= thresholds[i]) lv = i + 1 else break
        }
        return lv.coerceAtMost(MAX_LEVEL)
    }

    data class XpProgress(val level: Int, val into: Int, val need: Int, val pct: Float)

    fun xpProgress(xp: Int): XpProgress {
        val level = levelFromXp(xp).coerceAtMost(MAX_LEVEL)
        if (level >= MAX_LEVEL) {
            val last = thresholds[MAX_LEVEL]
            return XpProgress(MAX_LEVEL, xp - last, 0, 1f)
        }
        val cur = thresholds[level - 1]
        val next = thresholds[level]
        val into = (xp - cur).coerceAtLeast(0)
        val need = (next - cur).coerceAtLeast(1)
        return XpProgress(level, into, need, into.toFloat() / need)
    }

    data class Rank(val id: String, val label: String)

    private val ranks = listOf(
        1 to Rank("novato", "Novato"),
        5 to Rank("lector", "Lector"),
        10 to Rank("asiduo", "Lector asiduo"),
        15 to Rank("veterano", "Veterano"),
        20 to Rank("erudito", "Erudito"),
        30 to Rank("leyenda", "Leyenda"),
        40 to Rank("mitico", "Mítico"),
        50 to Rank("inmortal", "Inmortal"),
    )

    fun rankForLevel(level: Int): Rank {
        var current = ranks.first().second
        for ((min, rank) in ranks) {
            if (level >= min) current = rank else break
        }
        return current
    }
}
