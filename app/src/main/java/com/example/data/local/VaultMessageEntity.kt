package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class VaultCategory(val label: String) {
    SCAM_EVIDENCE("Scam Evidence"),
    IMPERSONATION("Impersonation"),
    IMPORTANT("Important"),
    RECEIPT("Receipt / Proof"),
    GENERAL("General"),
}

enum class VaultSourceType(val label: String) {
    PRIVATE_CHAT("Private Chat"),
    GROUP("Group"),
    CHANNEL("Channel"),
    MANUAL_CAPTURE("Manual Entry"),
}

@Entity(tableName = "vault_messages")
data class VaultMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val senderName: String,
    val senderHandle: String,
    val senderTelegramId: String,
    val chatTitle: String,
    val messageBody: String,
    val originalTimestampMillis: Long,
    val archivedAtMillis: Long,
    val category: String,
    val sourceType: String,
    val evidenceNotes: String,
    val contentHashSha256: String,
) {
    fun categoryEnum(): VaultCategory =
        runCatching { VaultCategory.valueOf(category) }.getOrDefault(VaultCategory.GENERAL)

    fun sourceTypeEnum(): VaultSourceType =
        runCatching { VaultSourceType.valueOf(sourceType) }.getOrDefault(VaultSourceType.MANUAL_CAPTURE)
}
