package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TelegramAccountDao {
    @Query("SELECT * FROM telegram_accounts ORDER BY isActive DESC, lastActiveMillis DESC")
    fun observeAll(): Flow<List<TelegramAccountEntity>>

    @Query("SELECT * FROM telegram_accounts WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveAccount(): TelegramAccountEntity?

    @Query("SELECT * FROM telegram_accounts ORDER BY lastActiveMillis DESC")
    suspend fun getAllSnapshot(): List<TelegramAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: TelegramAccountEntity): Long

    @Query("UPDATE telegram_accounts SET isActive = 0")
    suspend fun clearAllActive()

    @Query("UPDATE telegram_accounts SET isActive = 1, lastActiveMillis = :now WHERE slotId = :slotId")
    suspend fun markActive(slotId: Long, now: Long = System.currentTimeMillis())

    @Transaction
    suspend fun setActiveSlot(slotId: Long) {
        clearAllActive()
        markActive(slotId)
    }

    @Query(
        """
        UPDATE telegram_accounts
        SET telegramUserId = :telegramUserId,
            displayName = :displayName,
            username = :username,
            maskedPhone = :maskedPhone,
            avatarLocalPath = COALESCE(:avatarLocalPath, avatarLocalPath),
            lastActiveMillis = :now
        WHERE slotId = :slotId
        """
    )
    suspend fun updateProfile(
        slotId: Long,
        telegramUserId: Long,
        displayName: String,
        username: String,
        maskedPhone: String,
        avatarLocalPath: String?,
        now: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE telegram_accounts SET avatarLocalPath = :avatarPath WHERE slotId = :slotId")
    suspend fun updateAvatarPath(slotId: Long, avatarPath: String)

    @Query("DELETE FROM telegram_accounts WHERE slotId = :slotId")
    suspend fun deleteSlot(slotId: Long)
}
