package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VaultMessageEntity::class, ChatFolderEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class NexagramDatabase : RoomDatabase() {
    abstract fun vaultMessageDao(): VaultMessageDao
    abstract fun chatFolderDao(): ChatFolderDao

    companion object {
        const val DATABASE_NAME = "nexagram_local.db"

        @Volatile
        private var instance: NexagramDatabase? = null

        fun getInstance(context: Context): NexagramDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexagramDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
    }
}
