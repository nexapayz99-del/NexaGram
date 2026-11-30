package com.example.data.telegram

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.data.local.TelegramAccountDao
import com.example.data.local.TelegramAccountEntity
import com.example.data.preferences.VisibilityRule
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.AuthenticationCodeType
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeCall
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeFlashCall
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeFragment
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeMissedCall
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSms
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeTelegramMessage
import dev.g000sha256.tdl.dto.AuthorizationState
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateClosing
import dev.g000sha256.tdl.dto.AuthorizationStateLoggingOut
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitRegistration
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.ChatNotificationSettings
import dev.g000sha256.tdl.dto.ChatPosition
import dev.g000sha256.tdl.dto.ChatTypeBasicGroup
import dev.g000sha256.tdl.dto.ChatTypePrivate
import dev.g000sha256.tdl.dto.ChatTypeSecret
import dev.g000sha256.tdl.dto.ChatTypeSupergroup
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.ConnectionStateConnecting
import dev.g000sha256.tdl.dto.ConnectionStateConnectingToProxy
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.ConnectionStateUpdating
import dev.g000sha256.tdl.dto.ConnectionStateWaitingForNetwork
import dev.g000sha256.tdl.dto.DraftMessage
import dev.g000sha256.tdl.dto.DraftMessageContentText
import dev.g000sha256.tdl.dto.File as TdFile
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.GroupCall
import dev.g000sha256.tdl.dto.GroupCallParticipant
import dev.g000sha256.tdl.dto.InputDocument
import dev.g000sha256.tdl.dto.InputFileLocal
import dev.g000sha256.tdl.dto.InputMessageDocument
import dev.g000sha256.tdl.dto.InputMessagePhoto
import dev.g000sha256.tdl.dto.InputMessageReplyToMessage
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.InputMessageVideo
import dev.g000sha256.tdl.dto.InputMessageVoiceNote
import dev.g000sha256.tdl.dto.InputPhoto
import dev.g000sha256.tdl.dto.InputVideo
import dev.g000sha256.tdl.dto.InputVoiceNote
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageAnimation
import dev.g000sha256.tdl.dto.MessageAudio
import dev.g000sha256.tdl.dto.MessageContent
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessageReplyToMessage
import dev.g000sha256.tdl.dto.MessageSender
import dev.g000sha256.tdl.dto.MessageSenderChat
import dev.g000sha256.tdl.dto.MessageSenderUser
import dev.g000sha256.tdl.dto.MessageSticker
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.MessageVideo
import dev.g000sha256.tdl.dto.MessageVoiceNote
import dev.g000sha256.tdl.dto.PhoneNumberAuthenticationSettings
import dev.g000sha256.tdl.dto.ReactionTypeEmoji
import dev.g000sha256.tdl.dto.ResendCodeReasonUserRequest
import dev.g000sha256.tdl.dto.User
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleAllowAll
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleAllowContacts
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleRestrictAll
import dev.g000sha256.tdl.dto.UserPrivacySettingRules
import dev.g000sha256.tdl.dto.UserPrivacySettingShowLinkInForwardedMessages
import dev.g000sha256.tdl.dto.UserPrivacySettingShowProfilePhoto
import dev.g000sha256.tdl.dto.UserPrivacySettingShowStatus
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Real Telegram TDLib engine using official TDLib native binaries via dev.g000sha256:tdl-coroutines.
 * - Never prints phone numbers, OTP codes, 2FA passwords, API hashes, or DB encryption keys.
 * - Enforces log verbosity 0 (fatal only).
 * - Isolates each multi-account slot with canonical path confinement & Android Keystore AES-256-GCM keys.
 */
class TdLibEngine(
    private val context: Context,
    private val accountDao: TelegramAccountDao,
    private val keyStore: TdLibKeyStore,
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()

    private var activeClient: TdlClient? = null
    private var collectorJob: Job? = null
    private var activeSlotId: Long? = null
    private var activeUserAvatarFileId: Int? = null

    private val rawChats = ConcurrentHashMap<Long, TelegramChatItem>()
    private val rawNotificationSettings = ConcurrentHashMap<Long, ChatNotificationSettings>()
    private val avatarFileToChatIds = ConcurrentHashMap<Int, MutableSet<Long>>()
    private val mediaFileToChatMessage = ConcurrentHashMap<Int, Pair<Long, Long>>()
    private val userNameCache = ConcurrentHashMap<Long, String>()
    private val groupCallParticipantsMap = ConcurrentHashMap<Int, MutableMap<String, TelegramVoiceParticipant>>()

    val accountsFlow: Flow<List<TelegramAccountEntity>> = accountDao.observeAll()

    private val _activeSlotIdFlow = MutableStateFlow<Long?>(null)
    val activeSlotIdFlow: StateFlow<Long?> = _activeSlotIdFlow.asStateFlow()

    private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
    val authState: StateFlow<TelegramAuthState> = _authState.asStateFlow()

    private val _connectionStatus = MutableStateFlow(TelegramConnectionStatus.OFFLINE)
    val connectionStatus: StateFlow<TelegramConnectionStatus> = _connectionStatus.asStateFlow()

    private val _currentUser = MutableStateFlow<TelegramUserSummary?>(null)
    val currentUser: StateFlow<TelegramUserSummary?> = _currentUser.asStateFlow()

    private val _chats = MutableStateFlow<List<TelegramChatItem>>(emptyList())
    val chats: StateFlow<List<TelegramChatItem>> = _chats.asStateFlow()

    private val _messagesByChat = MutableStateFlow<Map<Long, List<TelegramMessageItem>>>(emptyMap())

    private val _trackedFiles = MutableStateFlow<Map<Int, TelegramFileTransfer>>(emptyMap())
    val trackedFiles: StateFlow<Map<Int, TelegramFileTransfer>> = _trackedFiles.asStateFlow()

    private val _activeGroupCalls = MutableStateFlow<Map<Int, TelegramVoiceCallSnapshot>>(emptyMap())
    val activeGroupCalls: StateFlow<Map<Int, TelegramVoiceCallSnapshot>> = _activeGroupCalls.asStateFlow()

    private val _isSyncingChats = MutableStateFlow(false)
    val isSyncingChats: StateFlow<Boolean> = _isSyncingChats.asStateFlow()

    init {
        engineScope.launch {
            bootstrapActiveAccount()
        }
    }

    fun observeChat(chatId: Long): Flow<TelegramChatItem?> =
        chats.map { list -> list.firstOrNull { it.chatId == chatId } }

    fun observeMessages(chatId: Long): Flow<List<TelegramMessageItem>> =
        _messagesByChat.map { map -> map[chatId].orEmpty() }

    fun observeGroupCall(groupCallId: Int): Flow<TelegramVoiceCallSnapshot?> =
        activeGroupCalls.map { it[groupCallId] }

    suspend fun bootstrapActiveAccount() {
        lifecycleMutex.withLock {
            val credentials = TdLibCredentialsProvider.load()
            if (!credentials.isValid) {
                _authState.value = TelegramAuthState.CredentialsMissing
                _connectionStatus.value = TelegramConnectionStatus.OFFLINE
                return
            }

            val existingActive = accountDao.getActiveAccount()
            val slot = if (existingActive != null) {
                existingActive
            } else {
                val all = accountDao.getAllSnapshot()
                if (all.isNotEmpty()) {
                    accountDao.setActiveSlot(all.first().slotId)
                    all.first().copy(isActive = true)
                } else {
                    val newId = accountDao.insert(TelegramAccountEntity(isActive = true))
                    TelegramAccountEntity(slotId = newId, isActive = true)
                }
            }
            startClientForSlotLocked(slot.slotId, credentials)
        }
    }

    suspend fun retryInitialization() {
        bootstrapActiveAccount()
    }

    suspend fun switchToAccount(slotId: Long) {
        lifecycleMutex.withLock {
            if (activeSlotId == slotId && activeClient != null) return
            val credentials = TdLibCredentialsProvider.load()
            if (!credentials.isValid) {
                _authState.value = TelegramAuthState.CredentialsMissing
                return
            }
            tearDownClientLocked()
            accountDao.setActiveSlot(slotId)
            startClientForSlotLocked(slotId, credentials)
        }
    }

    suspend fun addNewAccountSlot(): Long = lifecycleMutex.withLock {
        val credentials = TdLibCredentialsProvider.load()
        tearDownClientLocked()
        val newSlotId = accountDao.insert(TelegramAccountEntity(isActive = false))
        accountDao.setActiveSlot(newSlotId)
        if (credentials.isValid) {
            startClientForSlotLocked(newSlotId, credentials)
        } else {
            activeSlotId = newSlotId
            _activeSlotIdFlow.value = newSlotId
            _authState.value = TelegramAuthState.CredentialsMissing
        }
        newSlotId
    }

    suspend fun logOutActiveAccount(): TelegramActionResult = lifecycleMutex.withLock {
        val client = activeClient
        val currentSlot = activeSlotId
        _authState.value = TelegramAuthState.LoggingOut

        val logoutResult = client?.logOut()
        tearDownClientLocked()

        if (currentSlot != null) {
            deleteSlotStorage(currentSlot)
            keyStore.deleteDatabaseKey(currentSlot)
            accountDao.deleteSlot(currentSlot)
        }

        val remaining = accountDao.getAllSnapshot()
        val credentials = TdLibCredentialsProvider.load()
        val nextSlotId = if (remaining.isNotEmpty()) {
            val target = remaining.first().slotId
            accountDao.setActiveSlot(target)
            target
        } else {
            val fresh = accountDao.insert(TelegramAccountEntity(isActive = true))
            accountDao.setActiveSlot(fresh)
            fresh
        }

        if (credentials.isValid) {
            startClientForSlotLocked(nextSlotId, credentials)
        } else {
            activeSlotId = nextSlotId
            _activeSlotIdFlow.value = nextSlotId
            _authState.value = TelegramAuthState.CredentialsMissing
        }

        return when (logoutResult) {
            is TdlResult.Failure -> mapFailure(logoutResult.code, logoutResult.message)
            else -> TelegramActionResult.Success
        }
    }

    suspend fun wipeAllLocalSessions() = lifecycleMutex.withLock {
        tearDownClientLocked()
        val all = accountDao.getAllSnapshot()
        all.forEach { slot ->
            deleteSlotStorage(slot.slotId)
            keyStore.deleteDatabaseKey(slot.slotId)
            accountDao.deleteSlot(slot.slotId)
        }
        val baseDir = File(context.filesDir, "tdlib")
        if (baseDir.exists()) baseDir.deleteRecursively()
        val fresh = accountDao.insert(TelegramAccountEntity(isActive = true))
        accountDao.setActiveSlot(fresh)
        val credentials = TdLibCredentialsProvider.load()
        if (credentials.isValid) {
            startClientForSlotLocked(fresh, credentials)
        } else {
            activeSlotId = fresh
            _activeSlotIdFlow.value = fresh
            _authState.value = TelegramAuthState.CredentialsMissing
        }
    }

    // --- Authentication ---

    suspend fun submitPhoneNumber(rawPhoneNumber: String): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val normalized = rawPhoneNumber.trim().replace(" ", "").replace("-", "")
        if (normalized.length < 7 || !normalized.startsWith("+")) {
            return TelegramActionResult.Failure(
                code = 400,
                rawMessage = "PHONE_NUMBER_FORMAT",
                friendlyMessage = "Enter your full phone number with international country code (e.g., +15551234567).",
            )
        }
        val settings = PhoneNumberAuthenticationSettings(
            allowFlashCall = false,
            allowMissedCall = false,
            isCurrentPhoneNumber = false,
            hasUnknownPhoneNumber = false,
            allowSmsRetrieverApi = false,
            firebaseAuthenticationSettings = null,
            authenticationTokens = emptyArray(),
        )
        return when (val result = client.setAuthenticationPhoneNumber(normalized, settings)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun submitAuthCode(code: String): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            return TelegramActionResult.Failure(400, "EMPTY_CODE", "Enter the verification code sent by Telegram.")
        }
        return when (val result = client.checkAuthenticationCode(cleaned)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun resendAuthCode(): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        return when (val result = client.resendAuthenticationCode(ResendCodeReasonUserRequest())) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun submitPassword(password: String): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        if (password.isEmpty()) {
            return TelegramActionResult.Failure(400, "EMPTY_PASSWORD", "Enter your Telegram two-step verification password.")
        }
        return when (val result = client.checkAuthenticationPassword(password)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun registerUser(firstName: String, lastName: String): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        if (firstName.isBlank()) {
            return TelegramActionResult.Failure(400, "FIRSTNAME_INVALID", "Enter your first name to complete sign-up.")
        }
        return when (val result = client.registerUser(firstName.trim(), lastName.trim(), false)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun resetToPhoneEntry() {
        lifecycleMutex.withLock {
            val slotId = activeSlotId ?: return
            val credentials = TdLibCredentialsProvider.load()
            if (!credentials.isValid) return
            tearDownClientLocked()
            deleteSlotStorage(slotId)
            keyStore.deleteDatabaseKey(slotId)
            startClientForSlotLocked(slotId, credentials)
        }
    }

    // --- Chat Synchronization & Management ---

    suspend fun syncMainChats(limit: Int = 60) {
        val client = activeClient ?: return
        if (_authState.value !is TelegramAuthState.Ready) return
        _isSyncingChats.value = true
        try {
            client.loadChats(ChatListMain(), limit)
            when (val result = client.getChats(ChatListMain(), limit)) {
                is TdlResult.Success -> {
                    for (chatId in result.result.chatIds) {
                        if (!rawChats.containsKey(chatId)) {
                            when (val chatRes = client.getChat(chatId)) {
                                is TdlResult.Success -> upsertChat(chatRes.result)
                                is TdlResult.Failure -> Unit
                            }
                        }
                    }
                    publishSortedChats()
                }
                is TdlResult.Failure -> Unit
            }
        } finally {
            _isSyncingChats.value = false
        }
    }

    suspend fun toggleChatPinned(chatId: Long, isPinned: Boolean): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        return when (val res = client.toggleChatIsPinned(ChatListMain(), chatId, isPinned)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun toggleChatMuted(chatId: Long, mute: Boolean): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val current = rawNotificationSettings[chatId]
        val updated = ChatNotificationSettings(
            useDefaultMuteFor = false,
            muteFor = if (mute) Int.MAX_VALUE else 0,
            useDefaultSound = current?.useDefaultSound ?: true,
            soundId = current?.soundId ?: 0L,
            useDefaultShowPreview = current?.useDefaultShowPreview ?: true,
            showPreview = current?.showPreview ?: true,
            useDefaultMuteStories = current?.useDefaultMuteStories ?: true,
            muteStories = current?.muteStories ?: false,
            useDefaultStorySound = current?.useDefaultStorySound ?: true,
            storySoundId = current?.storySoundId ?: 0L,
            useDefaultShowStoryPoster = current?.useDefaultShowStoryPoster ?: true,
            showStoryPoster = current?.showStoryPoster ?: true,
            useDefaultDisablePinnedMessageNotifications = current?.useDefaultDisablePinnedMessageNotifications ?: true,
            disablePinnedMessageNotifications = current?.disablePinnedMessageNotifications ?: false,
            useDefaultDisableMentionNotifications = current?.useDefaultDisableMentionNotifications ?: true,
            disableMentionNotifications = current?.disableMentionNotifications ?: false,
        )
        return when (val res = client.setChatNotificationSettings(chatId, updated)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun fetchPreviewMessagesWithoutOpening(chatId: Long, limit: Int = 12): List<TelegramMessageItem> {
        val client = activeClient ?: return emptyList()
        return when (val res = client.getChatHistory(chatId, 0L, 0, limit, false)) {
            is TdlResult.Success -> res.result.messages.mapNotNull { msg -> msg?.let { mapMessage(it, client) } }
            is TdlResult.Failure -> emptyList()
        }
    }

    // --- Messaging Actions ---

    suspend fun openChatAndSyncHistory(chatId: Long, limit: Int = 40): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        client.openChat(chatId)
        val res = loadChatHistory(chatId = chatId, fromMessageId = 0L, limit = limit)
        // Mark visible messages as read honestly when chat is actively opened
        val newestIds = _messagesByChat.value[chatId].orEmpty().take(15).map { it.messageId }.toLongArray()
        if (newestIds.isNotEmpty()) {
            client.viewMessages(chatId, newestIds, null, false)
        }
        return res
    }

    suspend fun loadChatHistory(
        chatId: Long,
        fromMessageId: Long,
        limit: Int = 40,
    ): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        return when (val result = client.getChatHistory(chatId, fromMessageId, 0, limit, false)) {
            is TdlResult.Success -> {
                val mapped = result.result.messages.mapNotNull { msg -> msg?.let { mapMessage(it, client) } }
                mergeMessages(chatId, mapped)
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun searchMessagesInChat(chatId: Long, query: String): List<TelegramMessageItem> {
        val client = activeClient ?: return emptyList()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return when (val res = client.searchChatMessages(chatId, null, trimmed, null, 0L, 0, 30, null)) {
            is TdlResult.Success -> res.result.messages.mapNotNull { msg -> msg?.let { mapMessage(it, client) } }
            is TdlResult.Failure -> emptyList()
        }
    }

    suspend fun saveDraft(chatId: Long, text: String) {
        val client = activeClient ?: return
        val trimmed = text.trim()
        val draft = if (trimmed.isEmpty()) {
            null
        } else {
            DraftMessage(
                replyTo = null,
                date = (System.currentTimeMillis() / 1000L).toInt(),
                content = DraftMessageContentText(FormattedText(trimmed, emptyArray()), null),
                effectId = 0L,
                suggestedPostInfo = null,
            )
        }
        client.setChatDraftMessage(chatId, null, draft)
    }

    suspend fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null,
    ): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return TelegramActionResult.Failure(400, "EMPTY_MESSAGE", "Message cannot be empty.")
        }
        val replyTo = replyToMessageId?.let { InputMessageReplyToMessage(it, null, 0, "") }
        val content = InputMessageText(
            text = FormattedText(text = trimmed, entities = emptyArray()),
            linkPreviewOptions = null,
            clearDraft = true,
        )
        return when (val result = client.sendMessage(chatId, null, replyTo, null, null, content)) {
            is TdlResult.Success -> {
                mergeMessages(chatId, listOf(mapMessage(result.result, client)))
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun editTextMessage(chatId: Long, messageId: Long, newText: String): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return TelegramActionResult.Failure(400, "EMPTY_EDIT", "Edited message cannot be empty.")
        val content = InputMessageText(FormattedText(trimmed, emptyArray()), null, false)
        return when (val result = client.editMessageText(chatId, messageId, null, content)) {
            is TdlResult.Success -> {
                mergeMessages(chatId, listOf(mapMessage(result.result, client)))
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun deleteMessages(chatId: Long, messageIds: LongArray, revoke: Boolean): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        return when (val result = client.deleteMessages(chatId, messageIds, revoke)) {
            is TdlResult.Success -> {
                removeMessagesLocally(chatId, messageIds.toSet())
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun forwardMessage(fromChatId: Long, toChatId: Long, messageId: Long): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        return when (val res = client.forwardMessages(toChatId, null, fromChatId, longArrayOf(messageId), null, false, false)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun togglePinMessage(chatId: Long, messageId: Long, pin: Boolean): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val res = if (pin) {
            client.pinChatMessage(chatId, messageId, disableNotification = true, onlyForSelf = false)
        } else {
            client.unpinChatMessage(chatId, messageId)
        }
        return when (res) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun addEmojiReaction(chatId: Long, messageId: Long, emoji: String): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        return when (val res = client.addMessageReaction(chatId, messageId, ReactionTypeEmoji(emoji), isBig = false, updateRecentReactions = true)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    // --- Real Media Sending & Downloads ---

    suspend fun sendPhotoMessage(
        chatId: Long,
        localPath: String,
        caption: String = "",
        replyToMessageId: Long? = null,
    ): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val replyTo = replyToMessageId?.let { InputMessageReplyToMessage(it, null, 0, "") }
        val inputPhoto = InputPhoto(
            photo = InputFileLocal(localPath),
            thumbnail = null,
            video = null,
            addedStickerFileIds = intArrayOf(),
            width = 0,
            height = 0,
        )
        val content = InputMessagePhoto(
            photo = inputPhoto,
            caption = FormattedText(caption.trim(), emptyArray()),
            showCaptionAboveMedia = false,
            selfDestructType = null,
            hasSpoiler = false,
        )
        return when (val res = client.sendMessage(chatId, null, replyTo, null, null, content)) {
            is TdlResult.Success -> {
                mergeMessages(chatId, listOf(mapMessage(res.result, client)))
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun sendVideoMessage(
        chatId: Long,
        localPath: String,
        caption: String = "",
        replyToMessageId: Long? = null,
    ): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val replyTo = replyToMessageId?.let { InputMessageReplyToMessage(it, null, 0, "") }
        val inputVideo = InputVideo(
            video = InputFileLocal(localPath),
            thumbnail = null,
            cover = null,
            startTimestamp = 0,
            addedStickerFileIds = intArrayOf(),
            duration = 0,
            width = 0,
            height = 0,
            supportsStreaming = true,
        )
        val content = InputMessageVideo(
            video = inputVideo,
            caption = FormattedText(caption.trim(), emptyArray()),
            showCaptionAboveMedia = false,
            selfDestructType = null,
            hasSpoiler = false,
        )
        return when (val res = client.sendMessage(chatId, null, replyTo, null, null, content)) {
            is TdlResult.Success -> {
                mergeMessages(chatId, listOf(mapMessage(res.result, client)))
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun sendDocumentMessage(
        chatId: Long,
        localPath: String,
        caption: String = "",
        replyToMessageId: Long? = null,
    ): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val replyTo = replyToMessageId?.let { InputMessageReplyToMessage(it, null, 0, "") }
        val inputDoc = InputDocument(
            document = InputFileLocal(localPath),
            thumbnail = null,
            disableContentTypeDetection = false,
        )
        val content = InputMessageDocument(
            document = inputDoc,
            caption = FormattedText(caption.trim(), emptyArray()),
        )
        return when (val res = client.sendMessage(chatId, null, replyTo, null, null, content)) {
            is TdlResult.Success -> {
                mergeMessages(chatId, listOf(mapMessage(res.result, client)))
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun sendVoiceNoteMessage(
        chatId: Long,
        localPath: String,
        durationSec: Int,
        replyToMessageId: Long? = null,
    ): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val replyTo = replyToMessageId?.let { InputMessageReplyToMessage(it, null, 0, "") }
        val inputVoice = InputVoiceNote(
            voiceNote = InputFileLocal(localPath),
            duration = durationSec.coerceAtLeast(1),
            waveform = byteArrayOf(),
        )
        val content = InputMessageVoiceNote(
            voiceNote = inputVoice,
            caption = FormattedText("", emptyArray()),
            selfDestructType = null,
        )
        return when (val res = client.sendMessage(chatId, null, replyTo, null, null, content)) {
            is TdlResult.Success -> {
                mergeMessages(chatId, listOf(mapMessage(res.result, client)))
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun downloadMediaFile(
        fileId: Int,
        label: String,
        mediaKind: TelegramMediaKind,
        chatId: Long? = null,
        messageId: Long? = null,
    ): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        if (chatId != null && messageId != null) {
            mediaFileToChatMessage[fileId] = chatId to messageId
        }
        return when (val res = client.downloadFile(fileId, 16, 0L, 0L, false)) {
            is TdlResult.Success -> {
                updateTrackedFile(res.result, label, mediaKind)
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun cancelFileDownload(fileId: Int) {
        activeClient?.cancelDownloadFile(fileId, false)
    }

    suspend fun deleteTdFile(fileId: Int) {
        activeClient?.deleteFile(fileId)
        val updated = _trackedFiles.value.toMutableMap()
        updated.remove(fileId)
        _trackedFiles.value = updated
    }

    // --- Official Telegram Privacy API Sync ---

    suspend fun syncOfficialPrivacyRule(
        setting: OfficialPrivacySetting,
        rule: VisibilityRule,
    ): TelegramActionResult {
        val client = activeClient ?: return TelegramActionResult.Success // Staged locally until signed in
        if (_authState.value !is TelegramAuthState.Ready) return TelegramActionResult.Success

        val tdSetting = when (setting) {
            OfficialPrivacySetting.ONLINE_AND_LAST_SEEN -> UserPrivacySettingShowStatus()
            OfficialPrivacySetting.PROFILE_PHOTO -> UserPrivacySettingShowProfilePhoto()
            OfficialPrivacySetting.FORWARDED_LINKS -> UserPrivacySettingShowLinkInForwardedMessages()
        }
        val tdRule = when (rule) {
            VisibilityRule.EVERYBODY -> UserPrivacySettingRuleAllowAll()
            VisibilityRule.MY_CONTACTS -> UserPrivacySettingRuleAllowContacts()
            VisibilityRule.NOBODY -> UserPrivacySettingRuleRestrictAll()
        }
        return when (val res = client.setUserPrivacySettingRules(tdSetting, UserPrivacySettingRules(arrayOf(tdRule)))) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    // --- Group Voice Call Inspection & Controls ---

    suspend fun inspectGroupCall(groupCallId: Int): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        if (groupCallId <= 0) return TelegramActionResult.Failure(400, "NO_GROUP_CALL", "No active voice chat in this group.")
        return when (val res = client.getGroupCall(groupCallId)) {
            is TdlResult.Success -> {
                upsertGroupCall(res.result)
                client.loadGroupCallParticipants(groupCallId, 50)
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun toggleSelfMuteInGroupCall(groupCallId: Int, isMuted: Boolean): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        val myId = _currentUser.value?.userId ?: return notReadyError()
        return when (val res = client.toggleGroupCallParticipantIsMuted(groupCallId, MessageSenderUser(myId), isMuted)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun leaveGroupCall(groupCallId: Int): TelegramActionResult {
        val client = activeClient ?: return notReadyError()
        return when (val res = client.leaveGroupCall(groupCallId)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(res.code, res.message)
        }
    }

    suspend fun closeChat(chatId: Long) {
        activeClient?.closeChat(chatId)
    }

    // --- Lifecycle & TDLib Update Collectors ---

    private suspend fun startClientForSlotLocked(
        slotId: Long,
        credentials: TdLibCredentials,
    ) {
        activeSlotId = slotId
        _activeSlotIdFlow.value = slotId
        _authState.value = TelegramAuthState.Initializing
        _connectionStatus.value = TelegramConnectionStatus.CONNECTING
        _currentUser.value = null
        rawChats.clear()
        rawNotificationSettings.clear()
        avatarFileToChatIds.clear()
        mediaFileToChatMessage.clear()
        groupCallParticipantsMap.clear()
        _chats.value = emptyList()
        _messagesByChat.value = emptyMap()
        _trackedFiles.value = emptyMap()
        _activeGroupCalls.value = emptyMap()

        val client = try {
            TdlClient.create()
        } catch (t: Throwable) {
            _authState.value = TelegramAuthState.Error(
                code = -2,
                message = "Unable to initialize TDLib native engine: ${t.message ?: "Unknown native error"}",
            )
            _connectionStatus.value = TelegramConnectionStatus.OFFLINE
            return
        }
        activeClient = client

        collectorJob = engineScope.launch {
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.authorizationStateUpdates.collect { update ->
                    handleAuthorizationState(client, slotId, credentials, update.authorizationState)
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.connectionStateUpdates.collect { update ->
                    handleConnectionState(update.state)
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.newChatUpdates.collect { update ->
                    upsertChat(update.chat)
                    publishSortedChats()
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.chatLastMessageUpdates.collect { update ->
                    val existing = rawChats[update.chatId] ?: return@collect
                    val (order, pinned) = extractMainPosition(update.positions, existing.order, existing.isPinned)
                    val lastMsg = update.lastMessage
                    rawChats[update.chatId] = existing.copy(
                        lastMessagePreview = lastMsg?.let(::summarizeMessageContent) ?: existing.lastMessagePreview,
                        lastMessageTimestampSec = lastMsg?.date ?: existing.lastMessageTimestampSec,
                        isOutgoingLastMessage = lastMsg?.isOutgoing ?: existing.isOutgoingLastMessage,
                        order = order,
                        isPinned = pinned,
                    )
                    publishSortedChats()
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.chatReadInboxUpdates.collect { update ->
                    val existing = rawChats[update.chatId] ?: return@collect
                    rawChats[update.chatId] = existing.copy(
                        unreadCount = update.unreadCount,
                        lastReadInboxMessageId = update.lastReadInboxMessageId,
                    )
                    publishSortedChats()
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.chatReadOutboxUpdates.collect { update ->
                    val existing = rawChats[update.chatId] ?: return@collect
                    rawChats[update.chatId] = existing.copy(
                        lastReadOutboxMessageId = update.lastReadOutboxMessageId,
                    )
                    publishSortedChats()
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.chatPositionUpdates.collect { update ->
                    val existing = rawChats[update.chatId] ?: return@collect
                    if (update.position.list is ChatListMain) {
                        rawChats[update.chatId] = existing.copy(
                            order = update.position.order,
                            isPinned = update.position.isPinned,
                        )
                        publishSortedChats()
                    }
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.chatTitleUpdates.collect { update ->
                    val existing = rawChats[update.chatId] ?: return@collect
                    rawChats[update.chatId] = existing.copy(title = update.title)
                    publishSortedChats()
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.chatPhotoUpdates.collect { update ->
                    val existing = rawChats[update.chatId] ?: return@collect
                    val photoFile = update.photo?.small
                    val localPath = validLocalPath(photoFile)
                    rawChats[update.chatId] = existing.copy(
                        avatarFileId = photoFile?.id,
                        avatarLocalPath = localPath,
                    )
                    if (photoFile != null && localPath == null) {
                        trackAndDownloadChatPhoto(client, update.chatId, photoFile)
                    }
                    publishSortedChats()
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.chatDraftMessageUpdates.collect { update ->
                    val existing = rawChats[update.chatId] ?: return@collect
                    val draftText = extractDraftText(update.draftMessage)
                    val (order, pinned) = extractMainPosition(update.positions, existing.order, existing.isPinned)
                    rawChats[update.chatId] = existing.copy(
                        draftText = draftText,
                        order = order,
                        isPinned = pinned,
                    )
                    publishSortedChats()
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.chatNotificationSettingsUpdates.collect { update ->
                    rawNotificationSettings[update.chatId] = update.notificationSettings
                    val existing = rawChats[update.chatId] ?: return@collect
                    rawChats[update.chatId] = existing.copy(
                        isMuted = update.notificationSettings.muteFor > 0,
                    )
                    publishSortedChats()
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.newMessageUpdates.collect { update ->
                    val chatId = update.message.chatId
                    if (_messagesByChat.value.containsKey(chatId)) {
                        mergeMessages(chatId, listOf(mapMessage(update.message, client)))
                    }
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.messageContentUpdates.collect { update ->
                    updateMessageContentLocally(update.chatId, update.messageId, update.newContent)
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.deleteMessagesUpdates.collect { update ->
                    if (update.isPermanent) {
                        removeMessagesLocally(update.chatId, update.messageIds.toSet())
                    }
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.groupCallUpdates.collect { update ->
                    upsertGroupCall(update.groupCall)
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.groupCallParticipantUpdates.collect { update ->
                    upsertGroupCallParticipant(client, update.groupCallId, update.participant)
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.fileUpdates.collect { update ->
                    handleFileUpdate(slotId, update.file)
                }
            }
        }

        // Strict logging hygiene: fatal only (0) so auth tokens, phone numbers, or codes are never logged
        client.setLogVerbosityLevel(0)
    }

    private suspend fun tearDownClientLocked() {
        collectorJob?.cancel()
        collectorJob = null
        activeUserAvatarFileId = null
        val previous = activeClient
        activeClient = null
        if (previous != null) {
            runCatching { previous.close() }
        }
        rawChats.clear()
        rawNotificationSettings.clear()
        avatarFileToChatIds.clear()
        mediaFileToChatMessage.clear()
        groupCallParticipantsMap.clear()
        _chats.value = emptyList()
        _messagesByChat.value = emptyMap()
        _trackedFiles.value = emptyMap()
        _activeGroupCalls.value = emptyMap()
        _currentUser.value = null
    }

    private suspend fun handleAuthorizationState(
        client: TdlClient,
        slotId: Long,
        credentials: TdLibCredentials,
        state: AuthorizationState,
    ) {
        when (state) {
            is AuthorizationStateWaitTdlibParameters -> {
                _authState.value = TelegramAuthState.Initializing
                val dbDir = resolveSlotDirectory(slotId, "db")
                val filesDir = resolveSlotDirectory(slotId, "files")
                val dbKey = keyStore.getOrCreateDatabaseKey(slotId)
                val result = client.setTdlibParameters(
                    useTestDc = false,
                    databaseDirectory = dbDir.absolutePath,
                    filesDirectory = filesDir.absolutePath,
                    databaseEncryptionKey = dbKey,
                    useFileDatabase = true,
                    useChatInfoDatabase = true,
                    useMessageDatabase = true,
                    useSecretChats = true,
                    apiId = credentials.apiId,
                    apiHash = credentials.apiHash,
                    systemLanguageCode = Locale.getDefault().language.ifBlank { "en" },
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    systemVersion = "Android ${Build.VERSION.RELEASE}",
                    applicationVersion = BuildConfig.VERSION_NAME,
                )
                if (result is TdlResult.Failure) {
                    _authState.value = TelegramAuthState.Error(
                        code = result.code,
                        message = mapFailure(result.code, result.message).friendlyMessage,
                    )
                }
            }

            is AuthorizationStateWaitPhoneNumber -> _authState.value = TelegramAuthState.WaitPhoneNumber

            is AuthorizationStateWaitCode -> {
                val info = state.codeInfo
                val (length, deliveryDesc) = describeCodeType(info.type)
                _authState.value = TelegramAuthState.WaitCode(
                    maskedPhone = maskPhoneNumber(info.phoneNumber),
                    codeLength = length,
                    deliveryDescription = deliveryDesc,
                    timeoutSeconds = info.timeout,
                    hasNextDeliveryMethod = info.nextType != null,
                )
            }

            is AuthorizationStateWaitPassword -> {
                _authState.value = TelegramAuthState.WaitPassword(
                    passwordHint = state.passwordHint,
                    hasRecoveryEmail = state.hasRecoveryEmailAddress,
                    recoveryEmailPattern = state.recoveryEmailAddressPattern,
                )
            }

            is AuthorizationStateWaitRegistration -> _authState.value = TelegramAuthState.WaitRegistration

            is AuthorizationStateReady -> {
                val userSummary = fetchAndPersistCurrentUser(client, slotId)
                _currentUser.value = userSummary
                _authState.value = TelegramAuthState.Ready(userSummary)
                engineScope.launch { syncMainChats(limit = 60) }
            }

            is AuthorizationStateLoggingOut -> _authState.value = TelegramAuthState.LoggingOut
            is AuthorizationStateClosing -> _connectionStatus.value = TelegramConnectionStatus.OFFLINE
            is AuthorizationStateClosed -> {
                _authState.value = TelegramAuthState.Closed
                _connectionStatus.value = TelegramConnectionStatus.OFFLINE
            }
            else -> Unit
        }
    }

    private fun handleConnectionState(state: ConnectionState) {
        _connectionStatus.value = when (state) {
            is ConnectionStateWaitingForNetwork -> TelegramConnectionStatus.WAITING_FOR_NETWORK
            is ConnectionStateConnectingToProxy -> TelegramConnectionStatus.CONNECTING_TO_PROXY
            is ConnectionStateConnecting -> TelegramConnectionStatus.CONNECTING
            is ConnectionStateUpdating -> TelegramConnectionStatus.UPDATING
            is ConnectionStateReady -> TelegramConnectionStatus.READY
            else -> TelegramConnectionStatus.OFFLINE
        }
    }

    private suspend fun fetchAndPersistCurrentUser(
        client: TdlClient,
        slotId: Long,
    ): TelegramUserSummary? {
        return when (val meResult = client.getMe()) {
            is TdlResult.Success -> {
                val user: User = meResult.result
                val displayName = listOf(user.firstName, user.lastName)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Telegram User" }
                val username = user.usernames?.editableUsername
                    ?.takeIf { it.isNotBlank() }
                    ?: user.usernames?.activeUsernames?.firstOrNull().orEmpty()
                val maskedPhone = maskPhoneNumber(user.phoneNumber)
                val photoFile = user.profilePhoto?.small
                val avatarPath = validLocalPath(photoFile)
                activeUserAvatarFileId = photoFile?.id

                if (photoFile != null && avatarPath == null && photoFile.local.canBeDownloaded) {
                    engineScope.launch { client.downloadFile(photoFile.id, 4, 0L, 0L, false) }
                }

                userNameCache[user.id] = displayName
                accountDao.updateProfile(
                    slotId = slotId,
                    telegramUserId = user.id,
                    displayName = displayName,
                    username = username,
                    maskedPhone = maskedPhone,
                    avatarLocalPath = avatarPath,
                )

                TelegramUserSummary(
                    userId = user.id,
                    displayName = displayName,
                    username = username,
                    maskedPhone = maskedPhone,
                    avatarLocalPath = avatarPath,
                )
            }
            is TdlResult.Failure -> null
        }
    }

    private fun upsertChat(chat: Chat) {
        val kind = when (val type = chat.type) {
            is ChatTypePrivate -> TelegramChatKind.PRIVATE
            is ChatTypeSecret -> TelegramChatKind.SECRET
            is ChatTypeBasicGroup -> TelegramChatKind.GROUP
            is ChatTypeSupergroup -> if (type.isChannel) TelegramChatKind.CHANNEL else TelegramChatKind.GROUP
            else -> TelegramChatKind.PRIVATE
        }
        val (order, pinned) = extractMainPosition(chat.positions, 0L, false)
        val photoFile = chat.photo?.small
        val localAvatarPath = validLocalPath(photoFile)
        val lastMsg = chat.lastMessage
        rawNotificationSettings[chat.id] = chat.notificationSettings

        val item = TelegramChatItem(
            chatId = chat.id,
            title = chat.title.ifBlank { "Untitled Chat" },
            kind = kind,
            lastMessagePreview = lastMsg?.let(::summarizeMessageContent) ?: "No messages yet",
            lastMessageTimestampSec = lastMsg?.date ?: 0,
            unreadCount = chat.unreadCount,
            isPinned = pinned,
            isMuted = chat.notificationSettings.muteFor > 0,
            draftText = extractDraftText(chat.draftMessage),
            order = order,
            avatarFileId = photoFile?.id,
            avatarLocalPath = localAvatarPath,
            hasProtectedContent = chat.hasProtectedContent,
            isMarkedAsUnread = chat.isMarkedAsUnread,
            isOutgoingLastMessage = lastMsg?.isOutgoing ?: false,
            lastReadInboxMessageId = chat.lastReadInboxMessageId,
            lastReadOutboxMessageId = chat.lastReadOutboxMessageId,
            activeGroupCallId = chat.videoChat.groupCallId,
        )
        rawChats[chat.id] = item

        if (photoFile != null && localAvatarPath == null) {
            activeClient?.let { trackAndDownloadChatPhoto(it, chat.id, photoFile) }
        }
    }

    private fun trackAndDownloadChatPhoto(client: TdlClient, chatId: Long, file: TdFile) {
        if (!file.local.canBeDownloaded) return
        avatarFileToChatIds.computeIfAbsent(file.id) { ConcurrentHashMap.newKeySet() }.add(chatId)
        engineScope.launch { client.downloadFile(file.id, 2, 0L, 0L, false) }
    }

    private suspend fun handleFileUpdate(slotId: Long, file: TdFile) {
        // Update Download Manager tracked transfers
        val existingTracked = _trackedFiles.value[file.id]
        if (existingTracked != null || file.local.isDownloadingActive) {
            updateTrackedFile(
                file = file,
                label = existingTracked?.label ?: "File #${file.id}",
                mediaKind = existingTracked?.mediaKind ?: TelegramMediaKind.DOCUMENT,
            )
        }

        val localPath = validLocalPath(file) ?: return

        // Update any open chat message referencing this media file
        mediaFileToChatMessage[file.id]?.let { (chatId, msgId) ->
            val currentMap = _messagesByChat.value.toMutableMap()
            val list = currentMap[chatId]
            if (list != null) {
                currentMap[chatId] = list.map { msg ->
                    if (msg.messageId == msgId) msg.copy(mediaLocalPath = localPath) else msg
                }
                _messagesByChat.value = currentMap
            }
        }

        // Update chat avatars
        val affectedChats = avatarFileToChatIds.remove(file.id)
        if (!affectedChats.isNullOrEmpty()) {
            var changed = false
            for (chatId in affectedChats) {
                val existing = rawChats[chatId]
                if (existing != null && existing.avatarLocalPath != localPath) {
                    rawChats[chatId] = existing.copy(avatarLocalPath = localPath)
                    changed = true
                }
            }
            if (changed) publishSortedChats()
        }

        // Update active user profile avatar
        if (activeUserAvatarFileId == file.id) {
            accountDao.updateAvatarPath(slotId, localPath)
            val current = _currentUser.value
            if (current != null) {
                val updated = current.copy(avatarLocalPath = localPath)
                _currentUser.value = updated
                if (_authState.value is TelegramAuthState.Ready) {
                    _authState.value = TelegramAuthState.Ready(updated)
                }
            }
        }
    }

    private fun updateTrackedFile(file: TdFile, label: String, mediaKind: TelegramMediaKind) {
        val transfer = TelegramFileTransfer(
            fileId = file.id,
            label = label,
            mediaKind = mediaKind,
            expectedSize = file.expectedSize.coerceAtLeast(file.size),
            downloadedSize = file.local.downloadedSize,
            isDownloadingActive = file.local.isDownloadingActive,
            isCompleted = file.local.isDownloadingCompleted,
            localPath = validLocalPath(file),
        )
        val updated = _trackedFiles.value.toMutableMap()
        updated[file.id] = transfer
        _trackedFiles.value = updated
    }

    private fun upsertGroupCall(call: GroupCall) {
        val participants = groupCallParticipantsMap[call.id]?.values?.toList().orEmpty()
        val snapshot = TelegramVoiceCallSnapshot(
            groupCallId = call.id,
            title = call.title.ifBlank { "Group Voice Chat" },
            isActive = call.isActive,
            isJoined = call.isJoined,
            participantCount = call.participantCount,
            participants = participants,
        )
        val updated = _activeGroupCalls.value.toMutableMap()
        updated[call.id] = snapshot
        _activeGroupCalls.value = updated
    }

    private suspend fun upsertGroupCallParticipant(
        client: TdlClient,
        groupCallId: Int,
        participant: GroupCallParticipant,
    ) {
        val (key, name) = resolveSenderIdentity(client, participant.participantId)
        val item = TelegramVoiceParticipant(
            participantKey = key,
            displayName = name,
            isCurrentUser = participant.isCurrentUser,
            isSpeaking = participant.isSpeaking,
            isMutedForAll = participant.isMutedForAllUsers,
            isMutedBySelf = participant.isMutedForCurrentUser,
            isHandRaised = participant.isHandRaised,
            volumePercent = (participant.volumeLevel / 100).coerceIn(0, 200),
        )
        val map = groupCallParticipantsMap.computeIfAbsent(groupCallId) { ConcurrentHashMap() }
        map[key] = item
        val existingCall = _activeGroupCalls.value[groupCallId]
        if (existingCall != null) {
            val updated = _activeGroupCalls.value.toMutableMap()
            updated[groupCallId] = existingCall.copy(participants = map.values.toList())
            _activeGroupCalls.value = updated
        }
    }

    private fun publishSortedChats() {
        val sorted = rawChats.values
            .filter { it.order > 0L || it.lastMessageTimestampSec > 0 }
            .sortedWith(
                compareByDescending<TelegramChatItem> { it.order }
                    .thenByDescending { it.lastMessageTimestampSec }
                    .thenBy { it.chatId }
            )
        _chats.value = sorted
    }

    private suspend fun mapMessage(message: Message, client: TdlClient): TelegramMessageItem {
        val (_, senderLabel) = resolveSenderIdentity(client, message.senderId, fallbackOutgoing = message.isOutgoing)
        val senderUserId = (message.senderId as? MessageSenderUser)?.userId
        val mediaDetails = extractMediaDetails(message.content)
        val replyToMsgId = (message.replyTo as? MessageReplyToMessage)?.messageId
        val reactions = message.interactionInfo?.reactions?.reactions?.mapNotNull { reaction ->
            val emoji = (reaction.type as? ReactionTypeEmoji)?.emoji ?: return@mapNotNull null
            TelegramReactionSummary(emoji = emoji, count = reaction.totalCount, isChosen = reaction.isChosen)
        }.orEmpty()

        if (mediaDetails.fileId != null) {
            mediaFileToChatMessage[mediaDetails.fileId] = message.chatId to message.id
        }

        return TelegramMessageItem(
            messageId = message.id,
            chatId = message.chatId,
            senderLabel = senderLabel,
            senderUserId = senderUserId,
            isOutgoing = message.isOutgoing,
            text = mediaDetails.text,
            mediaKind = mediaDetails.kind,
            mediaBadge = mediaDetails.badge,
            mediaFileId = mediaDetails.fileId,
            mediaLocalPath = mediaDetails.localPath,
            mediaFileName = mediaDetails.fileName,
            mediaDurationSec = mediaDetails.durationSec,
            mediaFileSizeBytes = mediaDetails.sizeBytes,
            replyToMessageId = replyToMsgId,
            isPinned = message.isPinned,
            isEdited = message.editDate > 0,
            timestampSec = message.date,
            canBeSaved = message.canBeSaved,
            isSelfDestructing = message.selfDestructType != null,
            reactions = reactions,
        )
    }

    private suspend fun resolveSenderIdentity(
        client: TdlClient,
        sender: MessageSender,
        fallbackOutgoing: Boolean = false,
    ): Pair<String, String> = when (sender) {
        is MessageSenderUser -> {
            val cached = userNameCache[sender.userId]
            val resolved = cached ?: when (val userRes = client.getUser(sender.userId)) {
                is TdlResult.Success -> {
                    val u = userRes.result
                    listOf(u.firstName, u.lastName)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .ifBlank { "User" }
                        .also { userNameCache[sender.userId] = it }
                }
                is TdlResult.Failure -> if (fallbackOutgoing) "You" else "Contact"
            }
            "u_${sender.userId}" to resolved
        }
        is MessageSenderChat -> {
            val title = rawChats[sender.chatId]?.title ?: "Channel"
            "c_${sender.chatId}" to title
        }
        else -> "unknown" to if (fallbackOutgoing) "You" else "Telegram"
    }

    private fun mergeMessages(chatId: Long, incoming: List<TelegramMessageItem>) {
        if (incoming.isEmpty()) return
        val currentMap = _messagesByChat.value.toMutableMap()
        val combined = LinkedHashMap<Long, TelegramMessageItem>()
        currentMap[chatId].orEmpty().forEach { combined[it.messageId] = it }
        incoming.forEach { combined[it.messageId] = it }
        currentMap[chatId] = combined.values.sortedByDescending { it.messageId }
        _messagesByChat.value = currentMap
    }

    private fun updateMessageContentLocally(chatId: Long, messageId: Long, newContent: MessageContent) {
        val currentMap = _messagesByChat.value.toMutableMap()
        val list = currentMap[chatId] ?: return
        val details = extractMediaDetails(newContent)
        currentMap[chatId] = list.map { msg ->
            if (msg.messageId == messageId) {
                msg.copy(
                    text = details.text,
                    mediaKind = details.kind,
                    mediaBadge = details.badge,
                    mediaFileId = details.fileId,
                    mediaLocalPath = details.localPath,
                    mediaFileName = details.fileName,
                    isEdited = true,
                )
            } else {
                msg
            }
        }
        _messagesByChat.value = currentMap
    }

    private fun removeMessagesLocally(chatId: Long, removedIds: Set<Long>) {
        val currentMap = _messagesByChat.value.toMutableMap()
        val list = currentMap[chatId] ?: return
        currentMap[chatId] = list.filterNot { it.messageId in removedIds }
        _messagesByChat.value = currentMap
    }

    private fun extractMainPosition(
        positions: Array<ChatPosition>,
        fallbackOrder: Long,
        fallbackPinned: Boolean,
    ): Pair<Long, Boolean> {
        val main = positions.firstOrNull { it.list is ChatListMain }
        return if (main != null) main.order to main.isPinned else fallbackOrder to fallbackPinned
    }

    private fun extractDraftText(draft: DraftMessage?): String? {
        val textContent = draft?.content as? DraftMessageContentText ?: return null
        return textContent.text.text.takeIf { it.isNotBlank() }
    }

    private fun resolveSlotDirectory(slotId: Long, subDir: String): File {
        require(slotId > 0L) { "Invalid account slot ID" }
        val baseDir = File(context.filesDir, "tdlib").apply { mkdirs() }
        val target = File(baseDir, "slot_$slotId/$subDir")
        val canonicalBase = baseDir.canonicalPath + File.separator
        require(target.canonicalPath.startsWith(canonicalBase)) { "Slot directory escaped base path" }
        target.mkdirs()
        return target
    }

    private fun deleteSlotStorage(slotId: Long) {
        val baseDir = File(context.filesDir, "tdlib")
        val slotDir = File(baseDir, "slot_$slotId")
        val canonicalBase = baseDir.canonicalPath + File.separator
        if (slotDir.canonicalPath.startsWith(canonicalBase) && slotDir.exists()) {
            slotDir.deleteRecursively()
        }
    }

    private fun validLocalPath(file: TdFile?): String? {
        val local = file?.local ?: return null
        return if (local.isDownloadingCompleted && local.path.isNotBlank() && File(local.path).exists()) {
            local.path
        } else {
            null
        }
    }

    private data class ExtractedMedia(
        val text: String,
        val kind: TelegramMediaKind,
        val badge: String?,
        val fileId: Int? = null,
        val localPath: String? = null,
        val fileName: String? = null,
        val durationSec: Int = 0,
        val sizeBytes: Long = 0L,
    )

    private fun extractMediaDetails(content: MessageContent): ExtractedMedia = when (content) {
        is MessageText -> ExtractedMedia(
            text = content.text.text,
            kind = TelegramMediaKind.NONE,
            badge = null,
        )
        is MessagePhoto -> {
            val bestSize = content.photo.sizes.maxByOrNull { it.width * it.height }
            val file = bestSize?.photo
            ExtractedMedia(
                text = content.caption.text,
                kind = TelegramMediaKind.PHOTO,
                badge = "Photo",
                fileId = file?.id,
                localPath = validLocalPath(file),
                sizeBytes = file?.expectedSize ?: 0L,
            )
        }
        is MessageVideo -> {
            val file = content.video.video
            ExtractedMedia(
                text = content.caption.text,
                kind = TelegramMediaKind.VIDEO,
                badge = "Video",
                fileId = file.id,
                localPath = validLocalPath(file),
                fileName = content.video.fileName.ifBlank { "Video" },
                durationSec = content.video.duration,
                sizeBytes = file.expectedSize,
            )
        }
        is MessageDocument -> {
            val file = content.document.document
            ExtractedMedia(
                text = content.caption.text,
                kind = TelegramMediaKind.DOCUMENT,
                badge = "Document",
                fileId = file.id,
                localPath = validLocalPath(file),
                fileName = content.document.fileName.ifBlank { "Document" },
                sizeBytes = file.expectedSize,
            )
        }
        is MessageVoiceNote -> {
            val file = content.voiceNote.voice
            ExtractedMedia(
                text = content.caption.text,
                kind = TelegramMediaKind.VOICE,
                badge = "Voice (${content.voiceNote.duration}s)",
                fileId = file.id,
                localPath = validLocalPath(file),
                durationSec = content.voiceNote.duration,
                sizeBytes = file.expectedSize,
            )
        }
        is MessageAudio -> {
            val file = content.audio.audio
            val title = listOf(content.audio.performer, content.audio.title)
                .filter { it.isNotBlank() }
                .joinToString(" — ")
                .ifBlank { content.audio.fileName.ifBlank { "Audio" } }
            ExtractedMedia(
                text = content.caption.text,
                kind = TelegramMediaKind.AUDIO,
                badge = "Audio",
                fileId = file.id,
                localPath = validLocalPath(file),
                fileName = title,
                durationSec = content.audio.duration,
                sizeBytes = file.expectedSize,
            )
        }
        is MessageSticker -> ExtractedMedia(
            text = content.sticker.emoji,
            kind = TelegramMediaKind.STICKER,
            badge = "Sticker",
        )
        is MessageAnimation -> {
            val file = content.animation.animation
            ExtractedMedia(
                text = content.caption.text,
                kind = TelegramMediaKind.ANIMATION,
                badge = "GIF",
                fileId = file.id,
                localPath = validLocalPath(file),
                sizeBytes = file.expectedSize,
            )
        }
        else -> ExtractedMedia(
            text = "",
            kind = TelegramMediaKind.NONE,
            badge = content::class.simpleName?.removePrefix("Message"),
        )
    }

    private fun summarizeMessageContent(message: Message): String {
        val d = extractMediaDetails(message.content)
        return when {
            d.badge != null && d.text.isNotBlank() -> "${d.badge} · ${d.text}"
            d.badge != null && !d.fileName.isNullOrBlank() -> "${d.badge} · ${d.fileName}"
            d.badge != null -> d.badge
            d.text.isNotBlank() -> d.text
            else -> "Message"
        }
    }

    private fun describeCodeType(type: AuthenticationCodeType): Pair<Int, String> = when (type) {
        is AuthenticationCodeTypeTelegramMessage -> type.length to "Sent via Telegram app message"
        is AuthenticationCodeTypeSms -> type.length to "Sent via SMS"
        is AuthenticationCodeTypeCall -> type.length to "Delivered via automated phone call"
        is AuthenticationCodeTypeFlashCall -> 5 to "Delivered via flash call"
        is AuthenticationCodeTypeMissedCall -> type.length to "Last digits of missed call (${type.phoneNumberPrefix}…)"
        is AuthenticationCodeTypeFragment -> type.length to "Delivered via Fragment"
        else -> 5 to "Sent by Telegram"
    }

    private fun notReadyError(): TelegramActionResult.Failure = TelegramActionResult.Failure(
        code = -1,
        rawMessage = "CLIENT_NOT_READY",
        friendlyMessage = "Telegram engine is not connected yet.",
    )

    private fun mapFailure(code: Int, message: String): TelegramActionResult.Failure {
        val upper = message.uppercase(Locale.US)
        val isExpired = upper.contains("PHONE_CODE_EXPIRED")
        val friendly = when {
            upper.contains("PHONE_NUMBER_INVALID") ->
                "That phone number is invalid. Include your international country code (e.g., +1…)."
            upper.contains("PHONE_NUMBER_BANNED") ->
                "This phone number is restricted by Telegram."
            upper.contains("PHONE_CODE_INVALID") ->
                "Incorrect verification code. Double-check the digits and try again."
            upper.contains("PHONE_CODE_EXPIRED") ->
                "Verification code expired. Tap Resend Code or re-enter your phone number."
            upper.contains("PASSWORD_HASH_INVALID") ->
                "Incorrect two-step verification password. Please try again."
            upper.contains("FLOOD_WAIT") ->
                "Too many attempts. Telegram requires waiting before retrying ($message)."
            upper.contains("API_ID_INVALID") || upper.contains("API_ID_PUBLISHED_FLOOD") ->
                "Telegram rejected the configured API ID / API Hash. Verify your Secrets panel values from my.telegram.org."
            else -> message.ifBlank { "Telegram returned error code $code." }
        }
        return TelegramActionResult.Failure(code, message, friendly, isExpired)
    }

    private fun maskPhoneNumber(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.length <= 4) return cleaned
        val prefix = if (cleaned.startsWith("+")) cleaned.take(3) else "+${cleaned.take(2)}"
        val suffix = cleaned.takeLast(2)
        return "$prefix •••• ••$suffix"
    }
}
