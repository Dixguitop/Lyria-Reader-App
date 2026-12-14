package com.lyria.reader.core.download

/**
 * Velocidad y tiempo restante a partir de muestras (tiempo, bytes acumulados) sobre una ventana deslizante.
 * Lógica pura: el reloj se pasa como parámetro para poder probarla.
 */
class TransferMeter(private val windowMs: Long = 4_000L) {
    private val times = ArrayDeque<Long>()
    private val totals = ArrayDeque<Long>()

    @Synchronized
    fun sample(nowMs: Long, cumulativeBytes: Long) {
        times.addLast(nowMs)
        totals.addLast(cumulativeBytes)
        while (times.size > 2 && nowMs - times.first() > windowMs) {
            times.removeFirst()
            totals.removeFirst()
        }
    }

    /** Bytes por segundo en la ventana; 0 si aún no hay datos suficientes. */
    @Synchronized
    fun bytesPerSecond(): Long {
        if (times.size < 2) return 0
        val dt = times.last() - times.first()
        if (dt <= 0) return 0
        val db = totals.last() - totals.first()
        return if (db <= 0) 0 else db * 1000 / dt
    }

    @Synchronized
    fun reset() {
        times.clear()
        totals.clear()
    }

    companion object {
        /** Segundos restantes, o null si no se puede calcular (sin velocidad o sin tamaño estimado). */
        fun etaSeconds(remainingBytes: Long, bytesPerSec: Long): Long? =
            if (remainingBytes <= 0 || bytesPerSec <= 0) null else (remainingBytes + bytesPerSec - 1) / bytesPerSec

        /** Tamaño total estimado = media de bytes por página completada × páginas totales. */
        fun estimateTotal(completedBytes: Long, completedPages: Int, totalPages: Int): Long? =
            if (completedPages <= 0 || totalPages <= 0 || completedBytes <= 0) null
            else completedBytes / completedPages * totalPages
    }
}
