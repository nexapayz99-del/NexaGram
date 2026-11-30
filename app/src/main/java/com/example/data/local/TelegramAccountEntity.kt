package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Local metadata for isolated multi-account TDLib sessions.
 * Never stores passwords, OTP codes, or session secrets.
 */
@Entity(tableName = "telegram_accounts")
data class TelegramAccountEntity(
    @PrimaryKey(autoGenerate = true) val slotId: Long = 0L,
    val telegramUserId: Long? = null,
    val displayName: String = "",
    val username: String = "",
    val maskedPhone: String = "",
    val avatarLocalPath: String? = null,
    val isActive: Boolean = false,
    val lastActiveMillis: Long = System.currentTimeMillis(),
) {
    val isSignedIn: Boolean get() = telegramUserId != null
}
