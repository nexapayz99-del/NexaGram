package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class FolderFilterType(val label: String) {
    ALL("All Chats"),
    PRIVATE("Private"),
    GROUPS("Groups"),
    CHANNELS("Channels"),
    CUSTOM("Custom"),
}

@Entity(tableName = "chat_folders")
data class ChatFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val filterType: String,
    val sortOrder: Int,
    val isSystemDefault: Boolean,
    val includeMuted: Boolean = true,
) {
    fun filterTypeEnum(): FolderFilterType =
        runCatching { FolderFilterType.valueOf(filterType) }.getOrDefault(FolderFilterType.CUSTOM)
}
