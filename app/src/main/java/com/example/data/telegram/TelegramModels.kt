package com.example.data.telegram

enum class TelegramChatKind(val label: String) {
    PRIVATE("Private"),
    GROUP("Group"),
    CHANNEL("Channel"),
    SECRET("Secret"),
}

enum class TelegramConnectionStatus(val label: String) {
    OFFLINE("Offline"),
    WAITING_FOR_NETWORK("Waiting for network"),
    CONNECTING_TO_PROXY("Connecting to proxy"),
    CONNECTING("Connecting…"),
    UPDATING("Syncing Telegram…"),
    READY("Connected"),
}

enum class TelegramMediaKind(val label: String) {
    NONE(""),
    PHOTO("Photo"),
    VIDEO("Video"),
    DOCUMENT("Document"),
    VOICE("Voice Note"),
    AUDIO("Audio"),
    STICKER("Sticker"),
    ANIMATION("GIF"),
}

data class TelegramUserSummary(
    val userId: Long,
    val displayName: String,
    val username: String,
    val maskedPhone: String,
    val avatarLocalPath: String? = null,
)

sealed interface TelegramAuthState {
    data object CredentialsMissing : TelegramAuthState
    data object Initializing : TelegramAuthState
    data object WaitPhoneNumber : TelegramAuthState
    data class WaitCode(
        val maskedPhone: String,
        val codeLength: Int,
        val deliveryDescription: String,
        val timeoutSeconds: Int,
        val hasNextDeliveryMethod: Boolean,
    ) : TelegramAuthState

    data class WaitPassword(
        val passwordHint: String,
        val hasRecoveryEmail: Boolean,
        val recoveryEmailPattern: String,
    ) : TelegramAuthState

    data object WaitRegistration : TelegramAuthState
    data class Ready(val user: TelegramUserSummary?) : TelegramAuthState
    data object LoggingOut : TelegramAuthState
    data object Closed : TelegramAuthState
    data class Error(val code: Int, val message: String) : TelegramAuthState
}

data class TelegramChatItem(
    val chatId: Long,
    val title: String,
    val kind: TelegramChatKind,
    val lastMessagePreview: String,
    val lastMessageTimestampSec: Int,
    val unreadCount: Int,
    val isPinned: Boolean,
    val isMuted: Boolean,
    val draftText: String?,
    val order: Long,
    val avatarFileId: Int?,
    val avatarLocalPath: String?,
    val hasProtectedContent: Boolean,
    val isMarkedAsUnread: Boolean,
    val isOutgoingLastMessage: Boolean,
    val lastReadInboxMessageId: Long = 0L,
    val lastReadOutboxMessageId: Long = 0L,
    val activeGroupCallId: Int = 0,
)

data class TelegramReactionSummary(
    val emoji: String,
    val count: Int,
    val isChosen: Boolean,
)

data class TelegramMessageItem(
    val messageId: Long,
    val chatId: Long,
    val senderLabel: String,
    val senderUserId: Long?,
    val isOutgoing: Boolean,
    val text: String,
    val mediaKind: TelegramMediaKind,
    val mediaBadge: String?,
    val mediaFileId: Int?,
    val mediaLocalPath: String?,
    val mediaFileName: String?,
    val mediaDurationSec: Int = 0,
    val mediaFileSizeBytes: Long = 0L,
    val replyToMessageId: Long? = null,
    val isPinned: Boolean = false,
    val isEdited: Boolean = false,
    val timestampSec: Int,
    val canBeSaved: Boolean,
    val isSelfDestructing: Boolean,
    val reactions: List<TelegramReactionSummary> = emptyList(),
)

data class TelegramFileTransfer(
    val fileId: Int,
    val label: String,
    val mediaKind: TelegramMediaKind,
    val expectedSize: Long,
    val downloadedSize: Long,
    val isDownloadingActive: Boolean,
    val isCompleted: Boolean,
    val localPath: String?,
) {
    val progressFraction: Float
        get() = if (expectedSize > 0L) (downloadedSize.toFloat() / expectedSize.toFloat()).coerceIn(0f, 1f) else 0f
}

data class TelegramVoiceParticipant(
    val participantKey: String,
    val displayName: String,
    val isCurrentUser: Boolean,
    val isSpeaking: Boolean,
    val isMutedForAll: Boolean,
    val isMutedBySelf: Boolean,
    val isHandRaised: Boolean,
    val volumePercent: Int,
)

data class TelegramVoiceCallSnapshot(
    val groupCallId: Int,
    val title: String,
    val isActive: Boolean,
    val isJoined: Boolean,
    val participantCount: Int,
    val participants: List<TelegramVoiceParticipant> = emptyList(),
)

enum class OfficialPrivacySetting {
    ONLINE_AND_LAST_SEEN,
    PROFILE_PHOTO,
    FORWARDED_LINKS,
}

sealed interface TelegramActionResult {
    data object Success : TelegramActionResult
    data class Failure(
        val code: Int,
        val rawMessage: String,
        val friendlyMessage: String,
        val isExpiredCode: Boolean = false,
    ) : TelegramActionResult
}
