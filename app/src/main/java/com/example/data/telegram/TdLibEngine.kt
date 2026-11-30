package com.example.data.telegram

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.data.local.TelegramAccountDao
import com.example.data.local.TelegramAccountEntity
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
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
import dev.g000sha256.tdl.dto.File as TdFile
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageAnimation
import dev.g000sha256.tdl.dto.MessageAudio
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessageSenderChat
import dev.g000sha256.tdl.dto.MessageSenderUser
import dev.g000sha256.tdl.dto.MessageSticker
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.MessageVideo
import dev.g000sha256.tdl.dto.MessageVoiceNote
import dev.g000sha256.tdl.dto.PhoneNumberAuthenticationSettings
import dev.g000sha256.tdl.dto.ResendCodeReasonUserRequest
import dev.g000sha256.tdl.dto.User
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
 * Security guarantees:
 * - Never prints phone numbers, OTP codes, 2FA passwords, API hashes, or DB keys to logs.
 * - Sets TDLib log verbosity to 0 (fatal only).
 * - Isolates each account slot in its own encrypted directory using Android Keystore AES-GCM keys.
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
    private val avatarFileToChatIds = ConcurrentHashMap<Int, MutableSet<Long>>()
    private val userNameCache = ConcurrentHashMap<Long, String>()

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

        val logoutResult = if (client != null) {
            client.logOut()
        } else {
            null
        }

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

    suspend fun submitPhoneNumber(rawPhoneNumber: String): TelegramActionResult {
        val client = activeClient ?: return TelegramActionResult.Failure(
            code = -1,
            rawMessage = "CLIENT_NOT_READY",
            friendlyMessage = "Telegram engine is still initializing. Please try again.",
        )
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
        val client = activeClient ?: return TelegramActionResult.Failure(
            code = -1,
            rawMessage = "CLIENT_NOT_READY",
            friendlyMessage = "Telegram session is not active.",
        )
        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            return TelegramActionResult.Failure(
                code = 400,
                rawMessage = "EMPTY_CODE",
                friendlyMessage = "Enter the verification code sent by Telegram.",
            )
        }
        return when (val result = client.checkAuthenticationCode(cleaned)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun resendAuthCode(): TelegramActionResult {
        val client = activeClient ?: return TelegramActionResult.Failure(
            code = -1,
            rawMessage = "CLIENT_NOT_READY",
            friendlyMessage = "Telegram session is not active.",
        )
        return when (val result = client.resendAuthenticationCode(ResendCodeReasonUserRequest())) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun submitPassword(password: String): TelegramActionResult {
        val client = activeClient ?: return TelegramActionResult.Failure(
            code = -1,
            rawMessage = "CLIENT_NOT_READY",
            friendlyMessage = "Telegram session is not active.",
        )
        if (password.isEmpty()) {
            return TelegramActionResult.Failure(
                code = 400,
                rawMessage = "EMPTY_PASSWORD",
                friendlyMessage = "Enter your Telegram two-step verification password.",
            )
        }
        return when (val result = client.checkAuthenticationPassword(password)) {
            is TdlResult.Success -> TelegramActionResult.Success
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun registerUser(firstName: String, lastName: String): TelegramActionResult {
        val client = activeClient ?: return TelegramActionResult.Failure(
            code = -1,
            rawMessage = "CLIENT_NOT_READY",
            friendlyMessage = "Telegram session is not active.",
        )
        if (firstName.isBlank()) {
            return TelegramActionResult.Failure(
                code = 400,
                rawMessage = "FIRSTNAME_INVALID",
                friendlyMessage = "Enter your first name to finish Telegram registration.",
            )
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

    suspend fun syncMainChats(limit: Int = 50) {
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

    suspend fun openChatAndSyncHistory(chatId: Long, limit: Int = 40): TelegramActionResult {
        val client = activeClient ?: return TelegramActionResult.Failure(
            code = -1,
            rawMessage = "CLIENT_NOT_READY",
            friendlyMessage = "Telegram client is not connected.",
        )
        client.openChat(chatId)
        return loadChatHistory(chatId = chatId, fromMessageId = 0L, limit = limit)
    }

    suspend fun loadChatHistory(
        chatId: Long,
        fromMessageId: Long,
        limit: Int = 40,
    ): TelegramActionResult {
        val client = activeClient ?: return TelegramActionResult.Failure(
            code = -1,
            rawMessage = "CLIENT_NOT_READY",
            friendlyMessage = "Telegram client is not connected.",
        )
        return when (val result = client.getChatHistory(chatId, fromMessageId, 0, limit, false)) {
            is TdlResult.Success -> {
                val mapped = result.result.messages.map { message -> mapMessage(message, client) }
                mergeMessages(chatId, mapped)
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun sendTextMessage(chatId: Long, text: String): TelegramActionResult {
        val client = activeClient ?: return TelegramActionResult.Failure(
            code = -1,
            rawMessage = "CLIENT_NOT_READY",
            friendlyMessage = "Telegram client is not connected.",
        )
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return TelegramActionResult.Failure(
                code = 400,
                rawMessage = "EMPTY_MESSAGE",
                friendlyMessage = "Message cannot be empty.",
            )
        }
        val content = InputMessageText(
            text = FormattedText(text = trimmed, entities = emptyArray()),
            linkPreviewOptions = null,
            clearDraft = true,
        )
        return when (val result = client.sendMessage(chatId, null, null, null, null, content)) {
            is TdlResult.Success -> {
                val item = mapMessage(result.result, client)
                mergeMessages(chatId, listOf(item))
                TelegramActionResult.Success
            }
            is TdlResult.Failure -> mapFailure(result.code, result.message)
        }
    }

    suspend fun closeChat(chatId: Long) {
        activeClient?.closeChat(chatId)
    }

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
        avatarFileToChatIds.clear()
        _chats.value = emptyList()
        _messagesByChat.value = emptyMap()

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

        // Subscribe to all TDLib update streams BEFORE sending any request (TDLib requirement)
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
                    rawChats[update.chatId] = existing.copy(unreadCount = update.unreadCount)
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
                client.newMessageUpdates.collect { update ->
                    val chatId = update.message.chatId
                    if (_messagesByChat.value.containsKey(chatId)) {
                        val mapped = mapMessage(update.message, client)
                        mergeMessages(chatId, listOf(mapped))
                    }
                }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                client.fileUpdates.collect { update ->
                    handleFileUpdate(slotId, update.file)
                }
            }
        }

        // Suppress TDLib verbose logging so credentials/codes are never emitted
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
        avatarFileToChatIds.clear()
        _chats.value = emptyList()
        _messagesByChat.value = emptyMap()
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

            is AuthorizationStateWaitPhoneNumber -> {
                _authState.value = TelegramAuthState.WaitPhoneNumber
            }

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

            is AuthorizationStateWaitRegistration -> {
                _authState.value = TelegramAuthState.WaitRegistration
            }

            is AuthorizationStateReady -> {
                val userSummary = fetchAndPersistCurrentUser(client, slotId)
                _currentUser.value = userSummary
                _authState.value = TelegramAuthState.Ready(userSummary)
                engineScope.launch {
                    syncMainChats(limit = 60)
                }
            }

            is AuthorizationStateLoggingOut -> {
                _authState.value = TelegramAuthState.LoggingOut
            }

            is AuthorizationStateClosing -> {
                _connectionStatus.value = TelegramConnectionStatus.OFFLINE
            }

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
                    engineScope.launch {
                        client.downloadFile(photoFile.id, 4, 0L, 0L, false)
                    }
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

        val item = TelegramChatItem(
            chatId = chat.id,
            title = chat.title.ifBlank { "Untitled Chat" },
            kind = kind,
            lastMessagePreview = lastMsg?.let(::summarizeMessageContent) ?: "No messages yet",
            lastMessageTimestampSec = lastMsg?.date ?: 0,
            unreadCount = chat.unreadCount,
            isPinned = pinned,
            order = order,
            avatarFileId = photoFile?.id,
            avatarLocalPath = localAvatarPath,
            hasProtectedContent = chat.hasProtectedContent,
            isMarkedAsUnread = chat.isMarkedAsUnread,
            isOutgoingLastMessage = lastMsg?.isOutgoing ?: false,
        )
        rawChats[chat.id] = item

        if (photoFile != null && localAvatarPath == null) {
            activeClient?.let { client ->
                trackAndDownloadChatPhoto(client, chat.id, photoFile)
            }
        }
    }

    private fun trackAndDownloadChatPhoto(client: TdlClient, chatId: Long, file: TdFile) {
        if (!file.local.canBeDownloaded) return
        val set = avatarFileToChatIds.computeIfAbsent(file.id) { ConcurrentHashMap.newKeySet() }
        set.add(chatId)
        engineScope.launch {
            client.downloadFile(file.id, 2, 0L, 0L, false)
        }
    }

    private suspend fun handleFileUpdate(slotId: Long, file: TdFile) {
        val localPath = validLocalPath(file) ?: return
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
        val (senderLabel, senderUserId) = when (val sender = message.senderId) {
            is MessageSenderUser -> {
                val cached = userNameCache[sender.userId]
                val resolved = if (cached != null) {
                    cached
                } else {
                    when (val userRes = client.getUser(sender.userId)) {
                        is TdlResult.Success -> {
                            val u = userRes.result
                            listOf(u.firstName, u.lastName)
                                .filter { it.isNotBlank() }
                                .joinToString(" ")
                                .ifBlank { "User" }
                                .also { userNameCache[sender.userId] = it }
                        }
                        is TdlResult.Failure -> if (message.isOutgoing) "You" else "Contact"
                    }
                }
                resolved to sender.userId
            }
            is MessageSenderChat -> {
                val title = rawChats[sender.chatId]?.title ?: "Channel"
                title to null
            }
            else -> (if (message.isOutgoing) "You" else "Telegram") to null
        }

        val (body, mediaBadge) = extractMessageTextAndBadge(message)
        return TelegramMessageItem(
            messageId = message.id,
            chatId = message.chatId,
            senderLabel = senderLabel,
            senderUserId = senderUserId,
            isOutgoing = message.isOutgoing,
            text = body,
            mediaBadge = mediaBadge,
            timestampSec = message.date,
            canBeSaved = message.canBeSaved,
            isSelfDestructing = message.selfDestructType != null,
        )
    }

    private fun mergeMessages(chatId: Long, incoming: List<TelegramMessageItem>) {
        if (incoming.isEmpty()) return
        val currentMap = _messagesByChat.value.toMutableMap()
        val combined = LinkedHashMap<Long, TelegramMessageItem>()
        currentMap[chatId].orEmpty().forEach { combined[it.messageId] = it }
        incoming.forEach { combined[it.messageId] = it }
        // Newest-first order for reverseLayout LazyColumn
        currentMap[chatId] = combined.values.sortedByDescending { it.messageId }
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

    private fun resolveSlotDirectory(slotId: Long, subDir: String): File {
        require(slotId > 0L) { "Invalid account slot ID" }
        val baseDir = File(context.filesDir, "tdlib").apply { mkdirs() }
        val target = File(baseDir, "slot_$slotId/$subDir")
        val canonicalBase = baseDir.canonicalPath + File.separator
        val canonicalTarget = target.canonicalPath
        require(canonicalTarget.startsWith(canonicalBase)) { "Slot directory escaped base path" }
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

    private fun summarizeMessageContent(message: Message): String {
        val (text, badge) = extractMessageTextAndBadge(message)
        return when {
            badge != null && text.isNotBlank() -> "$badge · $text"
            badge != null -> badge
            text.isNotBlank() -> text
            else -> "Message"
        }
    }

    private fun extractMessageTextAndBadge(message: Message): Pair<String, String?> =
        when (val content = message.content) {
            is MessageText -> content.text.text to null
            is MessagePhoto -> content.caption.text to "Photo"
            is MessageVideo -> content.caption.text to "Video"
            is MessageDocument -> {
                val caption = content.caption.text.ifBlank { content.document.fileName }
                caption to "Document"
            }
            is MessageVoiceNote -> content.caption.text to "Voice message"
            is MessageAudio -> content.caption.text to "Audio"
            is MessageSticker -> content.sticker.emoji to "Sticker"
            is MessageAnimation -> content.caption.text to "GIF"
            else -> "" to content::class.simpleName?.removePrefix("Message")
        }

    private fun describeCodeType(type: dev.g000sha256.tdl.dto.AuthenticationCodeType): Pair<Int, String> =
        when (type) {
            is AuthenticationCodeTypeTelegramMessage -> type.length to "Sent via Telegram app message"
            is AuthenticationCodeTypeSms -> type.length to "Sent via SMS"
            is AuthenticationCodeTypeCall -> type.length to "Delivered via automated phone call"
            is AuthenticationCodeTypeFlashCall -> 5 to "Delivered via flash call"
            is AuthenticationCodeTypeMissedCall -> type.length to "Last digits of missed call (${type.phoneNumberPrefix}…)"
            is AuthenticationCodeTypeFragment -> type.length to "Delivered via Fragment"
            else -> 5 to "Sent by Telegram"
        }

    private fun mapFailure(code: Int, message: String): TelegramActionResult.Failure {
        val upper = message.uppercase(Locale.US)
        val isExpired = upper.contains("PHONE_CODE_EXPIRED")
        val friendly = when {
            upper.contains("PHONE_NUMBER_INVALID") ->
                "That phone number is invalid. Include your country code (e.g., +1…)."
            upper.contains("PHONE_NUMBER_BANNED") ->
                "This phone number is restricted by Telegram."
            upper.contains("PHONE_CODE_INVALID") ->
                "Incorrect verification code. Double-check the digits and try again."
            upper.contains("PHONE_CODE_EXPIRED") ->
                "Verification code expired. Tap Resend Code or re-enter your phone number."
            upper.contains("PASSWORD_HASH_INVALID") ->
                "Incorrect two-step verification password. Please try again."
            upper.contains("FLOOD_WAIT") ->
                "Too many attempts. Telegram requires waiting before trying again ($message)."
            upper.contains("API_ID_INVALID") || upper.contains("API_ID_PUBLISHED_FLOOD") ->
                "Telegram rejected the configured API ID / API Hash. Verify your Secrets panel values from my.telegram.org."
            else -> message.ifBlank { "Telegram returned error code $code." }
        }
        return TelegramActionResult.Failure(
            code = code,
            rawMessage = message,
            friendlyMessage = friendly,
            isExpiredCode = isExpired,
        )
    }

    private fun maskPhoneNumber(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.length <= 4) return cleaned
        val prefix = if (cleaned.startsWith("+")) cleaned.take(3) else "+${cleaned.take(2)}"
        val suffix = cleaned.takeLast(2)
        return "$prefix •••• ••$suffix"
    }
}
