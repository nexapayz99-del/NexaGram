package com.example.ui.screens.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChatFolderEntity
import com.example.data.local.FolderFilterType
import com.example.data.local.TelegramAccountEntity
import com.example.data.preferences.ChatListDensity
import com.example.data.preferences.NexagramPreferences
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.ChatFolderRepository
import com.example.data.repository.VaultRepository
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TdLibGateway
import com.example.data.telegram.TdLibReadinessSnapshot
import com.example.data.telegram.TelegramActionResult
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramChatItem
import com.example.data.telegram.TelegramChatKind
import com.example.data.telegram.TelegramConnectionStatus
import com.example.data.telegram.TelegramMessageItem
import com.example.data.telegram.TelegramUserSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatsUiState(
    val folders: List<ChatFolderEntity> = emptyList(),
    val selectedFolderId: Long? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val vaultCount: Int = 0,
    val tdLibReadiness: TdLibReadinessSnapshot,
    val authState: TelegramAuthState = TelegramAuthState.Initializing,
    val connectionStatus: TelegramConnectionStatus = TelegramConnectionStatus.OFFLINE,
    val currentUser: TelegramUserSummary? = null,
    val accounts: List<TelegramAccountEntity> = emptyList(),
    val chats: List<TelegramChatItem> = emptyList(),
    val isSyncingChats: Boolean = false,
    val chatListDensity: ChatListDensity = ChatListDensity.STANDARD,
    val chatPreviewsEnabled: Boolean = true,
) {
    val activeFolder: ChatFolderEntity?
        get() = folders.firstOrNull { it.id == selectedFolderId } ?: folders.firstOrNull()

    val isAuthorized: Boolean
        get() = authState is TelegramAuthState.Ready

    val visibleChats: List<TelegramChatItem>
        get() {
            val folder = activeFolder
            val byFolder = when (folder?.filterTypeEnum()) {
                FolderFilterType.PRIVATE -> chats.filter {
                    it.kind == TelegramChatKind.PRIVATE || it.kind == TelegramChatKind.SECRET
                }
                FolderFilterType.GROUPS -> chats.filter { it.kind == TelegramChatKind.GROUP }
                FolderFilterType.CHANNELS -> chats.filter { it.kind == TelegramChatKind.CHANNEL }
                FolderFilterType.CUSTOM -> if (folder.includeMuted) chats else chats.filter { !it.isMuted }
                else -> chats
            }
            val q = searchQuery.trim()
            return if (q.isBlank()) {
                byFolder
            } else {
                byFolder.filter { chat ->
                    chat.title.contains(q, ignoreCase = true) ||
                        chat.lastMessagePreview.contains(q, ignoreCase = true) ||
                        (chat.draftText?.contains(q, ignoreCase = true) == true)
                }
            }
        }
}

class ChatsViewModel(
    private val chatFolderRepository: ChatFolderRepository,
    vaultRepository: VaultRepository,
    preferencesRepository: PreferencesRepository,
    private val tdLibGateway: TdLibGateway,
    private val tdLibEngine: TdLibEngine,
) : ViewModel() {

    private val selectedFolderId = MutableStateFlow<Long?>(null)
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)

    private val localSlice = combine(
        chatFolderRepository.folders,
        selectedFolderId,
        searchQuery,
        isSearchActive,
        vaultRepository.totalCount,
    ) { folders, selectedId, query, searchOpen, vaultTotal ->
        LocalChatsSlice(folders, selectedId, query, searchOpen, vaultTotal)
    }

    private val telegramSlice = combine(
        tdLibEngine.authState,
        tdLibEngine.connectionStatus,
        tdLibEngine.currentUser,
        tdLibEngine.accountsFlow,
        tdLibEngine.chats,
    ) { auth, conn, user, accounts, chats ->
        TelegramChatsSlice(auth, conn, user, accounts, chats)
    }

    val uiState: StateFlow<ChatsUiState> = combine(
        localSlice,
        telegramSlice,
        tdLibEngine.isSyncingChats,
        preferencesRepository.preferencesFlow,
        tdLibGateway.readiness,
    ) { local, tg, syncing, prefs, readiness ->
        ChatsUiState(
            folders = local.folders,
            selectedFolderId = local.selectedFolderId ?: local.folders.firstOrNull()?.id,
            searchQuery = local.searchQuery,
            isSearchActive = local.isSearchActive,
            vaultCount = local.vaultCount,
            tdLibReadiness = readiness,
            authState = tg.authState,
            connectionStatus = tg.connectionStatus,
            currentUser = tg.currentUser,
            accounts = tg.accounts,
            chats = tg.chats,
            isSyncingChats = syncing,
            chatListDensity = prefs.chatListDensity,
            chatPreviewsEnabled = prefs.chatPreviewsEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatsUiState(tdLibReadiness = tdLibGateway.readiness.value),
    )

    private data class LocalChatsSlice(
        val folders: List<ChatFolderEntity>,
        val selectedFolderId: Long?,
        val searchQuery: String,
        val isSearchActive: Boolean,
        val vaultCount: Int,
    )

    private data class TelegramChatsSlice(
        val authState: TelegramAuthState,
        val connectionStatus: TelegramConnectionStatus,
        val currentUser: TelegramUserSummary?,
        val accounts: List<TelegramAccountEntity>,
        val chats: List<TelegramChatItem>,
    )

    init {
        viewModelScope.launch {
            chatFolderRepository.ensureDefaultFolders()
        }
    }

    fun selectFolder(folderId: Long) {
        selectedFolderId.value = folderId
    }

    fun toggleSearch(active: Boolean) {
        isSearchActive.value = active
        if (!active) searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun createFolder(name: String, includeMuted: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val newId = chatFolderRepository.createCustomFolder(name, includeMuted)
            selectedFolderId.value = newId
        }
    }

    fun deleteCustomFolder(folderId: Long) {
        viewModelScope.launch {
            chatFolderRepository.deleteCustomFolder(folderId)
            if (selectedFolderId.value == folderId) selectedFolderId.value = null
        }
    }

    fun refreshChats() {
        tdLibGateway.refreshDiagnostics()
        viewModelScope.launch { tdLibEngine.syncMainChats(limit = 60) }
    }

    fun toggleChatPinned(chat: TelegramChatItem, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.toggleChatPinned(chat.chatId, !chat.isPinned)) {
                is TelegramActionResult.Success -> onFeedback(if (chat.isPinned) "Unpinned chat" else "Pinned chat")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun toggleChatMuted(chat: TelegramChatItem, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.toggleChatMuted(chat.chatId, !chat.isMuted)) {
                is TelegramActionResult.Success -> onFeedback(if (chat.isMuted) "Notifications unmuted" else "Notifications muted")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun loadChatPreview(chatId: Long, onLoaded: (List<TelegramMessageItem>) -> Unit) {
        viewModelScope.launch {
            onLoaded(tdLibEngine.fetchPreviewMessagesWithoutOpening(chatId, 10))
        }
    }

    fun switchAccount(slotId: Long) {
        viewModelScope.launch { tdLibEngine.switchToAccount(slotId) }
    }

    fun addAccount(onReadyForAuth: () -> Unit) {
        viewModelScope.launch {
            tdLibEngine.addNewAccountSlot()
            onReadyForAuth()
        }
    }

    fun logOutActiveAccount(onComplete: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.logOutActiveAccount()) {
                is TelegramActionResult.Success -> onComplete("Signed out and removed local session.")
                is TelegramActionResult.Failure -> onComplete(res.friendlyMessage)
            }
        }
    }

    companion object {
        fun factory(
            chatFolderRepository: ChatFolderRepository,
            vaultRepository: VaultRepository,
            preferencesRepository: PreferencesRepository,
            tdLibGateway: TdLibGateway,
            tdLibEngine: TdLibEngine,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ChatsViewModel(chatFolderRepository, vaultRepository, preferencesRepository, tdLibGateway, tdLibEngine) as T
        }
    }
}
