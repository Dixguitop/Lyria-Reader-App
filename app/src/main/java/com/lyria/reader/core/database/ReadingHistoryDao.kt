package com.lyria.reader.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ReadingHistoryEntity)

    @Query("SELECT * FROM reading_history WHERE mangaId = :mangaId AND chapterId = :chapterId")
    suspend fun get(mangaId: String, chapterId: String): ReadingHistoryEntity?

    /** Último capítulo leído de cada obra, el más reciente primero ("Continuar leyendo"). */
    @Query(
        "SELECT * FROM reading_history h WHERE h.updatedAt = " +
            "(SELECT MAX(updatedAt) FROM reading_history WHERE mangaId = h.mangaId) " +
            "ORDER BY h.updatedAt DESC LIMIT :limit",
    )
    fun recentPerWork(limit: Int): Flow<List<ReadingHistoryEntity>>

    @Query("SELECT * FROM reading_history WHERE mangaId = :mangaId ORDER BY updatedAt DESC LIMIT 1")
    fun lastFor(mangaId: String): Flow<ReadingHistoryEntity?>

    @Query("SELECT chapterId FROM reading_history WHERE mangaId = :mangaId AND percent >= :threshold")
    fun readIds(mangaId: String, threshold: Int): Flow<List<String>>
}
