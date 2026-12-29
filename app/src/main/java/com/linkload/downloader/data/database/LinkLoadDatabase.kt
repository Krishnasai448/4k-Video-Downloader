package com.linkload.downloader.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DownloadEntity::class, DownloadQueueEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LinkLoadDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var INSTANCE: LinkLoadDatabase? = null

        fun getInstance(context: Context): LinkLoadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinkLoadDatabase::class.java,
                    "linkload.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
