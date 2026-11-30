package com.example.data.repository

import com.example.data.local.VaultCategory
import com.example.data.local.VaultMessageDao
import com.example.data.local.VaultMessageEntity
import com.example.data.local.VaultSourceType
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow

class VaultRepository(private val dao: VaultMessageDao) {

    val allEntries: Flow<List<VaultMessageEntity>> = dao.observeAll()
    val totalCount: Flow<Int> = dao.observeTotalCount()

    fun searchEntries(query: String, category: VaultCategory?): Flow<List<VaultMessageEntity>> =
        dao.search(query = query.trim(), category = category?.name)

    suspend fun archiveMessage(
        senderName: String,
        senderHandle: String,
        senderTelegramId: String,
        chatTitle: String,
        messageBody: String,
        category: VaultCategory,
        sourceType: VaultSourceType,
        evidenceNotes: String,
        originalTimestampMillis: Long = System.currentTimeMillis(),
    ): Long {
        val archivedAt = System.currentTimeMillis()
        val cleanSender = senderName.trim()
        val cleanHandle = senderHandle.trim()
        val cleanTelegramId = senderTelegramId.trim()
        val cleanChat = chatTitle.trim().ifBlank { cleanSender }
        val cleanBody = messageBody.trim()
        val cleanNotes = evidenceNotes.trim()

        val hashPayload = buildString {
            append(cleanSender).append('|')
            append(cleanHandle).append('|')
            append(cleanTelegramId).append('|')
            append(cleanChat).append('|')
            append(originalTimestampMillis).append('|')
            append(cleanBody)
        }
        val sha256 = computeSha256Hex(hashPayload)

        val entity = VaultMessageEntity(
            senderName = cleanSender,
            senderHandle = cleanHandle,
            senderTelegramId = cleanTelegramId,
            chatTitle = cleanChat,
            messageBody = cleanBody,
            originalTimestampMillis = originalTimestampMillis,
            archivedAtMillis = archivedAt,
            category = category.name,
            sourceType = sourceType.name,
            evidenceNotes = cleanNotes,
            contentHashSha256 = sha256,
        )
        return dao.insert(entity)
    }

    suspend fun updateCategoryAndNotes(
        entry: VaultMessageEntity,
        category: VaultCategory,
        evidenceNotes: String,
    ) {
        dao.update(
            entry.copy(
                category = category.name,
                evidenceNotes = evidenceNotes.trim(),
            )
        )
    }

    suspend fun deleteEntry(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.deleteAll()
    }

    private fun computeSha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }
}
