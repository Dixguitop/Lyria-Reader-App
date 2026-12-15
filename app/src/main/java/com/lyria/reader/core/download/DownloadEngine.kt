package com.lyria.reader.core.download

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.documentfile.provider.DocumentFile
import com.lyria.reader.R
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.database.DownloadChapterEntity
import com.lyria.reader.core.database.DownloadDao
import com.lyria.reader.core.database.DownloadPageEntity
import com.lyria.reader.core.datastore.SettingsStore
import com.lyria.reader.core.network.AssetUrls
import com.lyria.reader.core.network.NetworkFactory
import com.lyria.reader.data.ChapterRepository
import com.lyria.reader.domain.ChapterContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** Fallo de una descarga. [retryable] = merece la pena reintentar (red, 5xx); false = no (404, sin espacio, carpeta). */
class DownloadFailure(message: String, val retryable: Boolean) : Exception(message)

enum class StopMode { PAUSE, CANCEL }

fun LiveProgress.percent(): Int = if (totalPages <= 0) 0 else {
    val byPages = donePages * 100 / totalPages
    val byBytes = estTotalBytes?.takeIf { it > 0 }?.let { (bytes * 100 / it).toInt() }
    // Con bytes la barra avanza dentro de una página; nunca llega a 100 hasta completar.
    (byBytes ?: byPages).coerceIn(byPages, if (donePages >= totalPages) 100 else 99)
}

/**
 * Motor de descargas. La cola vive en Room (tabla download_chapters); [run] la procesa hasta vaciarla.
 *
 * Reanudación: el proxy de imágenes del servidor ignora las cabeceras Range y devuelve la imagen completa, así que NO se
 * puede continuar a mitad de una imagen. Se reanuda por página: las ya completadas (verificadas en disco) no se vuelven a
 * pedir y solo se repiten las que estaban a medias. Es la estrategia honesta con este servidor.
 */
class DownloadEngine(
    private val context: Context,
    private val dao: DownloadDao,
    private val chapters: ChapterRepository,
    private val client: OkHttpClient,
    private val settings: SettingsStore,
    private val network: NetworkMonitor,
    private val storage: DocStorage,
    private val notifier: DownloadNotifier,
) {
    private val _live = MutableStateFlow<Map<String, LiveProgress>>(emptyMap())
    val live: StateFlow<Map<String, LiveProgress>> = _live.asStateFlow()

    private val jobs = ConcurrentHashMap<String, Job>()
    private val requests = ConcurrentHashMap<String, StopMode>()
    private val titles = ConcurrentHashMap<String, Pair<String, String>>()
    private val runLock = Mutex()
    @Volatile private var waiting = false

    private val completedCount = AtomicInteger()
    private val failedCount = AtomicInteger()
    @Volatile private var pausedByUser = false

    private fun now() = System.currentTimeMillis()
    private fun str(id: Int, vararg args: Any) = context.getString(id, *args)

    // ───────────────────────── Control ─────────────────────────

    /** Pide parar un capítulo que se está descargando. Devuelve false si no hay una descarga activa con esa clave. */
    fun requestStop(key: String, mode: StopMode): Boolean {
        val job = jobs[key]?.takeIf { it.isActive } ?: return false
        requests[key] = mode
        job.cancel()
        return true
    }

    fun isActive(key: String) = jobs[key]?.isActive == true

    // ───────────────────────── Bucle principal ─────────────────────────

    suspend fun run() {
        if (!runLock.tryLock()) return
        try { runLoop() } finally { runLock.unlock() }
    }

    private suspend fun runLoop() {
        dao.resetInterrupted()
        completedCount.set(0); failedCount.set(0); pausedByUser = false
        try {
            coroutineScope {
                val ticker = launch { while (isActive) { delay(1_000); pushNotification() } }
                try {
                    while (isActive) {
                        jobs.values.removeIf { it.isCompleted }
                        val wifiOnly = settings.downloadWifiOnly.first()
                        val parallel = settings.downloadParallel.first()
                        val allowed = network.state.value.allows(wifiOnly)
                        waiting = !allowed && jobs.isEmpty()
                        if (allowed && jobs.size < parallel) {
                            val next = dao.nextQueued()
                            if (next != null && !isActive(chapterKey(next.mangaId, next.chapterId))) {
                                launchChapter(this, next)
                                continue
                            }
                        }
                        if (jobs.isEmpty()) {
                            if (dao.queuedCount() == 0) break
                            if (!allowed) {
                                // Sin red (o sin Wi-Fi si se pidió): esperar, sin gastar batería.
                                withTimeoutOrNull(30_000) { network.state.first { it.allows(wifiOnly) } }
                                continue
                            }
                        }
                        delay(400)
                    }
                } finally {
                    ticker.cancel()
                }
            }
        } finally {
            waiting = false
            withContext(NonCancellable) { finishNotifications() }
        }
    }

    private suspend fun finishNotifications() {
        val done = completedCount.get()
        val failed = failedCount.get()
        val paused = dao.inStates(listOf(DownloadState.PAUSED.name)).size
        when {
            done + failed > 0 -> notifier.showFinished(done, failed)
            pausedByUser && paused > 0 -> notifier.showPaused(paused)
        }
    }

    private fun pushNotification() {
        val live = _live.value
        val snap = when {
            waiting -> NotifSnapshot(str(R.string.dl_notif_waiting), "", null)
            live.isEmpty() -> NotifSnapshot(str(R.string.dl_notif_starting), "", null)
            live.size == 1 -> {
                val (key, p) = live.entries.first()
                val (work, number) = titles[key] ?: ("" to "")
                val speed = if (p.bytesPerSec > 0) " · " + Formatters.speed(p.bytesPerSec) else ""
                NotifSnapshot(work, "${str(R.string.dl_chapter_label, number)} · ${p.percent()}%$speed", p.percent())
            }
            else -> {
                val pages = live.values.sumOf { it.totalPages }.coerceAtLeast(1)
                val done = live.values.sumOf { it.donePages }
                val speed = live.values.sumOf { it.bytesPerSec }
                NotifSnapshot(
                    str(R.string.dl_notif_multi, live.size),
                    if (speed > 0) Formatters.speed(speed) else "",
                    done * 100 / pages,
                    live.entries.map { (k, p) ->
                        val (work, number) = titles[k] ?: ("" to "")
                        "$work · ${str(R.string.dl_chapter_label, number)} · ${p.percent()}%"
                    },
                )
            }
        }
        notifier.update(snap)
    }

    // ───────────────────────── Un capítulo ─────────────────────────

    private suspend fun launchChapter(scope: CoroutineScope, row: DownloadChapterEntity) {
        val key = chapterKey(row.mangaId, row.chapterId)
        dao.setState(row.mangaId, row.chapterId, DownloadState.DOWNLOADING.name, null, now())
        titles[key] = row.workTitle to row.chapterNumber
        // ATOMIC: el cuerpo se ejecuta siempre (aunque se cancele enseguida) y así el manejador de parada decide el estado final.
        jobs[key] = scope.launch(Dispatchers.IO, start = CoroutineStart.ATOMIC) { process(row, key) }
    }

    private suspend fun process(row: DownloadChapterEntity, key: String) {
        try {
            var attempt = 0
            while (true) {
                try {
                    if (transfer(key, row.mangaId, row.chapterId)) completedCount.incrementAndGet()
                    return
                } catch (f: DownloadFailure) {
                    attempt++
                    if (!f.retryable || attempt >= MAX_CHAPTER_ATTEMPTS) { fail(row, f.message); return }
                    if (!network.state.value.allows(settings.downloadWifiOnly.first())) {
                        // Se fue la red: volver a la cola; el bucle espera a que vuelva.
                        dao.setState(row.mangaId, row.chapterId, DownloadState.QUEUED.name, f.message, now())
                        return
                    }
                    delay(attempt * 3_000L)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    fail(row, str(R.string.dl_err_unexpected))
                    return
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { onStopped(row, requests.remove(key)) }
            throw e
        } finally {
            _live.update { it - key }
            titles.remove(key)
        }
    }

    private suspend fun fail(row: DownloadChapterEntity, message: String?) {
        dao.setState(row.mangaId, row.chapterId, DownloadState.FAILED.name, message ?: str(R.string.dl_err_unexpected), now())
        failedCount.incrementAndGet()
    }

    private suspend fun onStopped(row: DownloadChapterEntity, mode: StopMode?) {
        when (mode) {
            StopMode.PAUSE -> {
                pausedByUser = true
                dao.setState(row.mangaId, row.chapterId, DownloadState.PAUSED.name, null, now())
            }
            StopMode.CANCEL -> discard(row.mangaId, row.chapterId)
            // Sin petición del usuario: paró el Worker (batería, red, límite de Android). Volver a la cola.
            null -> dao.setState(row.mangaId, row.chapterId, DownloadState.QUEUED.name, null, now())
        }
    }

    /** true = completado; false = abortado sin error (la fila ya no está o el usuario cambió su estado). */
    private suspend fun transfer(key: String, mangaId: String, chapterId: String): Boolean {
        val row = dao.chapter(mangaId, chapterId) ?: return false
        if (row.state != DownloadState.DOWNLOADING.name) return false

        // 1) Lista de páginas del servidor (por número de capítulo, igual que la web).
        val content = when (val r = chapters.fresh(mangaId, row.chapterNumber)) {
            is ApiResult.Success -> r.data
            is ApiResult.HttpError ->
                throw DownloadFailure(if (r.code == 404) str(R.string.dl_err_empty) else str(R.string.dl_err_http, r.code), r.code >= 500)
            is ApiResult.NetworkError -> throw DownloadFailure(str(R.string.dl_err_network), true)
            is ApiResult.RateLimited, ApiResult.Maintenance -> throw DownloadFailure(str(R.string.dl_err_busy), true)
            else -> throw DownloadFailure(str(R.string.dl_err_network), true)
        }

        // 2) Carpetas.
        val root = storage.downloadsRoot(row.rootUri) ?: throw DownloadFailure(str(R.string.dl_err_folder), false)
        val workDir = storage.ensureDir(root, row.workDirName) ?: throw DownloadFailure(str(R.string.dl_err_create), false)
        val chapDir = storage.ensureDir(workDir, row.chapterDirName) ?: throw DownloadFailure(str(R.string.dl_err_create), false)
        val urls: List<String>
        val novel = content is ChapterContent.Novel
        urls = if (content is ChapterContent.Images) content.full else emptyList()
        val total = if (novel) 1 else urls.size
        dao.setLayout(mangaId, chapterId, total, novel, workDir.uri.toString(), chapDir.uri.toString(), now())
        downloadCover(row, workDir)
        writeWorkManifest(mangaId, workDir)

        // 3) Reconciliar lo que ya hay en disco (reanudaciones, procesos muertos).
        val children = storage.listChildren(chapDir.uri.toString())
        val keep = HashMap<Int, DownloadPageEntity>()
        for (p in dao.pagesOf(mangaId, chapterId)) {
            val file = children[p.name]
            if (p.idx < total && file != null && file.length() > 0) keep[p.idx] = p else dao.deletePage(mangaId, chapterId, p.idx)
        }
        val keepNames = keep.values.map { it.name }.toSet()
        children.forEach { (name, file) -> if (name !in keepNames && name != ManifestNames.CHAPTER) runCatching { file.delete() } }

        val tracker = Tracker(key, total).also {
            it.done.set(keep.size)
            it.doneBytes.set(keep.values.sumOf { p -> p.bytes })
        }
        emit(tracker, force = true)

        // 4) Contenido.
        if (novel) {
            if (0 !in keep) saveNovel(mangaId, chapterId, chapDir, (content as ChapterContent.Novel).paragraphs, tracker)
        } else {
            val sem = Semaphore(PAGE_PARALLEL)
            coroutineScope {
                (0 until total).filter { it !in keep }.map { idx ->
                    async { sem.withPermit { downloadPage(tracker, mangaId, chapterId, chapDir, idx, total, urls[idx]) } }
                }.awaitAll()
            }
        }

        // 5) Verificación final y cierre.
        dao.recount(mangaId, chapterId, now())
        val saved = dao.pagesOf(mangaId, chapterId).size
        if (saved != total) throw DownloadFailure(str(R.string.dl_err_incomplete), true)
        val current = dao.chapter(mangaId, chapterId) ?: return false
        if (current.state != DownloadState.DOWNLOADING.name) return false
        writeChapterManifest(current, chapDir)
        dao.setState(mangaId, chapterId, DownloadState.COMPLETED.name, null, now())
        return true
    }

    /** Metadatos junto a los archivos para poder recuperar la biblioteca si se pierde la base de datos (best-effort). */
    private suspend fun writeWorkManifest(mangaId: String, workDir: DocumentFile) = withContext(Dispatchers.IO) {
        val w = dao.work(mangaId) ?: return@withContext
        val m = WorkManifest(
            mangaId = w.mangaId, title = w.title, coverRaw = w.coverRaw, synopsis = w.synopsis, status = w.status,
            author = w.author, artist = w.artist, tags = w.tags.split('\n').filter { it.isNotBlank() },
            origin = w.origin, year = w.year, demographic = w.demographic, lastChapter = w.lastChapter,
        )
        storage.writeText(workDir, ManifestNames.WORK, NetworkFactory.json.encodeToString(WorkManifest.serializer(), m))
    }

    private suspend fun writeChapterManifest(c: DownloadChapterEntity, chapDir: DocumentFile) = withContext(Dispatchers.IO) {
        val pages = dao.pagesOf(c.mangaId, c.chapterId).sortedBy { it.idx }
        val m = ChapterManifest(
            mangaId = c.mangaId, chapterId = c.chapterId, number = c.chapterNumber, title = c.chapterTitle, lang = c.lang,
            group = c.groupName, publishAt = c.publishAt, isNovel = c.isNovel, pages = pages.map { it.name }, bytes = pages.map { it.bytes },
        )
        storage.writeText(chapDir, ManifestNames.CHAPTER, NetworkFactory.json.encodeToString(ChapterManifest.serializer(), m))
    }

    private suspend fun saveNovel(m: String, c: String, dir: DocumentFile, paragraphs: List<String>, t: Tracker) =
        withContext(Dispatchers.IO) {
            val json = NetworkFactory.json.encodeToString(ListSerializer(String.serializer()), paragraphs)
            val doc = storage.createFile(dir, "application/json", NOVEL_FILE) ?: throw DownloadFailure(str(R.string.dl_err_create), false)
            val bytes = json.toByteArray(Charsets.UTF_8)
            try {
                val out = storage.openOutput(doc.uri) ?: throw DownloadFailure(str(R.string.dl_err_create), false)
                out.use { it.write(bytes); it.flush() }
            } catch (e: IOException) {
                runCatching { doc.delete() }
                throw mapIo(e)
            }
            dao.upsertPage(DownloadPageEntity(m, c, 0, NOVEL_FILE, doc.uri.toString(), bytes.size.toLong()))
            dao.recount(m, c, now())
            t.done.incrementAndGet(); t.doneBytes.addAndGet(bytes.size.toLong())
            emit(t, force = true)
        }

    private suspend fun downloadPage(t: Tracker, m: String, c: String, dir: DocumentFile, idx: Int, total: Int, url: String) {
        val maxSide = when (settings.downloadQuality.first()) {
            "360" -> 360; "480" -> 480; "720" -> 720; "1080" -> 1080; else -> 0
        }
        var attempt = 0
        while (true) {
            try {
                val saved = fetch(url, dir, { ext -> FileNaming.pageName(idx, total, ext) }, maxSide) { b ->
                    t.inflight[idx] = b
                    emit(t, force = false)
                }
                dao.upsertPage(DownloadPageEntity(m, c, idx, saved.name, saved.uri, saved.bytes))
                dao.recount(m, c, now())
                t.done.incrementAndGet()
                t.doneBytes.addAndGet(saved.bytes)
                t.inflight.remove(idx)
                emit(t, force = true)
                return
            } catch (f: DownloadFailure) {
                t.inflight.remove(idx)
                attempt++
                if (!f.retryable || attempt >= MAX_PAGE_ATTEMPTS) throw f
                delay(1_000L * attempt)
            }
        }
    }

    /** Portada de la obra (opcional: si falla, la descarga del capítulo continúa y se usa la remota cuando haya red). */
    private suspend fun downloadCover(row: DownloadChapterEntity, workDir: DocumentFile) {
        val work = dao.work(row.mangaId) ?: return
        if (work.coverUri != null && storage.exists(work.coverUri)) return
        val url = AssetUrls.resolve(work.coverRaw ?: row.coverRaw) ?: return
        try {
            val saved = fetch(url, workDir, { ext -> "portada.$ext" }) { }
            dao.setCoverUri(row.mangaId, saved.uri)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) { /* sin portada local: no es motivo para fallar */ }
    }

    // ───────────────────────── Red + SAF ─────────────────────────

    private class Saved(val name: String, val uri: String, val bytes: Long)

    /** Descarga [url] en un archivo nuevo de [dir]. Cancelable: al cancelar la corrutina se cancela la llamada HTTP. */
    private suspend fun fetch(url: String, dir: DocumentFile, nameFor: (String) -> String, maxSide: Int = 0, onBytes: (Long) -> Unit): Saved =
        withContext(Dispatchers.IO) {
            val call = client.newCall(Request.Builder().url(url).build())
            coroutineScope {
                val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
                    try { awaitCancellation() } finally { call.cancel() }
                }
                try {
                    blockingFetch(call, url, dir, nameFor, maxSide, onBytes)
                } catch (e: IOException) {
                    if (!isActive) throw CancellationException("cancelado")
                    throw mapIo(e)
                } finally {
                    watcher.cancel()
                }
            }
        }

    private fun blockingFetch(call: okhttp3.Call, url: String, dir: DocumentFile, nameFor: (String) -> String, maxSide: Int, onBytes: (Long) -> Unit): Saved {
        call.execute().use { resp ->
            if (!resp.isSuccessful) {
                val c = resp.code
                throw DownloadFailure(str(R.string.dl_err_http, c), c == 408 || c == 429 || c >= 500)
            }
            val body = resp.body ?: throw DownloadFailure(str(R.string.dl_err_incomplete), true)
            val ctype = resp.header("Content-Type")
            // Una página de error del proxy (HTML/JSON) no es una imagen: no guardarla como si lo fuera.
            if (ctype != null && (ctype.startsWith("text/", true) || ctype.contains("json", true))) {
                throw DownloadFailure(str(R.string.dl_err_not_image), true)
            }
            val raw = body.bytes()
            if (raw.isEmpty()) throw IOException("incompleto")
            onBytes(raw.size.toLong())

            val (bytes, ext, mime) = if (maxSide > 0) {
                reencode(raw, maxSide) ?: run {
                    val (e, m) = FileNaming.imageTypeFor(ctype, url)
                    Triple(raw, e, m)
                }
            } else {
                val (e, m) = FileNaming.imageTypeFor(ctype, url)
                Triple(raw, e, m)
            }

            val name = nameFor(ext)
            val doc = storage.createFile(dir, mime, name) ?: throw DownloadFailure(str(R.string.dl_err_create), false)
            var ok = false
            try {
                val out = storage.openOutput(doc.uri) ?: throw DownloadFailure(str(R.string.dl_err_create), false)
                out.use { o ->
                    o.write(bytes)
                    o.flush()
                }
                ok = true
                return Saved(name, doc.uri.toString(), bytes.size.toLong())
            } finally {
                // Nunca dejar un archivo a medias en la carpeta del usuario.
                if (!ok) runCatching { doc.delete() }
            }
        }
    }


    /**
     * Reescala la imagen para que el lado mayor no supere [maxSide] y la guarda como JPEG
     * (menos peso en calidades bajas). Devuelve null si no se pudo decodificar.
     */
    private fun reencode(raw: ByteArray, maxSide: Int): Triple<ByteArray, String, String>? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null
        var sample = 1
        val longest = maxOf(w, h)
        while (longest / sample > maxSide * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size, opts) ?: return null
        val scaled = if (maxOf(bmp.width, bmp.height) > maxSide) {
            val ratio = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
            val nw = (bmp.width * ratio).toInt().coerceAtLeast(1)
            val nh = (bmp.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bmp, nw, nh, true).also { if (it !== bmp) bmp.recycle() }
        } else bmp
        val baos = ByteArrayOutputStream()
        // Calidad JPEG: más baja si el tope es más bajo.
        val q = when {
            maxSide <= 360 -> 62
            maxSide <= 480 -> 70
            maxSide <= 720 -> 78
            else -> 85
        }
        scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
        scaled.recycle()
        return Triple(baos.toByteArray(), "jpg", "image/jpeg")
    }

    private fun mapIo(e: IOException): DownloadFailure {
        val msg = e.message.orEmpty()
        return if (msg.contains("ENOSPC", true) || msg.contains("No space left", true)) DownloadFailure(str(R.string.dl_err_space), false)
        else DownloadFailure(str(R.string.dl_err_network), true)
    }

    // ───────────────────────── Progreso en vivo ─────────────────────────

    private class Tracker(val key: String, val total: Int) {
        val done = AtomicInteger()
        val doneBytes = AtomicLong()
        val inflight = ConcurrentHashMap<Int, Long>()
        val meter = TransferMeter()
        @Volatile var lastEmit = 0L
    }

    private fun emit(t: Tracker, force: Boolean) {
        val nowMs = System.currentTimeMillis()
        if (!force && nowMs - t.lastEmit < EMIT_INTERVAL_MS) return
        t.lastEmit = nowMs
        val bytes = t.doneBytes.get() + t.inflight.values.sum()
        t.meter.sample(nowMs, bytes)
        val speed = t.meter.bytesPerSecond()
        val done = t.done.get()
        val est = TransferMeter.estimateTotal(t.doneBytes.get(), done, t.total)
        val eta = est?.let { TransferMeter.etaSeconds((it - bytes).coerceAtLeast(0), speed) }
        _live.update { it + (t.key to LiveProgress(bytes, speed, est, eta, done, t.total)) }
    }

    // ───────────────────────── Limpieza compartida ─────────────────────────

    /**
     * Borra un capítulo (tarea o contenido descargado): archivos, páginas y fila. Si la obra se queda sin capítulos,
     * borra también su carpeta (solo si lo único que queda es la portada) y su ficha local.
     */
    suspend fun discard(mangaId: String, chapterId: String) = withContext(Dispatchers.IO + NonCancellable) {
        val row = dao.chapter(mangaId, chapterId)
        row?.dirUri?.let { storage.delete(it) }
        dao.deletePagesOf(mangaId, chapterId)
        dao.deleteChapter(mangaId, chapterId)
        if (dao.chapterCountOf(mangaId) == 0) cleanupWork(mangaId, row?.workDirUri)
    }

    suspend fun cleanupWork(mangaId: String, workDirUri: String?) {
        if (workDirUri != null) {
            val names = storage.listChildren(workDirUri).keys
            if (names.all { it.startsWith("portada") || it == ManifestNames.WORK }) storage.delete(workDirUri)
        }
        dao.deleteWork(mangaId)
    }

    companion object {
        const val NOVEL_FILE = "texto.json"
        private const val PAGE_PARALLEL = 3
        private const val MAX_PAGE_ATTEMPTS = 3
        private const val MAX_CHAPTER_ATTEMPTS = 3
        private const val EMIT_INTERVAL_MS = 400L
    }
}
