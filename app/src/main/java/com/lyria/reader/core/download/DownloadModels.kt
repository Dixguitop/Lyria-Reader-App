package com.lyria.reader.core.download

enum class DownloadState {
    QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED;

    companion object {
        fun parse(name: String?): DownloadState = entries.firstOrNull { it.name == name } ?: FAILED
    }
}

/** Progreso en vivo (no se guarda en Room: cambia varias veces por segundo). */
data class LiveProgress(
    /** Bytes completados + los de las páginas en curso. */
    val bytes: Long = 0,
    val bytesPerSec: Long = 0,
    /** Tamaño total estimado (media por página × páginas). null hasta tener al menos una página completa. */
    val estTotalBytes: Long? = null,
    val etaSeconds: Long? = null,
    val donePages: Int = 0,
    val totalPages: Int = 0,
)

/** Clave estable de un capítulo dentro de mapas en memoria. */
fun chapterKey(mangaId: String, chapterId: String) = "$mangaId|$chapterId"

/** Motivos por los que no se puede descargar ahora. */
enum class FolderProblem { NoFolder, PermissionLost, Unavailable }

sealed interface FolderStatus {
    data class Ready(val treeUri: String, val displayName: String) : FolderStatus
    data class Problem(val problem: FolderProblem) : FolderStatus
}

sealed interface EnqueueResult {
    data class Queued(val queued: Int, val alreadyDownloaded: Int, val alreadyQueued: Int) : EnqueueResult
    data class FolderNotReady(val problem: FolderProblem) : EnqueueResult
}
