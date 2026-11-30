package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatFolderDao {
    @Query("SELECT * FROM chat_folders ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ChatFolderEntity>>

    @Query("SELECT COUNT(*) FROM chat_folders")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(folders: List<ChatFolderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: ChatFolderEntity): Long

    @Query("DELETE FROM chat_folders WHERE id = :id AND isSystemDefault = 0")
    suspend fun deleteCustomFolder(id: Long)
}
