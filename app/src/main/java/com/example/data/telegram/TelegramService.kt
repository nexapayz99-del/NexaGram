package com.example.data.telegram

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import com.example.data.preferences.PreferencesRepository
import dev.g000sha256.tdl.dto.NetworkTypeMobile
import dev.g000sha256.tdl.dto.NetworkTypeNone
import dev.g000sha256.tdl.dto.NetworkTypeOther
import dev.g000sha256.tdl.dto.NetworkTypeWiFi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Lifecycle state of [TelegramService], tracking initialization, foreground/background
 * execution, and graceful shutdown.
 */
enum class TelegramServiceLifecycleState {
    IDLE,
    INITIALIZING,
    RUNNING,
    BACKGROUNDED,
    STOPPED,
    ERROR,
}

/**
 * Unified typed result returned by [TelegramService] data-fetching operations.
 */
sealed interface TelegramServiceResult<out T> {
    data class Success<T>(val data: T) : TelegramServiceResult<T>
    data class Error(
        val code: Int,
        val message: String,
        val isExpiredCode: Boolean = false,
    ) : TelegramServiceResult<Nothing>
}

/**
 * Pure Kotlin lifecycle state tracker for [TelegramService].
 * Tracks foreground/background activity counts and safe state transitions deterministically
 * so lifecycle transitions can be verified directly in JVM unit tests.
 */
class TelegramServiceLifecycleTracker {
    private val lock = Any()
    private var startedActivities = 0

    private val _state = MutableStateFlow(TelegramServiceLifecycleState.IDLE)
    val state: StateFlow<TelegramServiceLifecycleState> = _state.asStateFlow()

    val isForeground: Boolean
        get() = synchronized(lock) { startedActivities > 0 }

    fun markInitializing() {
        synchronized(lock) {
            _state.value = TelegramServiceLifecycleState.INITIALIZING
        }
    }

    fun markRunning() {
        synchronized(lock) {
            _state.value = if (startedActivities == 0 && _state.value == TelegramServiceLifecycleState.BACKGROUNDED) {
                TelegramServiceLifecycleState.BACKGROUNDED
            } else {
                TelegramServiceLifecycleState.RUNNING
            }
        }
    }

    fun markError() {
        synchronized(lock) {
            _state.value = TelegramServiceLifecycleState.ERROR
        }
    }

    fun markStopped() {
        synchronized(lock) {
            startedActivities = 0
            _state.value = TelegramServiceLifecycleState.STOPPED
        }
    }

    /**
     * Records an Activity entering the started state.
     * Returns `true` when the app transitions from background (0 started) to foreground (1 started).
     */
    fun onActivityStarted(): Boolean = synchronized(lock) {
        val wasBackground = startedActivities == 0
        startedActivities += 1
        if (wasBackground && _state.value == TelegramServiceLifecycleState.BACKGROUNDED) {
            _state.value = TelegramServiceLifecycleState.RUNNING
        }
        wasBackground
    }

    /**
     * Records an Activity leaving the started state.
     * Returns `true` when the app transitions from foreground (1 started) to background (0 started).
     */
    fun onActivityStopped(): Boolean = synchronized(lock) {
        startedActivities = (startedActivities - 1).coerceAtLeast(0)
        val enteredBackground = startedActivities == 0
        if (enteredBackground && _state.value == TelegramServiceLifecycleState.RUNNING) {
            _state.value = TelegramServiceLifecycleState.BACKGROUNDED
        }
        enteredBackground
    }
}

/**
 * High-level service wrapper around the TDLib client ([TelegramClient] + [TdLibEngine]).
 *
 * Responsibilities:
 * 1. **Initialization & Teardown**: Idempotent startup (`initialize`) and clean shutdown (`shutdown`).
 * 2. **Background Lifecycle Management**: Tracks app foreground/background transitions via
 *    [Application.ActivityLifecycleCallbacks], syncs TDLib `online` presence (respecting Ghost Mode),
 *    runs periodic background sync ticks while enabled, and recovers automatically via Android
 *    [ConnectivityManager.NetworkCallback] when network connectivity changes.
 * 3. **Authentication API**: Clean suspend methods and reactive flows for phone entry, OTP
 *    verification/resend, 2FA password, new-user registration, and logout.
 * 4. **Chat & Message Fetching API**: Clean suspend and Flow APIs for fetching active chats,
 *    searching chats, paginated message history fetching, in-chat search, and non-intrusive previews.
 */
class TelegramService(
    private val appContext: Context,
    private val telegramClient: TelegramClient,
    private val tdLibEngine: TdLibEngine,
    private val preferencesRepository: PreferencesRepository,
) {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()
    private val lifecycleTracker = TelegramServiceLifecycleTracker()

    private var backgroundSyncJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var attachedApplication: Application? = null
    private var activityCallbacks: Application.ActivityLifecycleCallbacks? = null

    val lifecycleState: StateFlow<TelegramServiceLifecycleState> = lifecycleTracker.state

    // --- Reactive Auth & Connection Streams ---

    val authState: StateFlow<TelegramClientAuthState> = telegramClient.authState
    val detailedAuthState: StateFlow<TelegramAuthState> = tdLibEngine.authState
    val connectionStatus: StateFlow<TelegramConnectionStatus> = tdLibEngine.connectionStatus
    val currentUser: StateFlow<TelegramUserSummary?> = tdLibEngine.currentUser
    val isAuthRequestInFlight: StateFlow<Boolean> = telegramClient.isAuthRequestInFlight
    val logoutEvents: SharedFlow<Unit> = telegramClient.logoutEvents

    // --- Reactive Chat & Sync Streams ---

    val chats: StateFlow<List<TelegramChatItem>> = tdLibEngine.chats
    val isSyncingChats: StateFlow<Boolean> = tdLibEngine.isSyncingChats
    val activeSlotId: StateFlow<Long?> = tdLibEngine.activeSlotIdFlow

    /**
     * Attaches automatic foreground/background lifecycle tracking to [application] and
     * ensures TDLib initialization + network monitoring are active.
     */
    fun attachToApplication(application: Application) {
        if (attachedApplication === application) return
        detachFromApplication()

        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                if (lifecycleTracker.onActivityStarted()) {
                    serviceScope.launch { onAppForegrounded() }
                }
            }

            override fun onActivityStopped(activity: Activity) {
                if (lifecycleTracker.onActivityStopped()) {
                    serviceScope.launch { onAppBackgrounded() }
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        }
        application.registerActivityLifecycleCallbacks(callbacks)
        attachedApplication = application
        activityCallbacks = callbacks

        serviceScope.launch { initialize() }
    }

    /**
     * Initializes the underlying TDLib client session, registers connectivity monitoring,
     * and starts the background synchronization loop. Safe to call multiple times.
     */
    suspend fun initialize(): TelegramServiceResult<Unit> = lifecycleMutex.withLock {
        val current = lifecycleState.value
        if (current == TelegramServiceLifecycleState.RUNNING ||
            current == TelegramServiceLifecycleState.BACKGROUNDED
        ) {
            return TelegramServiceResult.Success(Unit)
        }

        lifecycleTracker.markInitializing()
        return try {
            if (telegramClient.client == null) {
                tdLibEngine.bootstrapActiveAccount()
            }
            registerNetworkObserverLocked()
            startBackgroundSyncLoopLocked()

            val auth = tdLibEngine.authState.value
            if (auth is TelegramAuthState.CredentialsMissing) {
                lifecycleTracker.markError()
                TelegramServiceResult.Error(
                    code = -100,
                    message = "Telegram API credentials are missing. Configure TELEGRAM_API_ID and TELEGRAM_API_HASH in Secrets.",
                )
            } else {
                lifecycleTracker.markRunning()
                TelegramServiceResult.Success(Unit)
            }
        } catch (t: Throwable) {
            lifecycleTracker.markError()
            TelegramServiceResult.Error(
                code = -2,
                message = t.message ?: "Failed to initialize TelegramService.",
            )
        }
    }

    /**
     * Stops background sync jobs, unregisters network & lifecycle observers,
     * and cleanly closes the active native TDLib client.
     */
    suspend fun shutdown() = lifecycleMutex.withLock {
        backgroundSyncJob?.cancel()
        backgroundSyncJob = null
        unregisterNetworkObserverLocked()
        detachFromApplication()
        telegramClient.closeSession()
        lifecycleTracker.markStopped()
    }

    /** Called when the app returns to the foreground to refresh presence and chats. */
    suspend fun onAppForegrounded() {
        if (lifecycleState.value == TelegramServiceLifecycleState.STOPPED) {
            initialize()
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        val suppressOnline = prefs.effectiveGhostMode(tdLibEngine.activeSlotIdFlow.value).suppressOnlinePresence
        if (tdLibEngine.authState.value is TelegramAuthState.Ready) {
            tdLibEngine.setOnlinePresenceSuppressed(suppressOnline)
            tdLibEngine.syncMainChats(limit = 60)
        }
    }

    /** Called when all activities move to the background to lower TDLib presence cleanly. */
    suspend fun onAppBackgrounded() {
        if (tdLibEngine.authState.value is TelegramAuthState.Ready) {
            // Inform TDLib the app is no longer actively foregrounded
            tdLibEngine.setOnlinePresenceSuppressed(true)
        }
    }

    // --- Authentication API ---

    suspend fun sendPhoneNumber(phoneNumber: String): TelegramActionResult {
        ensureInitialized()
        return tdLibEngine.submitPhoneNumber(phoneNumber)
    }

    suspend fun verifyAuthCode(code: String): TelegramActionResult =
        tdLibEngine.submitAuthCode(code)

    suspend fun resendAuthCode(): TelegramActionResult =
        tdLibEngine.resendAuthCode()

    suspend fun verifyPassword(password: String): TelegramActionResult =
        tdLibEngine.submitPassword(password)

    suspend fun registerAccount(firstName: String, lastName: String = ""): TelegramActionResult =
        tdLibEngine.registerUser(firstName, lastName)

    suspend fun logout(): TelegramActionResult =
        tdLibEngine.logOutActiveAccount()

    fun clearAuthError() {
        telegramClient.clearAuthError()
    }

    // --- Chat & Message Fetching API ---

    fun observeChat(chatId: Long): Flow<TelegramChatItem?> =
        tdLibEngine.observeChat(chatId)

    fun observeMessages(chatId: Long): Flow<List<TelegramMessageItem>> =
        tdLibEngine.observeMessages(chatId)

    suspend fun fetchActiveChats(limit: Int = 60): TelegramServiceResult<List<TelegramChatItem>> {
        ensureInitialized()
        return when (val result = telegramClient.getActiveChats(limit)) {
            is TelegramClientResult.Success -> TelegramServiceResult.Success(result.value)
            is TelegramClientResult.Failure -> TelegramServiceResult.Error(result.code, result.message)
        }
    }

    suspend fun syncMainChats(limit: Int = 60) {
        ensureInitialized()
        tdLibEngine.syncMainChats(limit)
    }

    suspend fun searchChats(
        query: String,
        limit: Int = 50,
    ): TelegramServiceResult<List<TelegramChatItem>> {
        ensureInitialized()
        return when (val result = tdLibEngine.searchChats(query, limit)) {
            is TelegramClientResult.Success -> TelegramServiceResult.Success(result.value)
            is TelegramClientResult.Failure -> TelegramServiceResult.Error(result.code, result.message)
        }
    }

    /**
     * Opens [chatId] (or paginates from [fromMessageId]) and fetches messages via TDLib.
     * Respects Ghost Mode by allowing callers to pass `markAsRead = false` or automatically
     * honoring the active account's `holdReadReceipts` preference when [markAsRead] is `null`.
     */
    suspend fun fetchMessages(
        chatId: Long,
        fromMessageId: Long = 0L,
        limit: Int = 40,
        markAsRead: Boolean? = null,
    ): TelegramServiceResult<List<TelegramMessageItem>> {
        ensureInitialized()
        val safeLimit = limit.coerceIn(1, 100)
        val result = if (fromMessageId == 0L) {
            val shouldMarkRead = markAsRead ?: run {
                val prefs = preferencesRepository.preferencesFlow.first()
                val ghost = prefs.effectiveGhostMode(tdLibEngine.activeSlotIdFlow.value)
                val chatKind = tdLibEngine.observeChat(chatId).first()?.kind
                !ghost.shouldHoldReadReceiptsFor(chatKind)
            }
            tdLibEngine.openChatAndSyncHistory(
                chatId = chatId,
                limit = safeLimit,
                markAsRead = shouldMarkRead,
            )
        } else {
            tdLibEngine.loadChatHistory(
                chatId = chatId,
                fromMessageId = fromMessageId,
                limit = safeLimit,
            )
        }

        return when (result) {
            is TelegramActionResult.Success -> {
                val loaded = tdLibEngine.observeMessages(chatId).first()
                TelegramServiceResult.Success(loaded)
            }
            is TelegramActionResult.Failure -> TelegramServiceResult.Error(
                code = result.code,
                message = result.friendlyMessage,
                isExpiredCode = result.isExpiredCode,
            )
        }
    }

    /** Loads the next older page of messages in [chatId] prior to the oldest cached message ID. */
    suspend fun fetchOlderMessages(
        chatId: Long,
        limit: Int = 40,
    ): TelegramServiceResult<List<TelegramMessageItem>> {
        val current = tdLibEngine.observeMessages(chatId).first()
        val oldestId = current.lastOrNull()?.messageId ?: 0L
        return fetchMessages(
            chatId = chatId,
            fromMessageId = oldestId,
            limit = limit,
            markAsRead = false,
        )
    }

    /** Searches messages inside [chatId] using TDLib `searchChatMessages`. */
    suspend fun searchMessages(chatId: Long, query: String): List<TelegramMessageItem> =
        tdLibEngine.searchMessagesInChat(chatId, query)

    /** Fetches recent messages for a private preview without calling `openChat` or marking read. */
    suspend fun previewMessages(chatId: Long, limit: Int = 12): List<TelegramMessageItem> =
        tdLibEngine.fetchPreviewMessagesWithoutOpening(chatId, limit)

    /** Sends a text message to [chatId] via TDLib. */
    suspend fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null,
    ): TelegramActionResult = tdLibEngine.sendTextMessage(chatId, text, replyToMessageId)

    /** Closes [chatId] in TDLib when leaving a conversation screen. */
    suspend fun closeChat(chatId: Long) {
        tdLibEngine.closeChat(chatId)
    }

    // --- Internal Lifecycle & Connectivity Helpers ---

    private suspend fun ensureInitialized() {
        val state = lifecycleState.value
        if (state == TelegramServiceLifecycleState.IDLE || state == TelegramServiceLifecycleState.STOPPED) {
            initialize()
        }
    }

    private fun startBackgroundSyncLoopLocked() {
        backgroundSyncJob?.cancel()
        backgroundSyncJob = serviceScope.launch {
            while (isActive) {
                delay(BACKGROUND_SYNC_INTERVAL_MS)
                val prefs = runCatching { preferencesRepository.preferencesFlow.first() }.getOrNull()
                if (prefs?.backgroundSyncEnabled == true &&
                    tdLibEngine.authState.value is TelegramAuthState.Ready
                ) {
                    tdLibEngine.syncMainChats(limit = 40)
                }
            }
        }
    }

    private fun registerNetworkObserverLocked() {
        if (networkCallback != null) return
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                serviceScope.launch {
                    updateTdlibNetworkType(cm, network)
                    if (tdLibEngine.authState.value is TelegramAuthState.Ready) {
                        tdLibEngine.syncMainChats(limit = 40)
                    }
                }
            }

            override fun onLost(network: Network) {
                serviceScope.launch {
                    val active = cm.activeNetwork
                    if (active == null) {
                        telegramClient.client?.setNetworkType(NetworkTypeNone())
                    } else {
                        updateTdlibNetworkType(cm, active)
                    }
                }
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    private fun unregisterNetworkObserverLocked() {
        val cb = networkCallback ?: return
        networkCallback = null
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        runCatching { cm?.unregisterNetworkCallback(cb) }
    }

    private suspend fun updateTdlibNetworkType(cm: ConnectivityManager, network: Network) {
        val caps = cm.getNetworkCapabilities(network)
        val tdNetworkType = when {
            caps == null -> NetworkTypeNone()
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTypeWiFi()
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTypeMobile()
            else -> NetworkTypeOther()
        }
        telegramClient.client?.setNetworkType(tdNetworkType)
    }

    private fun detachFromApplication() {
        val app = attachedApplication
        val cb = activityCallbacks
        if (app != null && cb != null) {
            app.unregisterActivityLifecycleCallbacks(cb)
        }
        attachedApplication = null
        activityCallbacks = null
    }

    companion object {
        private const val BACKGROUND_SYNC_INTERVAL_MS = 120_000L
    }
}
