package com.lyria.reader.core.download

import com.lyria.reader.R
import android.content.Context
import com.lyria.reader.core.database.DownloadChapterEntity
import com.lyria.reader.core.database.DownloadDao
import com.lyria.reader.core.database.DownloadedWorkEntity
import com.lyria.reader.core.database.OfflineWorkRow
import com.lyria.reader.core.network.AssetUrls
import com.lyria.reader.core.network.NetworkFactory
import com.lyria.reader.domain.Chapter
import com.lyria.reader.domain.ChapterOrdering
import com.lyria.reader.domain.Work
import com.lyria.reader.core.database.DownloadPageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** Lo que pinta la UI de una descarga (fila de Room + progreso en vivo + portada). */
data class DownloadItem(
    val mangaId: String,
    val chapterId: String,
    val workTitle: String,
    val chapterNumber: String,
    val chapterTitle: String,
    /** Portada local si existe; si no, la remota. */
    val cover: String?,
    val state: DownloadState,
    val totalPages: Int,
    val donePages: Int,
    val bytes: Long,
    val isNovel: Boolean,
    val error: String?,
    val live: LiveProgress?,
) {
    val key get() = chapterKey(mangaId, chapterId)
    val percent: Int get() = live?.percent() ?: when {
        state == DownloadState.COMPLETED -> 100
        totalPages > 0 -> donePages * 100 / totalPages
        else -> 0
    }
}

sealed interface LocalContent {
    data object NotDownloaded : LocalContent
    /** Archivos que ya no están (el usuario los borró o cambió el almacenamiento). */
    data object Broken : LocalContent
    data class Images(val pages: List<String>) : LocalContent
    data class Novel(val paragraphs: List<String>) : LocalContent
}

class DownloadRepository(
    private val context: Context,
    private val dao: DownloadDao,
    private val engine: DownloadEngine,
    private val scheduler: DownloadScheduler,
    private val folder: DownloadFolder,
    private val storage: DocStorage,
) {
    // ───────────────────────── Observación ─────────────────────────

    private fun toItems(rows: List<DownloadChapterEntity>, live: Map<String, LiveProgress>, works: List<DownloadedWorkEntity>): List<DownloadItem> {
        val covers = works.associate { it.mangaId to it.coverUri }
        return rows.map { r ->
            val key = chapterKey(r.mangaId, r.chapterId)
            DownloadItem(
                mangaId = r.mangaId, chapterId = r.chapterId, workTitle = r.workTitle,
                chapterNumber = r.chapterNumber, chapterTitle = r.chapterTitle,
                cover = covers[r.mangaId] ?: AssetUrls.resolve(r.coverRaw),
                state = DownloadState.parse(r.state), totalPages = r.totalPages, donePages = r.donePages,
                bytes = r.bytes, isNovel = r.isNovel, error = r.error,
                live = if (r.state == DownloadState.DOWNLOADING.name) live[key] else null,
            )
        }
    }

    /** Todas las tareas visibles del Centro de descargas. */
    val items: Flow<List<DownloadItem>> =
        combine(dao.observeTasks(), engine.live, dao.observeWorks()) { rows, live, works -> toItems(rows, live, works) }

    /** Estado de los capítulos de una obra, por id de capítulo (incluye completadas ocultas del historial). */
    fun chapterItems(mangaId: String): Flow<Map<String, DownloadItem>> =
        combine(dao.observeChaptersOf(mangaId), engine.live, dao.observeWorks()) { rows, live, works ->
            toItems(rows, live, works).associateBy { it.chapterId }
        }

    val offlineLibrary: Flow<List<OfflineWorkRow>> = dao.observeOfflineLibrary()
    val totalBytes: Flow<Long> = dao.observeTotalBytes()
    val pendingCount: Flow<Int> = dao.observePendingCount()

    suspend fun folderStatus(): FolderStatus = folder.status()

    // ───────────────────────── Encolar ─────────────────────────

    /** Encola [chapters] de [work] (en orden ascendente de número). No duplica lo ya descargado ni lo ya encolado. */
    suspend fun enqueue(work: Work, chapters: List<Chapter>): EnqueueResult {
        val status = folder.status()
        if (status !is FolderStatus.Ready) return EnqueueResult.FolderNotReady((status as FolderStatus.Problem).problem)
        val root = status.treeUri
        val nowMs = System.currentTimeMillis()

        val prev = dao.work(work.id)
        dao.upsertWork(
            DownloadedWorkEntity(
                mangaId = work.id, title = work.title, coverRaw = work.coverRaw ?: prev?.coverRaw, coverUri = prev?.coverUri,
                synopsis = work.synopsis, status = work.status, author = work.author, artist = work.artist,
                tags = work.tags.joinToString("\n"), origin = work.origin, year = work.year,
                demographic = work.demographic, lastChapter = work.lastChapter, updatedAt = nowMs,
            ),
        )

        val workDirName = dao.existingWorkDirName(work.id, root) ?: run {
            val plain = FileNaming.workDirName(work.title, work.id, collides = false)
            val owner = dao.ownerOfWorkDir(plain, root)
            if (owner != null && owner != work.id) FileNaming.workDirName(work.title, work.id, collides = true) else plain
        }

        val existing = dao.chaptersOf(work.id).associateBy { it.chapterId }.toMutableMap()
        val usedDirs = existing.values.mapTo(HashSet()) { it.chapterDirName }
        var queued = 0; var done = 0; var already = 0
        val ordered = chapters.sortedBy { ChapterOrdering.numeric(it.number) }
        ordered.forEachIndexed { i, c ->
            val cur = existing[c.id]
            when (cur?.state?.let { DownloadState.parse(it) }) {
                DownloadState.COMPLETED -> done++
                DownloadState.QUEUED, DownloadState.DOWNLOADING -> already++
                DownloadState.PAUSED, DownloadState.FAILED -> {
                    dao.upsertChapter(cur!!.copy(state = DownloadState.QUEUED.name, error = null, visible = true, sortKey = nowMs * 1000 + i, updatedAt = nowMs))
                    queued++
                }
                null -> {
                    var dir = FileNaming.chapterDirName(c.number)
                    if (dir in usedDirs) dir = FileNaming.disambiguate(dir, c.id)
                    usedDirs += dir
                    dao.upsertChapter(
                        DownloadChapterEntity(
                            mangaId = work.id, chapterId = c.id, chapterNumber = c.number, chapterTitle = c.title,
                            lang = c.lang, groupName = c.group, publishAt = c.publishAt, workTitle = work.title,
                            coverRaw = work.coverRaw, state = DownloadState.QUEUED.name, isNovel = false,
                            totalPages = 0, donePages = 0, bytes = 0, rootUri = root, workDirName = workDirName,
                            chapterDirName = dir, workDirUri = null, dirUri = null, error = null, visible = true,
                            sortKey = nowMs * 1000 + i, createdAt = nowMs, updatedAt = nowMs,
                        ),
                    )
                    queued++
                }
            }
        }
        if (queued > 0) scheduler.ensureRunning()
        return EnqueueResult.Queued(queued, done, already)
    }

    // ───────────────────────── Controles por capítulo ─────────────────────────

    suspend fun pause(m: String, c: String) {
        if (engine.requestStop(chapterKey(m, c), StopMode.PAUSE)) return
        val row = dao.chapter(m, c) ?: return
        if (row.state == DownloadState.QUEUED.name || row.state == DownloadState.DOWNLOADING.name) {
            dao.setState(m, c, DownloadState.PAUSED.name, null, System.currentTimeMillis())
        }
    }

    /** Reanudar una pausada o reintentar una fallida: vuelve a la cola; lo ya descargado se conserva. */
    suspend fun resume(m: String, c: String) {
        val row = dao.chapter(m, c) ?: return
        if (row.state != DownloadState.PAUSED.name && row.state != DownloadState.FAILED.name) return
        dao.setState(m, c, DownloadState.QUEUED.name, null, System.currentTimeMillis())
        scheduler.ensureRunning()
    }

    /** Cancela una tarea no terminada y limpia sus archivos parciales. NO se usa para contenido ya descargado. */
    suspend fun cancel(m: String, c: String) {
        if (engine.requestStop(chapterKey(m, c), StopMode.CANCEL)) return
        val row = dao.chapter(m, c) ?: return
        if (row.state != DownloadState.COMPLETED.name) engine.discard(m, c)
    }

    /** Elimina contenido descargado (archivos incluidos). */
    suspend fun delete(m: String, c: String) {
        engine.requestStop(chapterKey(m, c), StopMode.CANCEL)
        engine.discard(m, c)
    }

    suspend fun deleteWork(m: String) {
        for (r in dao.chaptersOf(m)) {
            engine.requestStop(chapterKey(m, r.chapterId), StopMode.CANCEL)
            engine.discard(m, r.chapterId)
        }
        dao.deleteWork(m)
    }

    // ───────────────────────── Controles globales ─────────────────────────

    suspend fun pauseAll() {
        for (r in dao.inStates(listOf(DownloadState.QUEUED.name, DownloadState.DOWNLOADING.name))) pause(r.mangaId, r.chapterId)
    }

    suspend fun resumeAll() {
        val rows = dao.inStates(listOf(DownloadState.PAUSED.name))
        for (r in rows) dao.setState(r.mangaId, r.chapterId, DownloadState.QUEUED.name, null, System.currentTimeMillis())
        if (rows.isNotEmpty()) scheduler.ensureRunning()
    }

    suspend fun retryFailed() {
        val rows = dao.failed()
        for (r in rows) dao.setState(r.mangaId, r.chapterId, DownloadState.QUEUED.name, null, System.currentTimeMillis())
        if (rows.isNotEmpty()) scheduler.ensureRunning()
    }

    /** Cancela todo lo que no esté terminado (activas, en cola y pausadas). Las completadas no se tocan. */
    suspend fun cancelAll() {
        val states = listOf(DownloadState.QUEUED.name, DownloadState.DOWNLOADING.name, DownloadState.PAUSED.name)
        for (r in dao.inStates(states)) cancel(r.mangaId, r.chapterId)
    }

    /**
     * Limpia el historial: las completadas dejan de verse en el Centro (sus archivos y la biblioteca sin conexión NO se tocan)
     * y las fallidas se descartan junto con sus archivos parciales.
     */
    suspend fun clearHistory() {
        dao.hideCompleted()
        for (r in dao.failed()) engine.discard(r.mangaId, r.chapterId)
    }

    // ───────────────────────── Recuperar desde la carpeta ─────────────────────────

    /**
     * Reconstruye la biblioteca sin conexión leyendo lo que ya hay en la carpeta (obra.json / capitulo.json).
     * Sirve tras reinstalar la app o perder la base de datos. No descarga ni borra nada; solo añade lo que falta.
     * Devuelve cuántos capítulos se recuperaron.
     */
    suspend fun recover(): Int = withContext(Dispatchers.IO) {
        val status = folder.status() as? FolderStatus.Ready ?: return@withContext 0
        val root = storage.downloadsRoot(status.treeUri) ?: return@withContext 0
        val now = System.currentTimeMillis()
        var recovered = 0
        for (workDir in root.listFiles()) {
            if (!workDir.isDirectory) continue
            val children = workDir.listFiles()
            val wm = children.firstOrNull { it.name == ManifestNames.WORK }?.let { storage.readText(it.uri.toString()) }
                ?.let { runCatching { NetworkFactory.json.decodeFromString(WorkManifest.serializer(), it) }.getOrNull() } ?: continue
            val cover = children.firstOrNull { it.name?.startsWith("portada") == true }?.uri?.toString()
            var any = false
            for (chapDir in children) {
                if (!chapDir.isDirectory) continue
                val files = chapDir.listFiles()
                val cm = files.firstOrNull { it.name == ManifestNames.CHAPTER }?.let { storage.readText(it.uri.toString()) }
                    ?.let { runCatching { NetworkFactory.json.decodeFromString(ChapterManifest.serializer(), it) }.getOrNull() } ?: continue
                if (cm.mangaId != wm.mangaId) continue
                if (dao.chapter(cm.mangaId, cm.chapterId)?.state == DownloadState.COMPLETED.name) { any = true; continue }
                val byName = files.associateBy { it.name }
                val intact = cm.pages.isNotEmpty() && cm.pages.all { n -> byName[n]?.let { it.isFile && it.length() > 0 } == true }
                if (!intact) continue
                any = true
                dao.deletePagesOf(cm.mangaId, cm.chapterId)
                cm.pages.forEachIndexed { i, n ->
                    dao.upsertPage(DownloadPageEntity(cm.mangaId, cm.chapterId, i, n, byName.getValue(n).uri.toString(), cm.bytes.getOrNull(i) ?: byName.getValue(n).length()))
                }
                dao.upsertChapter(
                    DownloadChapterEntity(
                        mangaId = cm.mangaId, chapterId = cm.chapterId, chapterNumber = cm.number, chapterTitle = cm.title,
                        lang = cm.lang, groupName = cm.group, publishAt = cm.publishAt, workTitle = wm.title, coverRaw = wm.coverRaw,
                        state = DownloadState.COMPLETED.name, isNovel = cm.isNovel, totalPages = cm.pages.size, donePages = cm.pages.size,
                        bytes = cm.pages.indices.sumOf { cm.bytes.getOrNull(it) ?: 0L }, rootUri = status.treeUri,
                        workDirName = workDir.name.orEmpty(), chapterDirName = chapDir.name.orEmpty(),
                        workDirUri = workDir.uri.toString(), dirUri = chapDir.uri.toString(), error = null,
                        // Recuperadas: no llenan el Centro de descargas; se ven en la biblioteca sin conexión.
                        visible = false, sortKey = now, createdAt = now, updatedAt = now,
                    ),
                )
                recovered++
            }
            if (any) {
                dao.upsertWork(
                    DownloadedWorkEntity(
                        mangaId = wm.mangaId, title = wm.title, coverRaw = wm.coverRaw, coverUri = cover, synopsis = wm.synopsis,
                        status = wm.status, author = wm.author, artist = wm.artist, tags = wm.tags.joinToString("\n"),
                        origin = wm.origin, year = wm.year, demographic = wm.demographic, lastChapter = wm.lastChapter, updatedAt = now,
                    ),
                )
            }
        }
        recovered
    }

    // ───────────────────────── Reanudación al abrir la app ─────────────────────────

    /** Si quedó algo en cola (proceso muerto, reinicio), vuelve a lanzar el Worker. */
    suspend fun resumeOnLaunch() {
        dao.resetInterrupted()
        if (dao.queuedCount() > 0) scheduler.ensureRunning()
    }

    // ───────────────────────── Lectura sin conexión ─────────────────────────

    /** Ficha reconstruida solo con lo descargado. null si la obra no tiene descargas completas. */
    suspend fun offlineWork(mangaId: String): Work? {
        val w = dao.work(mangaId) ?: return null
        val done = dao.chaptersOf(mangaId).filter { it.state == DownloadState.COMPLETED.name }
        if (done.isEmpty()) return null
        return Work(
            id = w.mangaId, slug = null, title = w.title, synopsis = w.synopsis, status = w.status,
            author = w.author, artist = w.artist, coverRaw = w.coverRaw,
            tags = w.tags.split('\n').filter { it.isNotBlank() }, origin = w.origin, year = w.year,
            demographic = w.demographic, lastChapter = w.lastChapter,
            chapters = done.map { Chapter(it.chapterId, it.chapterNumber, it.chapterTitle, it.lang, it.groupName, it.publishAt) },
            localCover = w.coverUri?.takeIf { storage.exists(it) },
            offline = true,
        )
    }

    suspend fun isDownloaded(mangaId: String, chapterId: String): Boolean =
        dao.chapter(mangaId, chapterId)?.state == DownloadState.COMPLETED.name

    /** Páginas locales de un capítulo descargado. Si los archivos desaparecieron, lo marca como fallido para poder reintentarlo. */
    suspend fun localContent(mangaId: String, chapterId: String): LocalContent {
        val row = dao.chapter(mangaId, chapterId) ?: return LocalContent.NotDownloaded
        if (row.state != DownloadState.COMPLETED.name) return LocalContent.NotDownloaded
        val pages = dao.pagesOf(mangaId, chapterId)
        val intact = pages.isNotEmpty() && pages.size == row.totalPages &&
            storage.exists(pages.first().uri) && storage.exists(pages.last().uri)
        if (!intact) {
            dao.setState(mangaId, chapterId, DownloadState.FAILED.name, context.getString(R.string.dl_err_missing_files), System.currentTimeMillis())
            return LocalContent.Broken
        }
        if (row.isNovel) {
            val text = storage.readText(pages.first().uri)
            val paragraphs = text?.let { runCatching { NetworkFactory.json.decodeFromString(ListSerializer(String.serializer()), it) }.getOrNull() }
            return if (paragraphs.isNullOrEmpty()) LocalContent.Broken else LocalContent.Novel(paragraphs)
        }
        return LocalContent.Images(pages.map { it.uri })
    }
}
