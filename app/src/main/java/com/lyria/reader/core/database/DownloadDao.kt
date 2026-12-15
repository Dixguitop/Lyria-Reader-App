package com.lyria.reader.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    // ── Obras ──
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWork(work: DownloadedWorkEntity)

    @Query("SELECT * FROM downloaded_works WHERE mangaId = :id")
    suspend fun work(id: String): DownloadedWorkEntity?

    @Query("UPDATE downloaded_works SET coverUri = :uri WHERE mangaId = :id")
    suspend fun setCoverUri(id: String, uri: String?)

    @Query("SELECT COUNT(*) FROM downloaded_works")
    suspend fun workCount(): Int

    @Query("SELECT * FROM downloaded_works")
    fun observeWorks(): Flow<List<DownloadedWorkEntity>>

    @Query("DELETE FROM downloaded_works WHERE mangaId = :id")
    suspend fun deleteWork(id: String)

    // ── Capítulos / tareas ──
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapter(chapter: DownloadChapterEntity)

    @Query("SELECT * FROM download_chapters WHERE mangaId = :m AND chapterId = :c")
    suspend fun chapter(m: String, c: String): DownloadChapterEntity?

    @Query("SELECT * FROM download_chapters WHERE mangaId = :m ORDER BY sortKey")
    suspend fun chaptersOf(m: String): List<DownloadChapterEntity>

    @Query("SELECT * FROM download_chapters WHERE mangaId = :m")
    fun observeChaptersOf(m: String): Flow<List<DownloadChapterEntity>>

    /** Tareas visibles en el Centro de descargas. */
    @Query("SELECT * FROM download_chapters WHERE visible = 1 ORDER BY sortKey")
    fun observeTasks(): Flow<List<DownloadChapterEntity>>

    @Query("SELECT * FROM download_chapters WHERE state IN (:states)")
    suspend fun inStates(states: List<String>): List<DownloadChapterEntity>

    @Query("SELECT * FROM download_chapters WHERE state = 'QUEUED' ORDER BY sortKey LIMIT 1")
    suspend fun nextQueued(): DownloadChapterEntity?

    @Query("SELECT COUNT(*) FROM download_chapters WHERE state = 'QUEUED'")
    suspend fun queuedCount(): Int

    @Query("SELECT COUNT(*) FROM download_chapters WHERE state IN ('QUEUED','DOWNLOADING')")
    fun observePendingCount(): Flow<Int>

    /** Tras morir el proceso o parar el Worker, lo que estaba descargando vuelve a la cola. */
    @Query("UPDATE download_chapters SET state = 'QUEUED' WHERE state = 'DOWNLOADING'")
    suspend fun resetInterrupted()

    @Query("UPDATE download_chapters SET state = :state, error = :error, updatedAt = :now WHERE mangaId = :m AND chapterId = :c")
    suspend fun setState(m: String, c: String, state: String, error: String?, now: Long)

    @Query(
        "UPDATE download_chapters SET totalPages = :total, isNovel = :novel, workDirUri = :workDirUri, dirUri = :dirUri, " +
            "updatedAt = :now WHERE mangaId = :m AND chapterId = :c",
    )
    suspend fun setLayout(m: String, c: String, total: Int, novel: Boolean, workDirUri: String?, dirUri: String?, now: Long)

    /** Recalcula el progreso desde las páginas guardadas (una sola sentencia: atómica y autocorregible). */
    @Query(
        "UPDATE download_chapters SET " +
            "donePages = (SELECT COUNT(*) FROM download_pages p WHERE p.mangaId = :m AND p.chapterId = :c), " +
            "bytes = (SELECT COALESCE(SUM(p.bytes), 0) FROM download_pages p WHERE p.mangaId = :m AND p.chapterId = :c), " +
            "updatedAt = :now WHERE mangaId = :m AND chapterId = :c",
    )
    suspend fun recount(m: String, c: String, now: Long)

    @Query("DELETE FROM download_chapters WHERE mangaId = :m AND chapterId = :c")
    suspend fun deleteChapter(m: String, c: String)

    @Query("SELECT COUNT(*) FROM download_chapters WHERE mangaId = :m")
    suspend fun chapterCountOf(m: String): Int

    /** Limpiar historial: oculta las completadas (sus archivos y la biblioteca offline no se tocan). */
    @Query("UPDATE download_chapters SET visible = 0 WHERE state = 'COMPLETED'")
    suspend fun hideCompleted()

    @Query("SELECT * FROM download_chapters WHERE state = 'FAILED'")
    suspend fun failed(): List<DownloadChapterEntity>

    @Query("SELECT workDirName FROM download_chapters WHERE mangaId = :m AND rootUri = :root LIMIT 1")
    suspend fun existingWorkDirName(m: String, root: String): String?

    @Query("SELECT mangaId FROM download_chapters WHERE workDirName = :name AND rootUri = :root LIMIT 1")
    suspend fun ownerOfWorkDir(name: String, root: String): String?

    // ── Páginas ──
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPage(page: DownloadPageEntity)

    @Query("SELECT * FROM download_pages WHERE mangaId = :m AND chapterId = :c ORDER BY idx")
    suspend fun pagesOf(m: String, c: String): List<DownloadPageEntity>

    @Query("DELETE FROM download_pages WHERE mangaId = :m AND chapterId = :c AND idx = :idx")
    suspend fun deletePage(m: String, c: String, idx: Int)

    @Query("DELETE FROM download_pages WHERE mangaId = :m AND chapterId = :c")
    suspend fun deletePagesOf(m: String, c: String)

    // ── Biblioteca sin conexión ──
    @Query(
        "SELECT w.mangaId AS mangaId, w.title AS title, w.coverRaw AS coverRaw, w.coverUri AS coverUri, " +
            "w.author AS author, w.status AS status, " +
            "(SELECT COUNT(*) FROM download_chapters c WHERE c.mangaId = w.mangaId AND c.state = 'COMPLETED') AS chapterCount, " +
            "(SELECT COALESCE(SUM(c.bytes), 0) FROM download_chapters c WHERE c.mangaId = w.mangaId AND c.state = 'COMPLETED') AS totalBytes, " +
            "(SELECT COUNT(*) FROM reading_history h WHERE h.mangaId = w.mangaId AND h.percent >= 95 AND h.chapterId IN " +
            "(SELECT c.chapterId FROM download_chapters c WHERE c.mangaId = w.mangaId AND c.state = 'COMPLETED')) AS readCount, " +
            "(SELECT h.chapterNumber FROM reading_history h WHERE h.mangaId = w.mangaId ORDER BY h.updatedAt DESC LIMIT 1) AS lastReadNumber, " +
            "(SELECT h.percent FROM reading_history h WHERE h.mangaId = w.mangaId ORDER BY h.updatedAt DESC LIMIT 1) AS lastReadPercent, " +
            "w.updatedAt AS updatedAt " +
            "FROM downloaded_works w " +
            "WHERE EXISTS (SELECT 1 FROM download_chapters c WHERE c.mangaId = w.mangaId AND c.state = 'COMPLETED') " +
            "ORDER BY w.updatedAt DESC",
    )
    fun observeOfflineLibrary(): Flow<List<OfflineWorkRow>>

    @Query("SELECT COALESCE(SUM(bytes), 0) FROM download_chapters WHERE state = 'COMPLETED'")
    fun observeTotalBytes(): Flow<Long>
}

@Dao
interface PendingProgressDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(entry: PendingProgressEntity)

    @Query("SELECT * FROM pending_progress")
    suspend fun all(): List<PendingProgressEntity>

    @Query("DELETE FROM pending_progress WHERE mangaId = :m AND chapterId IN (:chapterIds)")
    suspend fun remove(m: String, chapterIds: List<String>)
}
