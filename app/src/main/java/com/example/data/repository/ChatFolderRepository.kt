package com.example.data.repository

import com.example.data.local.ChatFolderDao
import com.example.data.local.ChatFolderEntity
import com.example.data.local.FolderFilterType
import kotlinx.coroutines.flow.Flow

class ChatFolderRepository(private val dao: ChatFolderDao) {

    val folders: Flow<List<ChatFolderEntity>> = dao.observeAll()

    suspend fun ensureDefaultFolders() {
        if (dao.count() == 0) {
            dao.insertAll(
                listOf(
                    ChatFolderEntity(
                        name = "All",
                        filterType = FolderFilterType.ALL.name,
                        sortOrder = 0,
                        isSystemDefault = true,
                    ),
                    ChatFolderEntity(
                        name = "Private",
                        filterType = FolderFilterType.PRIVATE.name,
                        sortOrder = 1,
                        isSystemDefault = true,
                    ),
                    ChatFolderEntity(
                        name = "Groups",
                        filterType = FolderFilterType.GROUPS.name,
                        sortOrder = 2,
                        isSystemDefault = true,
                    ),
                    ChatFolderEntity(
                        name = "Channels",
                        filterType = FolderFilterType.CHANNELS.name,
                        sortOrder = 3,
                        isSystemDefault = true,
                    ),
                )
            )
        }
    }

    suspend fun createCustomFolder(name: String, includeMuted: Boolean): Long {
        val nextOrder = dao.count()
        return dao.insert(
            ChatFolderEntity(
                name = name.trim(),
                filterType = FolderFilterType.CUSTOM.name,
                sortOrder = nextOrder,
                isSystemDefault = false,
                includeMuted = includeMuted,
            )
        )
    }

    suspend fun deleteCustomFolder(id: Long) {
        dao.deleteCustomFolder(id)
    }
}
