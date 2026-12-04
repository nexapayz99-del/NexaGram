package com.example

import android.app.Application
import com.example.data.local.NexagramDatabase
import com.example.data.local.VaultCategory
import com.example.data.local.VaultSourceType
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.ChatFolderRepository
import com.example.data.repository.LocalStorageInspector
import com.example.data.repository.VaultRepository
import com.example.data.telegram.Phase2TdLibGateway
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TdLibGateway
import com.example.data.telegram.TdLibKeyStore
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramChatKind
import com.example.data.telegram.TelegramClient
import com.example.data.telegram.TelegramService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val database: NexagramDatabase = NexagramDatabase.getInstance(application)
    private val tdLibKeyStore: TdLibKeyStore = TdLibKeyStore(application)

    val preferencesRepository: PreferencesRepository = PreferencesRepository(application)
    val vaultRepository: VaultRepository = VaultRepository(database.vaultMessageDao())
    val chatFolderRepository: ChatFolderRepository = ChatFolderRepository(database.chatFolderDao())
    val localStorageInspector: LocalStorageInspector = LocalStorageInspector(application)
    val tdLibGateway: TdLibGateway = Phase2TdLibGateway()
    val telegramClient: TelegramClient = TelegramClient.getInstance(
        context = application,
        keyStore = tdLibKeyStore,
    )
    val tdLibEngine: TdLibEngine = TdLibEngine(
        telegramClient = telegramClient,
        accountDao = database.telegramAccountDao(),
    )
    val telegramService: TelegramService = TelegramService(
        appContext = application,
        telegramClient = telegramClient,
        tdLibEngine = tdLibEngine,
        preferencesRepository = preferencesRepository,
    )

    init {
        telegramService.attachToApplication(application)

        // Sync TDLib `online` presence option when Ghost Mode or active account changes
        appScope.launch {
            combine(
                preferencesRepository.preferencesFlow,
                tdLibEngine.activeSlotIdFlow,
                tdLibEngine.authState,
            ) { prefs, slotId, auth ->
                val isReady = auth is TelegramAuthState.Ready
                isReady to prefs.effectiveGhostMode(slotId).suppressOnlinePresence
            }.distinctUntilChanged().collect { (isReady, suppressOnline) ->
                if (isReady) {
                    tdLibEngine.setOnlinePresenceSuppressed(suppressOnline)
                }
            }
        }

        // Opt-in local archive of eligible messages received before deletion (strictly respects protected/secret rules)
        tdLibEngine.onBeforePermanentDelete = { chat, eligibleMessages ->
            val prefs = preferencesRepository.preferencesFlow.first()
            val ghost = prefs.effectiveGhostMode(tdLibEngine.activeSlotIdFlow.value)
            if (ghost.autoArchiveBeforeDelete) {
                val source = when (chat.kind) {
                    TelegramChatKind.PRIVATE -> VaultSourceType.PRIVATE_CHAT
                    TelegramChatKind.GROUP -> VaultSourceType.GROUP
                    TelegramChatKind.CHANNEL -> VaultSourceType.CHANNEL
                    TelegramChatKind.SECRET -> null
                }
                if (source != null && !chat.hasProtectedContent) {
                    eligibleMessages.forEach { msg ->
                        val body = buildString {
                            msg.mediaBadge?.let { append("[$it] ") }
                            append(msg.text)
                        }.trim()
                        if (body.isNotBlank()) {
                            vaultRepository.archiveMessage(
                                senderName = msg.senderLabel,
                                senderHandle = "",
                                senderTelegramId = msg.senderUserId?.toString().orEmpty(),
                                chatTitle = chat.title,
                                messageBody = body,
                                category = VaultCategory.IMPORTANT,
                                sourceType = source,
                                evidenceNotes = "Auto-archived before remote deletion (chat #${chat.chatId}, msg #${msg.messageId})",
                                originalTimestampMillis = msg.timestampSec.toLong() * 1000L,
                            )
                        }
                    }
                }
            }
        }
    }
}

class NexagramApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
