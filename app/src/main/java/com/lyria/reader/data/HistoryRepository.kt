package com.lyria.reader.data

import com.lyria.reader.core.database.ReadingHistoryDao
import com.lyria.reader.core.database.ReadingHistoryEntity
import com.lyria.reader.domain.ReadingProgress
import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: ReadingHistoryDao) {
    suspend fun record(entry: ReadingHistoryEntity) = dao.upsert(entry)
    suspend fun get(mangaId: String, chapterId: String) = dao.get(mangaId, chapterId)
    fun recentPerWork(limit: Int = 10): Flow<List<ReadingHistoryEntity>> = dao.recentPerWork(limit)
    fun lastFor(mangaId: String): Flow<ReadingHistoryEntity?> = dao.lastFor(mangaId)
    fun readIds(mangaId: String): Flow<List<String>> = dao.readIds(mangaId, ReadingProgress.READ_THRESHOLD)
}
