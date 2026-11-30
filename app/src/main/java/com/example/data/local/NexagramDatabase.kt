package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VaultMessageEntity::class,
        ChatFolderEntity::class,
        TelegramAccountEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class NexagramDatabase : RoomDatabase() {
    abstract fun vaultMessageDao(): VaultMessageDao
    abstract fun chatFolderDao(): ChatFolderDao
    abstract fun telegramAccountDao(): TelegramAccountDao

    companion object {
        const val DATABASE_NAME = "nexagram_local.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `telegram_accounts` (
                        `slotId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `telegramUserId` INTEGER,
                        `displayName` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `maskedPhone` TEXT NOT NULL,
                        `avatarLocalPath` TEXT,
                        `isActive` INTEGER NOT NULL,
                        `lastActiveMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: NexagramDatabase? = null

        fun getInstance(context: Context): NexagramDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexagramDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
