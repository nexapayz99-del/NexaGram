package com.example.ui.screens.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.VaultCategory
import com.example.data.local.VaultSourceType
import com.example.data.preferences.ChatBackgroundPreset
import com.example.data.preferences.ChatBubbleStyle
import com.example.data.preferences.MicAppearanceStyle
import com.example.data.preferences.NexagramPreferences
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.VaultRepository
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TelegramActionResult
import com.example.data.telegram.TelegramChatItem
import com.example.data.telegram.TelegramChatKind
import com.example.data.telegram.TelegramFileTransfer
import com.example.data.telegram.TelegramMessageItem
import com.example.data.telegram.TelegramVoiceCallSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatDetailUiState(
    val chat: TelegramChatItem? = null,
    val messages: List<TelegramMessageItem> = emptyList(),
    val availableForwardChats: List<TelegramChatItem> = emptyList(),
    val trackedFiles: Map<Int, TelegramFileTransfer> = emptyMap(),
    val activeGroupCall: TelegramVoiceCallSnapshot? = null,
    val bubbleStyle: ChatBubbleStyle = ChatBubbleStyle.MODERN,
    val backgroundPreset: ChatBackgroundPreset = ChatBackgroundPreset.ROYAL_CLEAN,
    val micAppearanceStyle: MicAppearanceStyle = MicAppearanceStyle.CLASSIC_SILVER,
    val nonBlinkingMicIndicator: Boolean = false,
    val isLoadingHistory: Boolean = false,
    val isSending: Boolean = false,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<TelegramMessageItem> = emptyList(),
    val isSearching: Boolean = false,
    val replyingTo: TelegramMessageItem? = null,
    val editingMessage: TelegramMessageItem? = null,
    val errorMessage: String? = null,
)

class ChatDetailViewModel(
    private val chatId: Long,
    private val tdLibEngine: TdLibEngine,
    private val vaultRepository: VaultRepository,
    preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val isLoadingHistory = MutableStateFlow(false)
    private val isSending = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val isSearchActive = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val searchResults = MutableStateFlow<List<TelegramMessageItem>>(emptyList())
    private val isSearching = MutableStateFlow(false)
    private val replyingTo = MutableStateFlow<TelegramMessageItem?>(null)
    private val editingMessage = MutableStateFlow<TelegramMessageItem?>(null)

    private data class InteractionSlice(
        val isLoadingHistory: Boolean,
        val isSending: Boolean,
        val errorMessage: String?,
        val replyingTo: TelegramMessageItem?,
        val editingMessage: TelegramMessageItem?,
    )

    private data class SearchSlice(
        val isSearchActive: Boolean,
        val searchQuery: String,
        val searchResults: List<TelegramMessageItem>,
        val isSearching: Boolean,
    )

    private data class EngineSlice(
        val chat: TelegramChatItem?,
        val messages: List<TelegramMessageItem>,
        val allChats: List<TelegramChatItem>,
        val trackedFiles: Map<Int, TelegramFileTransfer>,
        val activeGroupCalls: Map<Int, TelegramVoiceCallSnapshot>,
    )

    private val interactionSlice = combine(
        isLoadingHistory,
        isSending,
        errorMessage,
        replyingTo,
        editingMessage,
    ) { loading, sending, err, reply, edit ->
        InteractionSlice(loading, sending, err, reply, edit)
    }

    private val searchSlice = combine(
        isSearchActive,
        searchQuery,
        searchResults,
        isSearching,
    ) { active, query, results, searching ->
        SearchSlice(active, query, results, searching)
    }

    private val engineSlice = combine(
        tdLibEngine.observeChat(chatId),
        tdLibEngine.observeMessages(chatId),
        tdLibEngine.chats,
        tdLibEngine.trackedFiles,
        tdLibEngine.activeGroupCalls,
    ) { chat, msgs, allChats, files, calls ->
        EngineSlice(chat, msgs, allChats, files, calls)
    }

    val uiState: StateFlow<ChatDetailUiState> = combine(
        engineSlice,
        preferencesRepository.preferencesFlow,
        interactionSlice,
        searchSlice,
    ) { engine, prefs, interaction, search ->
        val callId = engine.chat?.activeGroupCallId ?: 0
        ChatDetailUiState(
            chat = engine.chat,
            messages = engine.messages,
            availableForwardChats = engine.allChats.filter { it.chatId != chatId },
            trackedFiles = engine.trackedFiles,
            activeGroupCall = if (callId > 0) engine.activeGroupCalls[callId] else null,
            bubbleStyle = prefs.chatBubbleStyle,
            backgroundPreset = prefs.chatBackgroundPreset,
            micAppearanceStyle = prefs.micAppearanceStyle,
            nonBlinkingMicIndicator = prefs.nonBlinkingMicIndicator,
            isLoadingHistory = interaction.isLoadingHistory,
            isSending = interaction.isSending,
            isSearchActive = search.isSearchActive,
            searchQuery = search.searchQuery,
            searchResults = search.searchResults,
            isSearching = search.isSearching,
            replyingTo = interaction.replyingTo,
            editingMessage = interaction.editingMessage,
            errorMessage = interaction.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatDetailUiState(isLoadingHistory = true),
    )

    init {
        viewModelScope.launch {
            isLoadingHistory.value = true
            when (val res = tdLibEngine.openChatAndSyncHistory(chatId)) {
                is TelegramActionResult.Success -> errorMessage.value = null
                is TelegramActionResult.Failure -> errorMessage.value = res.friendlyMessage
            }
            isLoadingHistory.value = false
        }
    }

    fun loadOlderMessages() {
        val oldestId = uiState.value.messages.lastOrNull()?.messageId ?: return
        if (isLoadingHistory.value) return
        viewModelScope.launch {
            isLoadingHistory.value = true
            when (val res = tdLibEngine.loadChatHistory(chatId, oldestId, 40)) {
                is TelegramActionResult.Success -> errorMessage.value = null
                is TelegramActionResult.Failure -> errorMessage.value = res.friendlyMessage
            }
            isLoadingHistory.value = false
        }
    }

    fun toggleSearch(active: Boolean) {
        isSearchActive.value = active
        if (!active) {
            searchQuery.value = ""
            searchResults.value = emptyList()
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        if (query.isBlank()) {
            searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            isSearching.value = true
            searchResults.value = tdLibEngine.searchMessagesInChat(chatId, query)
            isSearching.value = false
        }
    }

    fun startReply(message: TelegramMessageItem) {
        editingMessage.value = null
        replyingTo.value = message
    }

    fun startEdit(message: TelegramMessageItem) {
        replyingTo.value = null
        editingMessage.value = message
    }

    fun clearComposerMode() {
        replyingTo.value = null
        editingMessage.value = null
    }

    fun saveDraft(text: String) {
        if (editingMessage.value != null) return
        viewModelScope.launch {
            tdLibEngine.saveDraft(chatId, text)
        }
    }

    fun sendOrEditText(text: String, onDone: () -> Unit) {
        if (text.isBlank() || isSending.value) return
        val editTarget = editingMessage.value
        val replyTarget = replyingTo.value
        viewModelScope.launch {
            isSending.value = true
            errorMessage.value = null
            val res = if (editTarget != null) {
                tdLibEngine.editTextMessage(chatId, editTarget.messageId, text)
            } else {
                tdLibEngine.sendTextMessage(chatId, text, replyTarget?.messageId)
            }
            when (res) {
                is TelegramActionResult.Success -> {
                    replyingTo.value = null
                    editingMessage.value = null
                    onDone()
                }
                is TelegramActionResult.Failure -> errorMessage.value = res.friendlyMessage
            }
            isSending.value = false
        }
    }

    fun sendPhoto(localPath: String, caption: String, onFeedback: (String) -> Unit) {
        if (isSending.value) return
        val replyId = replyingTo.value?.messageId
        viewModelScope.launch {
            isSending.value = true
            when (val res = tdLibEngine.sendPhotoMessage(chatId, localPath, caption, replyId)) {
                is TelegramActionResult.Success -> {
                    replyingTo.value = null
                    onFeedback("Photo queued via TDLib")
                }
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
            isSending.value = false
        }
    }

    fun sendVideo(localPath: String, caption: String, onFeedback: (String) -> Unit) {
        if (isSending.value) return
        val replyId = replyingTo.value?.messageId
        viewModelScope.launch {
            isSending.value = true
            when (val res = tdLibEngine.sendVideoMessage(chatId, localPath, caption, replyId)) {
                is TelegramActionResult.Success -> {
                    replyingTo.value = null
                    onFeedback("Video queued via TDLib")
                }
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
            isSending.value = false
        }
    }

    fun sendDocument(localPath: String, caption: String, onFeedback: (String) -> Unit) {
        if (isSending.value) return
        val replyId = replyingTo.value?.messageId
        viewModelScope.launch {
            isSending.value = true
            when (val res = tdLibEngine.sendDocumentMessage(chatId, localPath, caption, replyId)) {
                is TelegramActionResult.Success -> {
                    replyingTo.value = null
                    onFeedback("Document queued via TDLib")
                }
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
            isSending.value = false
        }
    }

    fun sendVoiceNote(localPath: String, durationSec: Int, onFeedback: (String) -> Unit) {
        if (isSending.value) return
        val replyId = replyingTo.value?.messageId
        viewModelScope.launch {
            isSending.value = true
            when (val res = tdLibEngine.sendVoiceNoteMessage(chatId, localPath, durationSec, replyId)) {
                is TelegramActionResult.Success -> {
                    replyingTo.value = null
                    onFeedback("Voice note sent (${durationSec}s)")
                }
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
            isSending.value = false
        }
    }

    fun deleteMessage(message: TelegramMessageItem, revoke: Boolean, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.deleteMessages(chatId, longArrayOf(message.messageId), revoke)) {
                is TelegramActionResult.Success -> onFeedback(if (revoke) "Deleted for everyone" else "Deleted message")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun forwardMessage(message: TelegramMessageItem, toChat: TelegramChatItem, onFeedback: (String) -> Unit) {
        if (!message.canBeSaved || uiState.value.chat?.hasProtectedContent == true) {
            onFeedback("Protected messages cannot be forwarded.")
            return
        }
        viewModelScope.launch {
            when (val res = tdLibEngine.forwardMessage(chatId, toChat.chatId, message.messageId)) {
                is TelegramActionResult.Success -> onFeedback("Forwarded to ${toChat.title}")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun togglePinMessage(message: TelegramMessageItem, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.togglePinMessage(chatId, message.messageId, !message.isPinned)) {
                is TelegramActionResult.Success -> onFeedback(if (message.isPinned) "Message unpinned" else "Message pinned")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun reactToMessage(message: TelegramMessageItem, emoji: String, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.addEmojiReaction(chatId, message.messageId, emoji)) {
                is TelegramActionResult.Success -> onFeedback("Reacted with $emoji")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun downloadMedia(message: TelegramMessageItem, onFeedback: (String) -> Unit) {
        val fileId = message.mediaFileId ?: return
        if (!message.canBeSaved || message.isSelfDestructing || uiState.value.chat?.hasProtectedContent == true) {
            onFeedback("Protected or self-destructing media cannot be downloaded locally.")
            return
        }
        viewModelScope.launch {
            val label = message.mediaFileName ?: message.mediaBadge ?: message.mediaKind.label
            when (val res = tdLibEngine.downloadMediaFile(fileId, label, message.mediaKind, chatId, message.messageId)) {
                is TelegramActionResult.Success -> onFeedback("Downloading $label…")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun cancelDownload(fileId: Int) {
        viewModelScope.launch {
            tdLibEngine.cancelFileDownload(fileId)
        }
    }

    fun inspectGroupCall(groupCallId: Int, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.inspectGroupCall(groupCallId)) {
                is TelegramActionResult.Success -> Unit
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun toggleSelfMuteInGroupCall(groupCallId: Int, mute: Boolean, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.toggleSelfMuteInGroupCall(groupCallId, mute)) {
                is TelegramActionResult.Success -> onFeedback(if (mute) "Microphone muted" else "Microphone unmuted")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun leaveGroupCall(groupCallId: Int, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.leaveGroupCall(groupCallId)) {
                is TelegramActionResult.Success -> onFeedback("Left voice chat")
                is TelegramActionResult.Failure -> onFeedback(res.friendlyMessage)
            }
        }
    }

    fun archiveEligibleMessage(
        message: TelegramMessageItem,
        onResult: (String) -> Unit,
    ) {
        val chat = uiState.value.chat
        if (!message.canBeSaved || message.isSelfDestructing || chat?.hasProtectedContent == true) {
            onResult("Protected or self-destructing messages cannot be archived.")
            return
        }
        val body = buildString {
            message.mediaBadge?.let { append("[$it] ") }
            append(message.text)
        }.trim()
        if (body.isBlank()) {
            onResult("No text content available to archive.")
            return
        }
        viewModelScope.launch {
            val source = when (chat?.kind) {
                TelegramChatKind.PRIVATE, TelegramChatKind.SECRET -> VaultSourceType.PRIVATE_CHAT
                TelegramChatKind.GROUP -> VaultSourceType.GROUP
                TelegramChatKind.CHANNEL -> VaultSourceType.CHANNEL
                null -> VaultSourceType.MANUAL_CAPTURE
            }
            vaultRepository.archiveMessage(
                senderName = message.senderLabel,
                senderHandle = "",
                senderTelegramId = message.senderUserId?.toString().orEmpty(),
                chatTitle = chat?.title ?: "Telegram Chat",
                messageBody = body,
                category = VaultCategory.IMPORTANT,
                sourceType = source,
                evidenceNotes = "Archived from synced Telegram chat #$chatId (msg #${message.messageId})",
                originalTimestampMillis = message.timestampSec.toLong() * 1000L,
            )
            onResult("Message archived to local Vault with SHA-256 hash.")
        }
    }

    override fun onCleared() {
        super.onCleared()
        CoroutineScope(Dispatchers.IO).launch {
            tdLibEngine.closeChat(chatId)
        }
    }

    companion object {
        fun factory(
            chatId: Long,
            tdLibEngine: TdLibEngine,
            vaultRepository: VaultRepository,
            preferencesRepository: PreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ChatDetailViewModel(chatId, tdLibEngine, vaultRepository, preferencesRepository) as T
        }
    }
}
