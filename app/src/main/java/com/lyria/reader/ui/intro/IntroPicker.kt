package com.lyria.reader.ui.intro

import kotlin.random.Random

/** Lógica pura de selección (sin Android) para poder probarla. */
object IntroPicker {
    /**
     * Elige un índice al azar evitando repetir [last] cuando hay más de una imagen.
     * Devuelve null si no hay imágenes. Con una sola imagen devuelve 0 sin error.
     */
    fun pickIndex(size: Int, last: Int?, random: Random): Int? {
        if (size <= 0) return null
        if (size == 1) return 0
        val candidates = (0 until size).filter { it != last }
        return candidates[random.nextInt(candidates.size)]
    }

    /** Desde [start], recorre el conjunto (circular) y devuelve el primer índice válido, o null si ninguno lo es. */
    fun firstValid(size: Int, start: Int, isValid: (Int) -> Boolean): Int? {
        if (size <= 0) return null
        for (k in 0 until size) {
            val i = (start + k) % size
            if (isValid(i)) return i
        }
        return null
    }
}
