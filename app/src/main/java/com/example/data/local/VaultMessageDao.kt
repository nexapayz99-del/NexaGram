package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultMessageDao {
    @Query("SELECT * FROM vault_messages ORDER BY archivedAtMillis DESC")
    fun observeAll(): Flow<List<VaultMessageEntity>>

    @Query(
        """
        SELECT * FROM vault_messages
        WHERE (:category IS NULL OR category = :category)
          AND (
            :query = '' OR
            senderName LIKE '%' || :query || '%' OR
            senderHandle LIKE '%' || :query || '%' OR
            chatTitle LIKE '%' || :query || '%' OR
            messageBody LIKE '%' || :query || '%' OR
            evidenceNotes LIKE '%' || :query || '%'
          )
        ORDER BY archivedAtMillis DESC
        """
    )
    fun search(query: String, category: String?): Flow<List<VaultMessageEntity>>

    @Query("SELECT COUNT(*) FROM vault_messages")
    fun observeTotalCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: VaultMessageEntity): Long

    @Update
    suspend fun update(entity: VaultMessageEntity)

    @Query("DELETE FROM vault_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM vault_messages")
    suspend fun deleteAll()
}
