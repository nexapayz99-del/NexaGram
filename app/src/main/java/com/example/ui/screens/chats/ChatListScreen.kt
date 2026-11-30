package com.example.ui.screens.chats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.telegram.TelegramChatItem
import com.example.data.telegram.TelegramChatKind
import com.example.data.telegram.TelegramClient
import com.example.data.telegram.TelegramClientAuthState
import com.example.data.telegram.TelegramClientResult
import com.example.data.telegram.TelegramClientUpdate
import com.example.ui.components.NexagramCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TelegramAvatar
import com.example.ui.theme.LocalNexagramColors
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.ConnectionStateConnecting
import dev.g000sha256.tdl.dto.ConnectionStateConnectingToProxy
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.ConnectionStateUpdating
import dev.g000sha256.tdl.dto.ConnectionStateWaitingForNetwork
import dev.g000sha256.tdl.dto.UpdateChatDraftMessage
import dev.g000sha256.tdl.dto.UpdateChatLastMessage
import dev.g000sha256.tdl.dto.UpdateChatNotificationSettings
import dev.g000sha256.tdl.dto.UpdateChatPhoto
import dev.g000sha256.tdl.dto.UpdateChatPosition
import dev.g000sha256.tdl.dto.UpdateChatReadInbox
import dev.g000sha256.tdl.dto.UpdateChatTitle
import dev.g000sha256.tdl.dto.UpdateFile
import dev.g000sha256.tdl.dto.UpdateNewChat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ChatListFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    DIRECT("Direct"),
    GROUPS("Groups"),
    CHANNELS("Channels"),
}

data class ChatListUiState(
    val authState: TelegramClientAuthState = TelegramClientAuthState.Initializing,
    val connectionLabel: String = "Connecting…",
    val isConnected: Boolean = false,
    val chats: List<TelegramChatItem> = emptyList(),
    val totalChatCount: Int = 0,
    val totalUnreadCount: Int = 0,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isSearching: Boolean = false,
    val selectedFilter: ChatListFilter = ChatListFilter.ALL,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Pure filter helper applied to active chats or TDLib `searchChats` results.
 */
internal fun filterChatsByCategory(
    chats: List<TelegramChatItem>,
    filter: ChatListFilter,
): List<TelegramChatItem> = chats.filter { chat ->
    when (filter) {
        ChatListFilter.ALL -> true
        ChatListFilter.UNREAD -> chat.unreadCount > 0 || chat.isMarkedAsUnread
        ChatListFilter.DIRECT -> chat.kind == TelegramChatKind.PRIVATE || chat.kind == TelegramChatKind.SECRET
        ChatListFilter.GROUPS -> chat.kind == TelegramChatKind.GROUP
        ChatListFilter.CHANNELS -> chat.kind == TelegramChatKind.CHANNEL
    }
}

/**
 * ViewModel directly backed by [TelegramClient] that fetches active Telegram chats via
 * [TelegramClient.getActiveChats], searches chats by name via TDLib's [TelegramClient.searchChats],
 * and keeps titles, latest message previews, unread counts, pins, mutes, and avatars live via
 * [TelegramClient.updates].
 */
class ChatListViewModel(
    private val telegramClient: TelegramClient,
) : ViewModel() {

    private val chatsById = ConcurrentHashMap<Long, TelegramChatItem>()
    private val avatarFileToChatIds = ConcurrentHashMap<Int, MutableSet<Long>>()

    private val rawChatsFlow = MutableStateFlow<List<TelegramChatItem>>(emptyList())
    private val searchResultsFlow = MutableStateFlow<List<TelegramChatItem>?>(null)
    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(ChatListFilter.ALL)
    private val isLoading = MutableStateFlow(false)
    private val isSearching = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val searchErrorMessage = MutableStateFlow<String?>(null)

    private var searchJob: Job? = null

    private data class SearchSnapshot(
        val query: String,
        val results: List<TelegramChatItem>?,
        val searching: Boolean,
        val error: String?,
    )

    private val searchSnapshotFlow = combine(
        searchQuery,
        searchResultsFlow,
        isSearching,
        searchErrorMessage,
    ) { query, results, searching, error ->
        SearchSnapshot(
            query = query,
            results = results,
            searching = searching,
            error = error,
        )
    }

    val uiState: StateFlow<ChatListUiState> = combine(
        telegramClient.authState,
        telegramClient.connectionState,
        rawChatsFlow,
        searchSnapshotFlow,
        selectedFilter,
        isLoading,
        errorMessage,
    ) { values ->
        val auth = values[0] as TelegramClientAuthState
        val conn = values[1] as ConnectionState?
        @Suppress("UNCHECKED_CAST")
        val allChats = values[2] as List<TelegramChatItem>
        val search = values[3] as SearchSnapshot
        val filter = values[4] as ChatListFilter
        val loading = values[5] as Boolean
        val loadError = values[6] as String?

        val isQueryActive = search.query.isNotBlank()
        val sourceChats = if (isQueryActive) {
            search.results.orEmpty()
        } else {
            allChats
        }
        val filtered = filterChatsByCategory(sourceChats, filter)

        ChatListUiState(
            authState = auth,
            connectionLabel = formatChatListConnection(conn),
            isConnected = conn is ConnectionStateReady,
            chats = filtered,
            totalChatCount = allChats.size,
            totalUnreadCount = allChats.sumOf { it.unreadCount },
            searchQuery = search.query,
            isSearchActive = isQueryActive,
            isSearching = isQueryActive && search.searching,
            selectedFilter = filter,
            isLoading = loading,
            errorMessage = if (isQueryActive) search.error else loadError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatListUiState(),
    )

    init {
        viewModelScope.launch {
            telegramClient.authState.collect { state ->
                if (state is TelegramClientAuthState.Authenticated) {
                    refreshChats()
                    if (searchQuery.value.isNotBlank()) {
                        executeSearch(query = searchQuery.value, debounceMs = 0L)
                    }
                } else if (state !is TelegramClientAuthState.Error) {
                    searchJob?.cancel()
                    chatsById.clear()
                    avatarFileToChatIds.clear()
                    rawChatsFlow.value = emptyList()
                    searchQuery.value = ""
                    searchResultsFlow.value = null
                    isSearching.value = false
                    searchErrorMessage.value = null
                }
            }
        }
        viewModelScope.launch {
            telegramClient.updates.collect { event ->
                applyRealtimeUpdate(event)
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
        if (query.isBlank()) {
            searchJob?.cancel()
            searchResultsFlow.value = null
            isSearching.value = false
            searchErrorMessage.value = null
            return
        }
        executeSearch(query = query, debounceMs = SEARCH_DEBOUNCE_MS)
    }

    fun submitSearch() {
        val current = searchQuery.value
        if (current.isBlank()) return
        executeSearch(query = current, debounceMs = 0L)
    }

    private fun executeSearch(query: String, debounceMs: Long) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchResultsFlow.value = null
            isSearching.value = false
            searchErrorMessage.value = null
            return
        }
        if (telegramClient.authState.value !is TelegramClientAuthState.Authenticated) {
            searchResultsFlow.value = emptyList()
            isSearching.value = false
            return
        }

        searchJob = viewModelScope.launch {
            searchErrorMessage.value = null
            isSearching.value = true
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            when (val result = telegramClient.searchChats(query = trimmed, limit = SEARCH_LIMIT)) {
                is TelegramClientResult.Success -> {
                    if (!isActive || searchQuery.value.trim() != trimmed) return@launch
                    result.value.forEach { item ->
                        requestAvatarIfNeeded(item)
                    }
                    searchResultsFlow.value = result.value
                }
                is TelegramClientResult.Failure -> {
                    if (!isActive || searchQuery.value.trim() != trimmed) return@launch
                    searchErrorMessage.value = TelegramClient.formatAuthError(result.code, result.message).first
                }
            }
            if (searchQuery.value.trim() == trimmed) {
                isSearching.value = false
            }
        }
    }

    fun onFilterSelected(filter: ChatListFilter) {
        selectedFilter.value = filter
    }

    fun refreshChats(limit: Int = 60) {
        if (isLoading.value) return
        viewModelScope.launch {
            errorMessage.value = null
            isLoading.value = true
            when (val result = telegramClient.getActiveChats(limit = limit)) {
                is TelegramClientResult.Success -> {
                    chatsById.clear()
                    avatarFileToChatIds.clear()
                    result.value.forEach { item ->
                        chatsById[item.chatId] = item
                        requestAvatarIfNeeded(item)
                    }
                    publishSortedChats()
                    if (searchQuery.value.isNotBlank()) {
                        executeSearch(query = searchQuery.value, debounceMs = 0L)
                    }
                }
                is TelegramClientResult.Failure -> {
                    errorMessage.value = TelegramClient.formatAuthError(result.code, result.message).first
                }
            }
            isLoading.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            telegramClient.logout()
        }
    }

    private fun applyRealtimeUpdate(event: TelegramClientUpdate) {
        when (val update = event.update) {
            is UpdateNewChat -> {
                val item = TelegramClient.mapChatToItem(update.chat)
                chatsById[item.chatId] = item
                requestAvatarIfNeeded(item)
                publishSortedChats()
                syncSearchResult(item)
            }
            is UpdateChatLastMessage -> {
                val existing = chatsById[update.chatId]
                val lastMsg = update.lastMessage
                if (existing != null) {
                    val (order, pinned) = TelegramClient.extractMainListPosition(
                        update.positions,
                        existing.order,
                        existing.isPinned,
                    )
                    val updated = existing.copy(
                        lastMessagePreview = lastMsg?.let(TelegramClient::summarizeMessage) ?: existing.lastMessagePreview,
                        lastMessageTimestampSec = lastMsg?.date ?: existing.lastMessageTimestampSec,
                        isOutgoingLastMessage = lastMsg?.isOutgoing ?: existing.isOutgoingLastMessage,
                        order = order,
                        isPinned = pinned,
                    )
                    chatsById[update.chatId] = updated
                    publishSortedChats()
                    syncSearchResult(updated)
                }
            }
            is UpdateChatReadInbox -> {
                val existing = chatsById[update.chatId] ?: return
                val updated = existing.copy(
                    unreadCount = update.unreadCount,
                    lastReadInboxMessageId = update.lastReadInboxMessageId,
                )
                chatsById[update.chatId] = updated
                publishSortedChats()
                syncSearchResult(updated)
            }
            is UpdateChatPosition -> {
                val existing = chatsById[update.chatId] ?: return
                if (update.position.list is ChatListMain) {
                    val updated = existing.copy(
                        order = update.position.order,
                        isPinned = update.position.isPinned,
                    )
                    chatsById[update.chatId] = updated
                    publishSortedChats()
                    syncSearchResult(updated)
                }
            }
            is UpdateChatTitle -> {
                val existing = chatsById[update.chatId] ?: return
                val updated = existing.copy(title = update.title.ifBlank { existing.title })
                chatsById[update.chatId] = updated
                publishSortedChats()
                syncSearchResult(updated)
            }
            is UpdateChatPhoto -> {
                val existing = chatsById[update.chatId] ?: return
                val photoFile = update.photo?.small
                val updated = existing.copy(
                    avatarFileId = photoFile?.id,
                    avatarLocalPath = TelegramClient.validDownloadedPath(photoFile),
                )
                chatsById[update.chatId] = updated
                requestAvatarIfNeeded(updated)
                publishSortedChats()
                syncSearchResult(updated)
            }
            is UpdateChatDraftMessage -> {
                val existing = chatsById[update.chatId] ?: return
                val (order, pinned) = TelegramClient.extractMainListPosition(
                    update.positions,
                    existing.order,
                    existing.isPinned,
                )
                val updated = existing.copy(
                    draftText = TelegramClient.extractDraftPreview(update.draftMessage),
                    order = order,
                    isPinned = pinned,
                )
                chatsById[update.chatId] = updated
                publishSortedChats()
                syncSearchResult(updated)
            }
            is UpdateChatNotificationSettings -> {
                val existing = chatsById[update.chatId] ?: return
                val updated = existing.copy(
                    isMuted = update.notificationSettings.muteFor > 0,
                )
                chatsById[update.chatId] = updated
                publishSortedChats()
                syncSearchResult(updated)
            }
            is UpdateFile -> {
                val localPath = TelegramClient.validDownloadedPath(update.file) ?: return
                val affected = avatarFileToChatIds.remove(update.file.id) ?: return
                var changed = false
                for (chatId in affected) {
                    val existing = chatsById[chatId]
                    if (existing != null && existing.avatarLocalPath != localPath) {
                        chatsById[chatId] = existing.copy(avatarLocalPath = localPath)
                        changed = true
                    }
                }
                if (changed) publishSortedChats()
                updateSearchResultAvatars(affected, localPath)
            }
            else -> Unit
        }
    }

    private fun syncSearchResult(updated: TelegramChatItem) {
        val currentResults = searchResultsFlow.value ?: return
        if (currentResults.none { it.chatId == updated.chatId }) return
        searchResultsFlow.value = currentResults.map { item ->
            if (item.chatId == updated.chatId) updated else item
        }
    }

    private fun updateSearchResultAvatars(affectedChatIds: Set<Long>, localPath: String) {
        val currentResults = searchResultsFlow.value ?: return
        if (currentResults.none { it.chatId in affectedChatIds }) return
        searchResultsFlow.value = currentResults.map { item ->
            if (item.chatId in affectedChatIds) item.copy(avatarLocalPath = localPath) else item
        }
    }

    private fun requestAvatarIfNeeded(item: TelegramChatItem) {
        val fileId = item.avatarFileId ?: return
        if (!item.avatarLocalPath.isNullOrBlank()) return
        avatarFileToChatIds.computeIfAbsent(fileId) { ConcurrentHashMap.newKeySet() }.add(item.chatId)
        viewModelScope.launch {
            telegramClient.downloadFile(fileId, priority = 2)
        }
    }

    private fun publishSortedChats() {
        rawChatsFlow.value = chatsById.values
            .filter { it.order > 0L || it.lastMessageTimestampSec > 0 }
            .sortedWith(
                compareByDescending<TelegramChatItem> { it.order }
                    .thenByDescending { it.lastMessageTimestampSec }
                    .thenBy { it.chatId }
            )
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 220L
        private const val SEARCH_LIMIT = 60

        fun factory(telegramClient: TelegramClient): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ChatListViewModel(telegramClient) as T
            }
    }
}

/**
 * Displays active Telegram conversations fetched directly via [TelegramClient],
 * including chat titles, latest message previews, unread badges, drafts, and live updates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    telegramClient: TelegramClient,
    onChatClick: (Long) -> Unit,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChatListViewModel = viewModel(factory = ChatListViewModel.factory(telegramClient)),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalNexagramColors.current
    val focusManager = LocalFocusManager.current

    val isAuthenticated = uiState.authState is TelegramClientAuthState.Authenticated

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_nexagram_logo),
                            contentDescription = stringResource(R.string.cd_nexagram_emblem),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.chat_list_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = if (isAuthenticated && uiState.totalChatCount > 0) {
                                    "${uiState.totalChatCount} chats · ${uiState.connectionLabel}"
                                } else {
                                    "TDLib · ${uiState.connectionLabel}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.isConnected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                },
                actions = {
                    if (isAuthenticated) {
                        IconButton(
                            onClick = { viewModel.refreshChats() },
                            enabled = !uiState.isLoading,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_list_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.cd_chat_list_refresh),
                            )
                        }
                        IconButton(
                            onClick = viewModel::logout,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_list_logout_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.cd_chat_list_logout),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
            ) {
                if (isAuthenticated) {
                    ChatSearchBar(
                        query = uiState.searchQuery,
                        isSearching = uiState.isSearching,
                        onQueryChange = viewModel::onSearchQueryChange,
                        onSearchSubmit = {
                            focusManager.clearFocus()
                            viewModel.submitSearch()
                        },
                        onClear = {
                            viewModel.onSearchQueryChange("")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )

                    AnimatedVisibility(
                        visible = uiState.isSearchActive,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 2.dp)
                                .testTag("chat_list_search_status"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val statusText = when {
                                uiState.isSearching -> stringResource(R.string.chat_list_searching)
                                uiState.chats.size == 1 -> stringResource(R.string.chat_list_search_results_single)
                                else -> stringResource(R.string.chat_list_search_results_plural, uiState.chats.size)
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(ChatListFilter.entries, key = { it.name }) { filter ->
                            val selected = uiState.selectedFilter == filter
                            val chipLabel = if (filter == ChatListFilter.UNREAD && uiState.totalUnreadCount > 0) {
                                "${filter.label} (${uiState.totalUnreadCount.coerceAtMost(999)})"
                            } else {
                                filter.label
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.onFilterSelected(filter) },
                                label = { Text(chipLabel, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.testTag("chat_list_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = uiState.errorMessage != null) {
                    uiState.errorMessage?.let { error ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("chat_list_error_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        if (uiState.isSearchActive) {
                                            viewModel.submitSearch()
                                        } else {
                                            viewModel.refreshChats()
                                        }
                                    },
                                    modifier = Modifier.testTag("chat_list_retry_button"),
                                ) {
                                    Text(stringResource(R.string.chat_list_retry))
                                }
                            }
                        }
                    }
                }

                when {
                    !isAuthenticated -> {
                        UnauthenticatedChatListState(
                            gradientStart = ext.royalGradientStart,
                            gradientEnd = ext.royalGradientEnd,
                            onNavigateToLogin = onNavigateToLogin,
                        )
                    }

                    (uiState.isLoading || uiState.isSearching) && uiState.chats.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = stringResource(
                                        if (uiState.isSearching) R.string.chat_list_searching else R.string.chat_list_syncing
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }

                    uiState.chats.isEmpty() -> {
                        EmptyChatListState(
                            hasActiveFilter = uiState.isSearchActive ||
                                uiState.selectedFilter != ChatListFilter.ALL,
                            onResetFilter = {
                                viewModel.onSearchQueryChange("")
                                viewModel.onFilterSelected(ChatListFilter.ALL)
                            },
                            onRefresh = { viewModel.refreshChats() },
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_list_lazy_column"),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            items(uiState.chats, key = { it.chatId }) { chat ->
                                ChatListRow(
                                    chat = chat,
                                    highlightQuery = uiState.searchQuery.trim(),
                                    onClick = { onChatClick(chat.chatId) },
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                                    thickness = 0.75.dp,
                                    color = ext.silverHairline,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatSearchBar(
    query: String,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNexagramColors.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = modifier.testTag("chat_list_search_bar"),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.chat_list_search_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.cd_chat_list_search),
                    tint = if (query.isNotBlank()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = if (query.isNotEmpty()) 4.dp else 12.dp)
                                .size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_list_search_clear"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_chat_list_clear_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.silverHairline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_list_search_input"),
        )
    }
}

@Composable
private fun ChatListRow(
    chat: TelegramChatItem,
    highlightQuery: String,
    onClick: () -> Unit,
) {
    val formattedTime = remember(chat.lastMessageTimestampSec) {
        formatChatListTimestamp(chat.lastMessageTimestampSec)
    }
    val highlightColor = MaterialTheme.colorScheme.primary
    val titleAnnotated = remember(chat.title, highlightQuery, highlightColor) {
        buildAnnotatedString {
            if (highlightQuery.isBlank()) {
                append(chat.title)
            } else {
                val matchIndex = chat.title.indexOf(highlightQuery, ignoreCase = true)
                if (matchIndex < 0) {
                    append(chat.title)
                } else {
                    val matchEnd = matchIndex + highlightQuery.length
                    append(chat.title.substring(0, matchIndex))
                    withStyle(
                        SpanStyle(
                            color = highlightColor,
                            fontWeight = FontWeight.Bold,
                        )
                    ) {
                        append(chat.title.substring(matchIndex, matchEnd))
                    }
                    append(chat.title.substring(matchEnd))
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("chat_list_item_${chat.chatId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(52.dp)) {
            TelegramAvatar(
                title = chat.title,
                localFilePath = chat.avatarLocalPath,
                size = 50.dp,
                modifier = Modifier.align(Alignment.Center),
            )
            val kindIcon = when (chat.kind) {
                TelegramChatKind.GROUP -> Icons.Filled.Group
                TelegramChatKind.CHANNEL -> Icons.Filled.Campaign
                TelegramChatKind.SECRET -> Icons.Filled.Lock
                TelegramChatKind.PRIVATE -> null
            }
            if (kindIcon != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalNexagramColors.current.silverHairline),
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.BottomEnd),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = kindIcon,
                            contentDescription = chat.kind.label,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = titleAnnotated,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (chat.isMuted) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.NotificationsOff,
                        contentDescription = stringResource(R.string.cd_chat_muted),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (formattedTime.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chat.unreadCount > 0 && !chat.isMuted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val previewAnnotated = buildAnnotatedString {
                    if (!chat.draftText.isNullOrBlank()) {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        ) {
                            append("Draft: ")
                        }
                        append(chat.draftText)
                    } else {
                        if (chat.isOutgoingLastMessage) {
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            ) {
                                append("You: ")
                            }
                        }
                        append(chat.lastMessagePreview)
                    }
                }
                Text(
                    text = previewAnnotated,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (chat.isPinned) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = stringResource(R.string.cd_chat_pinned),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }

                if (chat.unreadCount > 0 || chat.isMarkedAsUnread) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (chat.isMuted) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ) {
                        Text(
                            text = when {
                                chat.unreadCount > 99 -> "99+"
                                chat.unreadCount > 0 -> chat.unreadCount.toString()
                                else -> "•"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (chat.isMuted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnauthenticatedChatListState(
    gradientStart: Color,
    gradientEnd: Color,
    onNavigateToLogin: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color(0x4D94B8FF)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(gradientStart, gradientEnd)))
                    .drawBehind {
                        drawCircle(
                            color = Color(0x1EFFFFFF),
                            radius = size.height * 0.9f,
                            center = Offset(size.width * 0.9f, size.height * 0.15f),
                        )
                    }
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatusPill(
                    label = stringResource(R.string.chat_list_signed_out_pill),
                    dotColor = Color.White,
                    containerColor = Color(0x2EFFFFFF),
                    contentColor = Color.White,
                )
                Text(
                    text = stringResource(R.string.chat_list_sign_in_heading),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.chat_list_sign_in_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFDCE6FA),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onNavigateToLogin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("chat_list_sign_in_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Login,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.chat_list_sign_in_button))
                }
            }
        }
    }
}

@Composable
private fun EmptyChatListState(
    hasActiveFilter: Boolean,
    onResetFilter: () -> Unit,
    onRefresh: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexagramCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = stringResource(
                        if (hasActiveFilter) R.string.chat_list_no_matches_title else R.string.chat_list_empty_title
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(
                        if (hasActiveFilter) R.string.chat_list_no_matches_body else R.string.chat_list_empty_body
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = if (hasActiveFilter) onResetFilter else onRefresh,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("chat_list_empty_action_button"),
                ) {
                    Text(
                        stringResource(
                            if (hasActiveFilter) R.string.chat_list_clear_filters else R.string.chat_list_refresh_action
                        )
                    )
                }
            }
        }
    }
}

private fun formatChatListConnection(state: ConnectionState?): String = when (state) {
    is ConnectionStateWaitingForNetwork -> "Waiting for network"
    is ConnectionStateConnectingToProxy -> "Connecting via proxy…"
    is ConnectionStateConnecting -> "Connecting…"
    is ConnectionStateUpdating -> "Syncing…"
    is ConnectionStateReady -> "Connected"
    null -> "Offline"
}

private fun formatChatListTimestamp(epochSec: Int): String {
    if (epochSec <= 0) return ""
    val msgCal = Calendar.getInstance().apply { timeInMillis = epochSec * 1000L }
    val nowCal = Calendar.getInstance()
    val pattern = when {
        msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) -> "HH:mm"
        msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) -> "MMM d"
        else -> "MMM d, yy"
    }
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(epochSec * 1000L))
}
