package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DownloadEntity::class, LibraryFolderEntity::class],
    version = 5,
    exportSchema = false
)
abstract class FluxDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun folderDao(): LibraryFolderDao

    companion object {
        @Volatile
        private var instance: FluxDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN midiInstrumentName TEXT NOT NULL DEFAULT 'PIANO'")
                db.execSQL("ALTER TABLE downloads ADD COLUMN folderId INTEGER")
                db.execSQL("ALTER TABLE downloads ADD COLUMN posX REAL NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE downloads ADD COLUMN posY REAL NOT NULL DEFAULT -1")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `library_folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `parentFolderId` INTEGER,
                        `posX` REAL NOT NULL DEFAULT -1,
                        `posY` REAL NOT NULL DEFAULT -1,
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN vocalCutStrength REAL NOT NULL DEFAULT 0.92")
                db.execSQL("ALTER TABLE downloads ADD COLUMN preserveBass INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE downloads ADD COLUMN midiSensitivity REAL NOT NULL DEFAULT 0.65")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN stemBalance REAL NOT NULL DEFAULT 1.0")
            }
        }

        fun getInstance(context: Context): FluxDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FluxDatabase::class.java,
                    "fluxdl_database"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
