package com.example

import com.example.data.local.ChatFolderDao
import com.example.data.local.ChatFolderEntity
import com.example.data.local.VaultCategory
import com.example.data.local.VaultMessageDao
import com.example.data.local.VaultMessageEntity
import com.example.data.local.VaultSourceType
import com.example.data.repository.ChatFolderRepository
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexagramRepositoryUnitTest {

    @Test
    fun `vault repository computes sha256 fingerprint filters by query and category and supports clearAll`() = runBlocking {
        val fakeDao = InMemoryVaultMessageDao()
        val repo = VaultRepository(fakeDao)

        repo.archiveMessage(
            senderName = "Suspicious Account",
            senderHandle = "@fake_support",
            senderTelegramId = "99112233",
            chatTitle = "Direct Support",
            messageBody = "Send your recovery phrase immediately.",
            category = VaultCategory.SCAM_EVIDENCE,
            sourceType = VaultSourceType.PRIVATE_CHAT,
            evidenceNotes = "Impersonating official support",
            originalTimestampMillis = 1_700_000_000_000L,
        )

        val all = repo.allEntries.first()
        assertEquals(1, all.size)
        val saved = all.first()
        assertEquals(64, saved.contentHashSha256.length)
        assertTrue(saved.contentHashSha256.all { it in '0'..'9' || it in 'a'..'f' })

        val matched = repo.searchEntries("recovery phrase", VaultCategory.SCAM_EVIDENCE).first()
        assertEquals(1, matched.size)

        val wrongCat = repo.searchEntries("recovery phrase", VaultCategory.RECEIPT).first()
        assertEquals(0, wrongCat.size)

        repo.clearAll()
        assertEquals(0, repo.totalCount.first())
    }

    @Test
    fun `chat folder repository seeds four protected defaults and allows custom folder lifecycle`() = runBlocking {
        val fakeDao = InMemoryChatFolderDao()
        val repo = ChatFolderRepository(fakeDao)

        repo.ensureDefaultFolders()
        val defaults = repo.folders.first()
        assertEquals(4, defaults.size)

        // Default system folders cannot be deleted
        repo.deleteCustomFolder(defaults.first().id)
        assertEquals(4, repo.folders.first().size)

        // Custom folder can be added and removed
        val customId = repo.createCustomFolder("Work VIP", includeMuted = false)
        assertEquals(5, repo.folders.first().size)

        repo.deleteCustomFolder(customId)
        assertEquals(4, repo.folders.first().size)
    }

    private class InMemoryVaultMessageDao : VaultMessageDao {
        private var nextId = 1L
        private val state = MutableStateFlow<List<VaultMessageEntity>>(emptyList())

        override fun observeAll(): Flow<List<VaultMessageEntity>> = state

        override fun search(query: String, category: String?): Flow<List<VaultMessageEntity>> =
            state.map { list ->
                list.filter { item ->
                    (category == null || item.category == category) &&
                        (query.isEmpty() ||
                            item.senderName.contains(query, ignoreCase = true) ||
                            item.senderHandle.contains(query, ignoreCase = true) ||
                            item.chatTitle.contains(query, ignoreCase = true) ||
                            item.messageBody.contains(query, ignoreCase = true) ||
                            item.evidenceNotes.contains(query, ignoreCase = true))
                }
            }

        override fun observeTotalCount(): Flow<Int> = state.map { it.size }

        override suspend fun insert(entity: VaultMessageEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            state.value = listOf(entity.copy(id = id)) + state.value.filterNot { it.id == id }
            return id
        }

        override suspend fun update(entity: VaultMessageEntity) {
            state.value = state.value.map { if (it.id == entity.id) entity else it }
        }

        override suspend fun deleteById(id: Long) {
            state.value = state.value.filterNot { it.id == id }
        }

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class InMemoryChatFolderDao : ChatFolderDao {
        private var nextId = 1L
        private val state = MutableStateFlow<List<ChatFolderEntity>>(emptyList())

        override fun observeAll(): Flow<List<ChatFolderEntity>> = state

        override suspend fun count(): Int = state.value.size

        override suspend fun insert(folder: ChatFolderEntity): Long {
            val id = if (folder.id == 0L) nextId++ else folder.id
            state.value = state.value + folder.copy(id = id)
            return id
        }

        override suspend fun insertAll(folders: List<ChatFolderEntity>) {
            folders.forEach { insert(it) }
        }

        override suspend fun deleteCustomFolder(id: Long) {
            state.value = state.value.filterNot { it.id == id && !it.isSystemDefault }
        }
    }
}
