package com.lyria.reader.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Política de migraciones: exportSchema=true (carpeta app/schemas, versionada en Git). El esquema v1 aún no se ha
 * publicado (la base no se abría antes de la Fase 4); desde la primera versión publicada, cualquier cambio exige
 * subir `version` y añadir una Migration explícita. NO se usa fallbackToDestructiveMigration.
 */
@Database(entities = [ReadingHistoryEntity::class], version = 1, exportSchema = true)
abstract class LyriaDatabase : RoomDatabase() {
    abstract fun readingHistoryDao(): ReadingHistoryDao

    companion object {
        fun build(context: Context): LyriaDatabase =
            Room.databaseBuilder(context, LyriaDatabase::class.java, "lyria.db").build()
    }
}
