package com.example.ui.screens.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.VaultCategory
import com.example.data.local.VaultSourceType
import com.example.data.preferences.ChatBubbleStyle
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.VaultRepository
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TelegramActionResult
import com.example.data.telegram.TelegramChatItem
import com.example.data.telegram.TelegramChatKind
import com.example.data.telegram.TelegramMessageItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatDetailUiState(
    val chat: TelegramChatItem? = null,
    val messages: List<TelegramMessageItem> = emptyList(),
    val bubbleStyle: ChatBubbleStyle = ChatBubbleStyle.MODERN,
    val isLoadingHistory: Boolean = false,
    val isSending: Boolean = false,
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

    val uiState: StateFlow<ChatDetailUiState> = combine(
        tdLibEngine.observeChat(chatId),
        tdLibEngine.observeMessages(chatId),
        preferencesRepository.preferencesFlow,
        isLoadingHistory,
        isSending,
        errorMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val messages = values[1] as List<TelegramMessageItem>
        val prefs = values[2] as com.example.data.preferences.NexagramPreferences
        ChatDetailUiState(
            chat = values[0] as TelegramChatItem?,
            messages = messages,
            bubbleStyle = prefs.chatBubbleStyle,
            isLoadingHistory = values[3] as Boolean,
            isSending = values[4] as Boolean,
            errorMessage = values[5] as String?,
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

    fun sendMessage(text: String, onSent: () -> Unit) {
        if (text.isBlank() || isSending.value) return
        viewModelScope.launch {
            isSending.value = true
            errorMessage.value = null
            when (val res = tdLibEngine.sendTextMessage(chatId, text)) {
                is TelegramActionResult.Success -> onSent()
                is TelegramActionResult.Failure -> errorMessage.value = res.friendlyMessage
            }
            isSending.value = false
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
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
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
