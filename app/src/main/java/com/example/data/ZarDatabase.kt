package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CustomCommandEntity::class,
        UsageStatEntity::class,
        MountedFolderEntity::class,
        QuickNoteEntity::class,
        CommandHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZarDatabase : RoomDatabase() {
    abstract fun customCommandDao(): CustomCommandDao
    abstract fun usageStatDao(): UsageStatDao
    abstract fun mountedFolderDao(): MountedFolderDao
    abstract fun quickNoteDao(): QuickNoteDao
    abstract fun commandHistoryDao(): CommandHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ZarDatabase? = null

        fun getInstance(context: Context): ZarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZarDatabase::class.java,
                    "zar_launcher.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
