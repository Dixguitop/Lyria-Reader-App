package com.lyria.reader.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Política de migraciones: exportSchema=true (carpeta app/schemas, versionada en Git). Cualquier cambio exige subir
 * `version` y añadir una Migration explícita. NO se usa fallbackToDestructiveMigration.
 *
 * v2 (descargas): downloaded_works, download_chapters, download_pages, pending_progress. No toca reading_history.
 */
@Database(
    entities = [
        ReadingHistoryEntity::class,
        DownloadedWorkEntity::class,
        DownloadChapterEntity::class,
        DownloadPageEntity::class,
        PendingProgressEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class LyriaDatabase : RoomDatabase() {
    abstract fun readingHistoryDao(): ReadingHistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun pendingProgressDao(): PendingProgressDao

    companion object {
        /** Las sentencias deben coincidir EXACTAMENTE con lo que Room espera (tipos, NOT NULL, claves e índices). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `downloaded_works` (`mangaId` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                        "`coverRaw` TEXT, `coverUri` TEXT, `synopsis` TEXT NOT NULL, `status` TEXT NOT NULL, " +
                        "`author` TEXT NOT NULL, `artist` TEXT NOT NULL, `tags` TEXT NOT NULL, `origin` TEXT, " +
                        "`year` INTEGER, `demographic` TEXT, `lastChapter` TEXT, `updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`mangaId`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `download_chapters` (`mangaId` TEXT NOT NULL, `chapterId` TEXT NOT NULL, " +
                        "`chapterNumber` TEXT NOT NULL, `chapterTitle` TEXT NOT NULL, `lang` TEXT NOT NULL, " +
                        "`groupName` TEXT NOT NULL, `publishAt` TEXT, `workTitle` TEXT NOT NULL, `coverRaw` TEXT, " +
                        "`state` TEXT NOT NULL, `isNovel` INTEGER NOT NULL, `totalPages` INTEGER NOT NULL, " +
                        "`donePages` INTEGER NOT NULL, `bytes` INTEGER NOT NULL, `rootUri` TEXT NOT NULL, " +
                        "`workDirName` TEXT NOT NULL, `chapterDirName` TEXT NOT NULL, `workDirUri` TEXT, `dirUri` TEXT, " +
                        "`error` TEXT, `visible` INTEGER NOT NULL, `sortKey` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mangaId`, `chapterId`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_chapters_state` ON `download_chapters` (`state`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_chapters_mangaId` ON `download_chapters` (`mangaId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `download_pages` (`mangaId` TEXT NOT NULL, `chapterId` TEXT NOT NULL, " +
                        "`idx` INTEGER NOT NULL, `name` TEXT NOT NULL, `uri` TEXT NOT NULL, `bytes` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`mangaId`, `chapterId`, `idx`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_progress` (`mangaId` TEXT NOT NULL, `chapterId` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`mangaId`, `chapterId`))",
                )
            }
        }

        fun build(context: Context): LyriaDatabase =
            Room.databaseBuilder(context, LyriaDatabase::class.java, "lyria.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
