package com.example.data.telegram

import android.content.Context
import android.os.Build
import com.example.BuildConfig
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
import dev.g000sha256.tdl.dto.ChatPosition
import dev.g000sha256.tdl.dto.ChatTypeBasicGroup
import dev.g000sha256.tdl.dto.ChatTypePrivate
import dev.g000sha256.tdl.dto.ChatTypeSecret
import dev.g000sha256.tdl.dto.ChatTypeSupergroup
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.DraftMessage
import dev.g000sha256.tdl.dto.DraftMessageContentText
import dev.g000sha256.tdl.dto.File as TdFile
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageAnimation
import dev.g000sha256.tdl.dto.MessageAudio
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessageSticker
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.MessageVideo
import dev.g000sha256.tdl.dto.MessageVoiceNote
import dev.g000sha256.tdl.dto.Ok
import dev.g000sha256.tdl.dto.PhoneNumberAuthenticationSettings
import dev.g000sha256.tdl.dto.ResendCodeReasonUserRequest
import dev.g000sha256.tdl.dto.Update
import dev.g000sha256.tdl.dto.UpdateAuthorizationState
import dev.g000sha256.tdl.dto.UpdateConnectionState
import dev.g000sha256.tdl.dto.User
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Envelope emitted on [TelegramClient.updates] pairing each official TDLib [Update]
 * with the active multi-account [slotId] and originating [TdlClient].
 */
data class TelegramClientUpdate(
    val slotId: Long,
    val client: TdlClient,
    val update: Update,
)

/**
 * Result of starting or restarting a TDLib client session on a slot.
 */
sealed interface TelegramClientStartResult {
    data object Started : TelegramClientStartResult
    data object CredentialsMissing : TelegramClientStartResult
    data class NativeError(val message: String) : TelegramClientStartResult
}

/**
 * High-level authentication state flow exposed by [TelegramClient] for reactive UI navigation.
 */
sealed interface TelegramClientAuthState {
    data object Initializing : TelegramClientAuthState
    data object WaitingForPhone : TelegramClientAuthState
    data class WaitingForCode(
        val maskedPhone: String,
        val codeLength: Int,
        val deliveryDescription: String,
        val timeoutSeconds: Int,
        val hasNextDeliveryMethod: Boolean,
    ) : TelegramClientAuthState

    data class WaitingForPassword(
        val passwordHint: String,
        val hasRecoveryEmail: Boolean,
        val recoveryEmailPattern: String,
    ) : TelegramClientAuthState

    data object WaitingForRegistration : TelegramClientAuthState
    data object Authenticated : TelegramClientAuthState
    data class Error(
        val code: Int,
        val message: String,
        val friendlyMessage: String = message,
        val isExpiredCode: Boolean = false,
        val recoverableState: TelegramClientAuthState? = null,
    ) : TelegramClientAuthState
}

/**
 * Thread-safe state machine managing [TelegramClientAuthState] transitions and error recovery
 * for [TelegramClient]. Designed as a pure Kotlin class so the full login transition flow can be
 * verified deterministically in JVM unit tests.
 */
class TelegramAuthStateMachine(
    initialState: TelegramClientAuthState = TelegramClientAuthState.Initializing,
) {
    private val stateLock = Any()
    private var lastStableState: TelegramClientAuthState = initialState

    private val _authState = MutableStateFlow(initialState)
    val authState: StateFlow<TelegramClientAuthState> = _authState.asStateFlow()

    fun onTdlibState(state: AuthorizationState) {
        val mapped = TelegramClient.mapAuthorizationState(state)
        synchronized(stateLock) {
            lastStableState = mapped
            _authState.value = mapped
        }
    }

    fun onTransition(state: TelegramClientAuthState) {
        synchronized(stateLock) {
            if (state !is TelegramClientAuthState.Error) {
                lastStableState = state
            }
            _authState.value = state
        }
    }

    fun onError(code: Int, rawMessage: String, preserveRecoverableState: Boolean = true) {
        val (friendly, isExpired) = TelegramClient.formatAuthError(code, rawMessage)
        synchronized(stateLock) {
            val recoverable = if (preserveRecoverableState) {
                lastStableState.takeUnless { it is TelegramClientAuthState.Error }
            } else {
                null
            }
            _authState.value = TelegramClientAuthState.Error(
                code = code,
                message = rawMessage,
                friendlyMessage = friendly,
                isExpiredCode = isExpired,
                recoverableState = recoverable,
            )
        }
    }

    fun clearError() {
        synchronized(stateLock) {
            val current = _authState.value
            if (current is TelegramClientAuthState.Error && current.recoverableState != null) {
                _authState.value = current.recoverableState
            }
        }
    }

    fun reset() {
        synchronized(stateLock) {
            lastStableState = TelegramClientAuthState.Initializing
            _authState.value = TelegramClientAuthState.Initializing
        }
    }

    fun onLoggedOut() {
        synchronized(stateLock) {
            lastStableState = TelegramClientAuthState.WaitingForPhone
            _authState.value = TelegramClientAuthState.WaitingForPhone
        }
    }
}

/**
 * Typed result returned by [TelegramClient] request dispatchers, unifying local pre-flight
 * validation errors with official TDLib [TdlResult] responses.
 */
sealed interface TelegramClientResult<out T> {
    data class Success<T>(val value: T) : TelegramClientResult<T>
    data class Failure(val code: Int, val message: String) : TelegramClientResult<Nothing>
}

/**
 * Singleton manager around the official `tdl-coroutines` [TdlClient].
 *
 * Follows the official Telegram TDLib lifecycle specification:
 * - Creates and owns a single active [TdlClient] instance per active account slot.
 * - Immediately sets TDLib log verbosity to `0` (fatal only) so sensitive auth tokens,
 *   phone numbers, OTP codes, and passwords are never emitted to logs.
 * - Subscribes to [TdlClient.allUpdates] with [CoroutineStart.UNDISPATCHED] prior to sending
 *   requests (as required by `tdl-coroutines`, whose update flows carry no replay buffer).
 * - Automatically handles [AuthorizationStateWaitTdlibParameters] using canonicalized
 *   app-private storage paths and per-slot 32-byte encryption keys wrapped via Android Keystore.
 * - Exposes structured [updates], [authorizationState], and [connectionState] flows and
 *   dispatches official Telegram authentication RPCs.
 */
class TelegramClient private constructor(
    private val appContext: Context,
    private val keyStore: TdLibKeyStore,
) {
    private val clientScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()

    @Volatile
    private var activeTdlClient: TdlClient? = null
    private var updateCollectorJob: Job? = null

    private val _activeSlotId = MutableStateFlow<Long?>(null)
    val activeSlotId: StateFlow<Long?> = _activeSlotId.asStateFlow()

    private val _authorizationState = MutableStateFlow<AuthorizationState?>(null)
    val authorizationState: StateFlow<AuthorizationState?> = _authorizationState.asStateFlow()

    private val authStateMachine = TelegramAuthStateMachine()
    val authState: StateFlow<TelegramClientAuthState> = authStateMachine.authState

    private val _isAuthRequestInFlight = MutableStateFlow(false)
    val isAuthRequestInFlight: StateFlow<Boolean> = _isAuthRequestInFlight.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState?>(null)
    val connectionState: StateFlow<ConnectionState?> = _connectionState.asStateFlow()

    private val _tdlibParametersError = MutableStateFlow<Pair<Int, String>?>(null)
    val tdlibParametersError: StateFlow<Pair<Int, String>?> = _tdlibParametersError.asStateFlow()

    private val _updates = MutableSharedFlow<TelegramClientUpdate>(
        replay = 0,
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.SUSPEND,
    )
    val updates: SharedFlow<TelegramClientUpdate> = _updates.asSharedFlow()

    private val _logoutEvents = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * One-shot event stream emitted whenever [logout] finishes clearing local session state
     * and stopping the native TDLib client, instructing UI navigation to redirect to [LoginScreen].
     */
    val logoutEvents: SharedFlow<Unit> = _logoutEvents.asSharedFlow()

    /** Returns the currently active [TdlClient], or `null` if no session is running. */
    val client: TdlClient?
        get() = activeTdlClient

    /**
     * Clears a transient [TelegramClientAuthState.Error] and restores the underlying
     * TDLib authentication step (e.g. [TelegramClientAuthState.WaitingForCode]).
     */
    fun clearAuthError() {
        authStateMachine.clearError()
    }

    /**
     * Starts (or switches to) an isolated TDLib session for [slotId].
     * Tears down any previous [TdlClient] cleanly before initializing the new native client.
     */
    suspend fun startSession(
        slotId: Long,
        credentials: TdLibCredentials = TdLibCredentialsProvider.load(),
    ): TelegramClientStartResult = lifecycleMutex.withLock {
        if (!credentials.isValid) {
            closeSessionLocked()
            _activeSlotId.value = slotId
            authStateMachine.onError(
                code = -100,
                rawMessage = "Telegram API credentials are missing. Configure TELEGRAM_API_ID and TELEGRAM_API_HASH in the Secrets panel.",
                preserveRecoverableState = false,
            )
            return TelegramClientStartResult.CredentialsMissing
        }

        closeSessionLocked()
        _activeSlotId.value = slotId
        _tdlibParametersError.value = null
        authStateMachine.reset()

        val newClient = try {
            TdlClient.create()
        } catch (t: Throwable) {
            val errorMsg = t.message ?: "Unable to initialize TDLib native engine."
            authStateMachine.onError(
                code = -2,
                rawMessage = errorMsg,
                preserveRecoverableState = false,
            )
            return TelegramClientStartResult.NativeError(errorMsg)
        }
        activeTdlClient = newClient

        // Subscribe synchronously (UNDISPATCHED) before issuing the first TDLib request
        updateCollectorJob = clientScope.launch(start = CoroutineStart.UNDISPATCHED) {
            newClient.allUpdates.collect { update ->
                when (update) {
                    is UpdateAuthorizationState -> {
                        val auth = update.authorizationState
                        _authorizationState.value = auth
                        authStateMachine.onTdlibState(auth)
                        if (auth is AuthorizationStateWaitTdlibParameters) {
                            configureTdlibParameters(newClient, slotId, credentials)
                        } else if (auth is AuthorizationStateClosing || auth is AuthorizationStateClosed) {
                            _connectionState.value = null
                        }
                    }

                    is UpdateConnectionState -> {
                        _connectionState.value = update.state
                    }

                    else -> Unit
                }
                _updates.emit(
                    TelegramClientUpdate(
                        slotId = slotId,
                        client = newClient,
                        update = update,
                    )
                )
            }
        }

        // Enforce strict logging hygiene: verbosity 0 (fatal errors only)
        newClient.setLogVerbosityLevel(0)
        return TelegramClientStartResult.Started
    }

    /** Cleanly stops event collection and closes the underlying native [TdlClient]. */
    suspend fun closeSession() = lifecycleMutex.withLock {
        closeSessionLocked()
    }

    private suspend fun closeSessionLocked() {
        updateCollectorJob?.cancel()
        updateCollectorJob = null
        val previous = activeTdlClient
        activeTdlClient = null
        _authorizationState.value = null
        _isAuthRequestInFlight.value = false
        authStateMachine.reset()
        _connectionState.value = null
        if (previous != null) {
            runCatching { previous.close() }
        }
    }

    /**
     * Dispatches official `setTdlibParameters` per Telegram TDLib documentation
     * when [AuthorizationStateWaitTdlibParameters] is received.
     */
    private suspend fun configureTdlibParameters(
        client: TdlClient,
        slotId: Long,
        credentials: TdLibCredentials,
    ) {
        val dbDir = resolveSlotDirectory(slotId, "db")
        val filesDir = resolveSlotDirectory(slotId, "files")
        val encryptionKey = keyStore.getOrCreateDatabaseKey(slotId)

        val result = client.setTdlibParameters(
            useTestDc = false,
            databaseDirectory = dbDir.absolutePath,
            filesDirectory = filesDir.absolutePath,
            databaseEncryptionKey = encryptionKey,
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
            _tdlibParametersError.value = result.code to result.message
            authStateMachine.onError(
                code = result.code,
                rawMessage = result.message,
                preserveRecoverableState = false,
            )
        }
    }

    // --- Official Telegram Authentication Request Dispatchers ---

    suspend fun sendPhoneNumber(rawPhoneNumber: String): TelegramClientResult<Ok> {
        val tdl = activeTdlClient ?: return emitAuthFailure(clientNotReadyFailure())
        val normalized = normalizePhoneNumber(rawPhoneNumber)
            ?: return emitAuthFailure(TelegramClientResult.Failure(code = 400, message = "PHONE_NUMBER_FORMAT"))
        val settings = PhoneNumberAuthenticationSettings(
            allowFlashCall = false,
            allowMissedCall = false,
            isCurrentPhoneNumber = false,
            hasUnknownPhoneNumber = false,
            allowSmsRetrieverApi = false,
            firebaseAuthenticationSettings = null,
            authenticationTokens = emptyArray(),
        )
        return dispatchAuthRpc { tdl.setAuthenticationPhoneNumber(normalized, settings).toClientResult() }
    }

    suspend fun checkAuthenticationCode(code: String): TelegramClientResult<Ok> {
        val tdl = activeTdlClient ?: return emitAuthFailure(clientNotReadyFailure())
        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            return emitAuthFailure(TelegramClientResult.Failure(code = 400, message = "EMPTY_CODE"))
        }
        return dispatchAuthRpc { tdl.checkAuthenticationCode(cleaned).toClientResult() }
    }

    suspend fun resendAuthenticationCode(): TelegramClientResult<Ok> {
        val tdl = activeTdlClient ?: return emitAuthFailure(clientNotReadyFailure())
        return dispatchAuthRpc { tdl.resendAuthenticationCode(ResendCodeReasonUserRequest()).toClientResult() }
    }

    suspend fun checkAuthenticationPassword(password: String): TelegramClientResult<Ok> {
        val tdl = activeTdlClient ?: return emitAuthFailure(clientNotReadyFailure())
        if (password.isEmpty()) {
            return emitAuthFailure(TelegramClientResult.Failure(code = 400, message = "EMPTY_PASSWORD"))
        }
        return dispatchAuthRpc { tdl.checkAuthenticationPassword(password).toClientResult() }
    }

    suspend fun registerUser(
        firstName: String,
        lastName: String,
        disableNotification: Boolean = false,
    ): TelegramClientResult<Ok> {
        val tdl = activeTdlClient ?: return emitAuthFailure(clientNotReadyFailure())
        if (firstName.isBlank()) {
            return emitAuthFailure(TelegramClientResult.Failure(code = 400, message = "FIRSTNAME_INVALID"))
        }
        return dispatchAuthRpc {
            tdl.registerUser(firstName.trim(), lastName.trim(), disableNotification).toClientResult()
        }
    }

    /**
     * Logs out of Telegram, stops the native [TdlClient], deletes encrypted local session storage
     * and Keystore database keys, transitions [authState] back to [TelegramClientAuthState.WaitingForPhone],
     * and emits on [logoutEvents] so the navigation graph redirects the UI to the login screen.
     */
    suspend fun logout(
        clearAllSlots: Boolean = false,
        emitRedirectEvent: Boolean = true,
    ): TelegramClientResult<Ok> = lifecycleMutex.withLock {
        val tdl = activeTdlClient
        val currentSlot = _activeSlotId.value
        val rpcResult = if (tdl != null) {
            runCatching { tdl.logOut().toClientResult() }
                .getOrElse { TelegramClientResult.Failure(code = -1, message = it.message ?: "LOGOUT_ERROR") }
        } else {
            null
        }

        // Stop update collectors and close the underlying native TDLib client
        closeSessionLocked()

        // Wipe local encrypted session database, files, and Android Keystore keys
        if (clearAllSlots) {
            if (currentSlot != null) {
                deleteSlotStorage(currentSlot)
            }
            wipeAllSlotStorage()
        } else if (currentSlot != null) {
            deleteSlotStorage(currentSlot)
        }

        _activeSlotId.value = null
        _tdlibParametersError.value = null
        authStateMachine.onLoggedOut()

        if (emitRedirectEvent) {
            _logoutEvents.tryEmit(Unit)
        }

        rpcResult ?: TelegramClientResult.Success(Ok())
    }

    /** Alias for [logout] preserving compatibility with TDLib method naming. */
    suspend fun logOut(): TelegramClientResult<Ok> = logout()

    private suspend fun <T> dispatchAuthRpc(
        block: suspend () -> TelegramClientResult<T>,
    ): TelegramClientResult<T> {
        authStateMachine.clearError()
        _isAuthRequestInFlight.value = true
        return try {
            val result = block()
            if (result is TelegramClientResult.Failure) {
                authStateMachine.onError(result.code, result.message)
            }
            result
        } finally {
            _isAuthRequestInFlight.value = false
        }
    }

    private fun emitAuthFailure(failure: TelegramClientResult.Failure): TelegramClientResult.Failure {
        authStateMachine.onError(failure.code, failure.message)
        return failure
    }

    suspend fun getMe(): TelegramClientResult<User> {
        val tdl = activeTdlClient ?: return clientNotReadyFailure()
        return tdl.getMe().toClientResult()
    }

    // --- Active Chat Fetching & File Download Dispatchers ---

    /**
     * Fetches the active main-list Telegram conversations using official TDLib `loadChats`,
     * `getChats`, and `getChat` calls, returning sorted [TelegramChatItem] summaries with
     * chat titles, latest message previews, unread counts, and avatar metadata.
     */
    suspend fun getActiveChats(limit: Int = 60): TelegramClientResult<List<TelegramChatItem>> {
        val tdl = activeTdlClient ?: return clientNotReadyFailure()
        val safeLimit = limit.coerceIn(1, 200)
        // Trigger server sync for the main chat list (404 simply indicates all chats are already loaded)
        tdl.loadChats(ChatListMain(), safeLimit)
        return when (val chatsResult = tdl.getChats(ChatListMain(), safeLimit).toClientResult()) {
            is TelegramClientResult.Failure -> chatsResult
            is TelegramClientResult.Success -> {
                val items = buildList {
                    for (chatId in chatsResult.value.chatIds) {
                        val chatRes = tdl.getChat(chatId)
                        if (chatRes is TdlResult.Success) {
                            add(mapChatToItem(chatRes.result))
                        }
                    }
                }.sortedWith(
                    compareByDescending<TelegramChatItem> { it.order }
                        .thenByDescending { it.lastMessageTimestampSec }
                        .thenBy { it.chatId }
                )
                TelegramClientResult.Success(items)
            }
        }
    }

    /**
     * Searches known Telegram chats by name or username using official TDLib `searchChats`,
     * resolving full [TelegramChatItem] metadata via `getChat` while preserving TDLib's
     * main chat list ordering.
     */
    suspend fun searchChats(
        query: String,
        limit: Int = 50,
    ): TelegramClientResult<List<TelegramChatItem>> {
        val tdl = activeTdlClient ?: return clientNotReadyFailure()
        val safeLimit = limit.coerceIn(1, 200)
        return when (val searchResult = tdl.searchChats(query.trim(), null, safeLimit).toClientResult()) {
            is TelegramClientResult.Failure -> searchResult
            is TelegramClientResult.Success -> {
                val items = buildList {
                    for (chatId in searchResult.value.chatIds) {
                        val chatRes = tdl.getChat(chatId)
                        if (chatRes is TdlResult.Success) {
                            add(mapChatToItem(chatRes.result))
                        }
                    }
                }
                TelegramClientResult.Success(items)
            }
        }
    }

    /** Downloads a TDLib file (e.g., chat profile avatar) asynchronously into app-private storage. */
    suspend fun downloadFile(fileId: Int, priority: Int = 2): TelegramClientResult<TdFile> {
        val tdl = activeTdlClient ?: return clientNotReadyFailure()
        return tdl.downloadFile(
            fileId = fileId,
            priority = priority.coerceIn(1, 32),
            offset = 0L,
            limit = 0L,
            synchronous = false,
        ).toClientResult()
    }

    // --- Isolated Slot Storage Helpers ---

    fun resolveSlotDirectory(slotId: Long, leaf: String): File {
        val baseDir = File(appContext.filesDir, "tdlib").apply { mkdirs() }
        val slotDir = File(baseDir, "slot_$slotId").apply { mkdirs() }
        val target = File(slotDir, leaf).apply { mkdirs() }
        val canonicalBase = baseDir.canonicalPath + File.separator
        check(target.canonicalPath.startsWith(canonicalBase)) {
            "Invalid TDLib storage path detected."
        }
        return target
    }

    fun deleteSlotStorage(slotId: Long) {
        val baseDir = File(appContext.filesDir, "tdlib")
        val slotDir = File(baseDir, "slot_$slotId")
        val canonicalBase = baseDir.canonicalPath + File.separator
        if (slotDir.exists() && slotDir.canonicalPath.startsWith(canonicalBase)) {
            slotDir.deleteRecursively()
        }
        keyStore.deleteDatabaseKey(slotId)
    }

    fun wipeAllSlotStorage() {
        val baseDir = File(appContext.filesDir, "tdlib")
        if (baseDir.exists()) {
            baseDir.deleteRecursively()
        }
    }

    private fun clientNotReadyFailure(): TelegramClientResult.Failure =
        TelegramClientResult.Failure(code = -1, message = "CLIENT_NOT_READY")

    private fun <T> TdlResult<T>.toClientResult(): TelegramClientResult<T> = when (this) {
        is TdlResult.Success -> TelegramClientResult.Success(result)
        is TdlResult.Failure -> TelegramClientResult.Failure(code, message)
    }

    companion object {
        @Volatile
        private var instance: TelegramClient? = null

        /**
         * Returns the process-wide [TelegramClient] singleton, creating it safely on first call.
         */
        fun getInstance(
            context: Context,
            keyStore: TdLibKeyStore = TdLibKeyStore(context.applicationContext),
        ): TelegramClient = instance ?: synchronized(this) {
            instance ?: TelegramClient(
                appContext = context.applicationContext,
                keyStore = keyStore,
            ).also { instance = it }
        }

        /**
         * Normalizes and validates an international E.164 phone number string.
         * Returns `null` if the input does not start with `+` or has fewer than 7 characters.
         */
        fun normalizePhoneNumber(rawPhoneNumber: String): String? {
            val cleaned = rawPhoneNumber.trim().replace(" ", "").replace("-", "")
            val digitsOnly = cleaned.removePrefix("+")
            if (!cleaned.startsWith("+") || digitsOnly.length < 6 || !digitsOnly.all { it.isDigit() }) {
                return null
            }
            return cleaned
        }

        /**
         * Maps official TDLib [AuthorizationState] DTOs into high-level [TelegramClientAuthState]
         * values for reactive UI navigation.
         */
        fun mapAuthorizationState(state: AuthorizationState): TelegramClientAuthState = when (state) {
            is AuthorizationStateWaitTdlibParameters -> TelegramClientAuthState.Initializing
            is AuthorizationStateWaitPhoneNumber -> TelegramClientAuthState.WaitingForPhone
            is AuthorizationStateWaitCode -> {
                val info = state.codeInfo
                val (length, deliveryDesc) = describeCodeType(info.type)
                TelegramClientAuthState.WaitingForCode(
                    maskedPhone = maskPhone(info.phoneNumber),
                    codeLength = length,
                    deliveryDescription = deliveryDesc,
                    timeoutSeconds = info.timeout.coerceAtLeast(0),
                    hasNextDeliveryMethod = info.nextType != null,
                )
            }
            is AuthorizationStateWaitPassword -> TelegramClientAuthState.WaitingForPassword(
                passwordHint = state.passwordHint,
                hasRecoveryEmail = state.hasRecoveryEmailAddress,
                recoveryEmailPattern = state.recoveryEmailAddressPattern,
            )
            is AuthorizationStateWaitRegistration -> TelegramClientAuthState.WaitingForRegistration
            is AuthorizationStateReady -> TelegramClientAuthState.Authenticated
            is AuthorizationStateLoggingOut,
            is AuthorizationStateClosing,
            is AuthorizationStateClosed -> TelegramClientAuthState.Initializing
            else -> TelegramClientAuthState.Initializing
        }

        private fun describeCodeType(type: AuthenticationCodeType): Pair<Int, String> = when (type) {
            is AuthenticationCodeTypeTelegramMessage -> type.length to "Sent via Telegram app message"
            is AuthenticationCodeTypeSms -> type.length to "Sent via SMS"
            is AuthenticationCodeTypeCall -> type.length to "Delivered via automated phone call"
            is AuthenticationCodeTypeFlashCall -> 5 to "Delivered via flash call"
            is AuthenticationCodeTypeMissedCall -> type.length to "Last digits of missed call (${type.phoneNumberPrefix}…)"
            is AuthenticationCodeTypeFragment -> type.length to "Delivered via Fragment"
            else -> 6 to "Sent by Telegram"
        }

        private fun maskPhone(raw: String): String {
            val cleaned = raw.trim()
            if (cleaned.length <= 4) return cleaned
            val prefix = if (cleaned.startsWith("+")) cleaned.take(3) else "+${cleaned.take(2)}"
            val suffix = cleaned.takeLast(2)
            return "$prefix •••• ••$suffix"
        }

        /**
         * Translates raw TDLib authentication error codes/messages into user-friendly copy
         * and indicates whether the verification code has expired.
         */
        fun formatAuthError(code: Int, rawMessage: String): Pair<String, Boolean> {
            val upper = rawMessage.uppercase(Locale.US)
            val isExpired = upper.contains("PHONE_CODE_EXPIRED")
            val friendly = when {
                upper.contains("CLIENT_NOT_READY") ->
                    "Telegram client is still connecting. Wait a moment and try again."
                upper.contains("PHONE_NUMBER_FORMAT") ->
                    "Enter your full phone number with international country code (e.g., +15551234567)."
                upper.contains("PHONE_NUMBER_INVALID") ->
                    "That phone number is invalid. Include your international country code (e.g., +1…)."
                upper.contains("PHONE_NUMBER_BANNED") ->
                    "This phone number is restricted by Telegram."
                upper.contains("EMPTY_CODE") ->
                    "Enter the verification code sent by Telegram."
                upper.contains("PHONE_CODE_INVALID") ->
                    "Incorrect verification code. Check the digits and try again."
                upper.contains("PHONE_CODE_EXPIRED") ->
                    "Verification code expired. Tap Resend Code or change your phone number."
                upper.contains("EMPTY_PASSWORD") ->
                    "Enter your Telegram two-step verification password."
                upper.contains("PASSWORD_HASH_INVALID") ->
                    "Incorrect two-step verification password. Check your password and try again."
                upper.contains("FIRSTNAME_INVALID") ->
                    "Enter your first name to complete sign-up."
                upper.contains("FLOOD_WAIT") ->
                    "Too many attempts. Telegram requires waiting before retrying ($rawMessage)."
                upper.contains("API_ID_INVALID") || upper.contains("API_ID_PUBLISHED_FLOOD") ->
                    "Telegram rejected the configured API ID / API Hash. Verify your Secrets panel values from my.telegram.org."
                else -> rawMessage.ifBlank { "Telegram returned error code $code." }
            }
            return friendly to isExpired
        }

        /**
         * Maps an official TDLib [Chat] DTO into a UI-ready [TelegramChatItem],
         * preserving chat title, type, latest message preview, unread count, and draft text.
         */
        fun mapChatToItem(chat: Chat): TelegramChatItem {
            val kind = when (val type = chat.type) {
                is ChatTypePrivate -> TelegramChatKind.PRIVATE
                is ChatTypeSecret -> TelegramChatKind.SECRET
                is ChatTypeBasicGroup -> TelegramChatKind.GROUP
                is ChatTypeSupergroup -> if (type.isChannel) TelegramChatKind.CHANNEL else TelegramChatKind.GROUP
            }
            val (order, pinned) = extractMainListPosition(chat.positions, 0L, false)
            val photoFile = chat.photo?.small
            val localAvatarPath = validDownloadedPath(photoFile)
            val lastMsg = chat.lastMessage

            return TelegramChatItem(
                chatId = chat.id,
                title = chat.title.ifBlank { "Untitled Chat" },
                kind = kind,
                lastMessagePreview = lastMsg?.let(::summarizeMessage) ?: "No messages yet",
                lastMessageTimestampSec = lastMsg?.date ?: 0,
                unreadCount = chat.unreadCount,
                isPinned = pinned,
                isMuted = chat.notificationSettings.muteFor > 0,
                draftText = extractDraftPreview(chat.draftMessage),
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
        }

        fun extractMainListPosition(
            positions: Array<ChatPosition>,
            fallbackOrder: Long,
            fallbackPinned: Boolean,
        ): Pair<Long, Boolean> {
            val main = positions.firstOrNull { it.list is ChatListMain }
            return if (main != null) main.order to main.isPinned else fallbackOrder to fallbackPinned
        }

        fun extractDraftPreview(draft: DraftMessage?): String? {
            val textContent = draft?.content as? DraftMessageContentText ?: return null
            return textContent.text.text.takeIf { it.isNotBlank() }
        }

        fun validDownloadedPath(file: TdFile?): String? {
            val local = file?.local ?: return null
            return if (local.isDownloadingCompleted && local.path.isNotBlank() && File(local.path).exists()) {
                local.path
            } else {
                null
            }
        }

        fun summarizeMessage(message: Message): String = when (val content = message.content) {
            is MessageText -> content.text.text.ifBlank { "Message" }
            is MessagePhoto -> formatMediaPreview("Photo", content.caption.text)
            is MessageVideo -> formatMediaPreview("Video", content.caption.text, content.video.fileName)
            is MessageDocument -> formatMediaPreview("Document", content.caption.text, content.document.fileName)
            is MessageVoiceNote -> formatMediaPreview("Voice (${content.voiceNote.duration}s)", content.caption.text)
            is MessageAudio -> {
                val title = listOf(content.audio.performer, content.audio.title)
                    .filter { it.isNotBlank() }
                    .joinToString(" — ")
                    .ifBlank { content.audio.fileName }
                formatMediaPreview("Audio", content.caption.text, title)
            }
            is MessageSticker -> listOf("Sticker", content.sticker.emoji).filter { it.isNotBlank() }.joinToString(" ")
            is MessageAnimation -> formatMediaPreview("GIF", content.caption.text)
            else -> content::class.simpleName?.removePrefix("Message")?.ifBlank { "Message" } ?: "Message"
        }

        private fun formatMediaPreview(badge: String, caption: String, fileName: String = ""): String = when {
            caption.isNotBlank() -> "$badge · $caption"
            fileName.isNotBlank() -> "$badge · $fileName"
            else -> badge
        }
    }
}
