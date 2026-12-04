package com.example.ui.screens.chats

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.media.MediaHelper
import com.example.data.media.VoiceNoteRecorder
import com.example.data.preferences.ChatBubbleStyle
import com.example.data.repository.formatByteSize
import com.example.data.telegram.TelegramFileTransfer
import com.example.data.telegram.TelegramMediaKind
import com.example.data.telegram.TelegramMessageItem
import com.example.ui.components.FullScreenImageViewerDialog
import com.example.ui.components.InlineAudioPlayer
import com.example.ui.components.TelegramAvatar
import com.example.ui.components.VideoPlayerDialog
import com.example.ui.screens.voice.VoiceChatSheet
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatDetailScreen(
    viewModel: ChatDetailViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = LocalNexagramColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var composerText by remember { mutableStateOf("") }
    var draftInitialized by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var showFilterBar by remember { mutableStateOf(false) }
    var showVoiceChatSheet by remember { mutableStateOf(false) }
    var actionTargetMessage by remember { mutableStateOf<TelegramMessageItem?>(null) }
    var forwardTargetMessage by remember { mutableStateOf<TelegramMessageItem?>(null) }
    var showBulkForwardSheet by remember { mutableStateOf(false) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    var viewingImagePath by remember { mutableStateOf<Pair<String, String>?>(null) }
    var viewingVideoPath by remember { mutableStateOf<Pair<String, String>?>(null) }

    BackHandler(enabled = uiState.isSelectionMode) {
        viewModel.clearSelection()
    }

    // Voice note recorder state
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }

    val showScrollToBottom by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    // Initialize draft once chat metadata loads
    LaunchedEffect(uiState.chat?.draftText) {
        if (!draftInitialized && !uiState.chat?.draftText.isNullOrBlank()) {
            composerText = uiState.chat?.draftText.orEmpty()
            draftInitialized = true
        }
    }

    // Populate text when entering edit mode
    LaunchedEffect(uiState.editingMessage?.messageId) {
        uiState.editingMessage?.let { target ->
            composerText = target.text
        }
    }

    // Recording elapsed timer
    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            recordingSeconds = 0
            while (isRecordingVoice) {
                delay(1000L)
                recordingSeconds += 1
            }
        }
    }

    // Save draft and clean up active voice recorder on exit
    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.stopAndDiscard()
            viewModel.saveDraft(composerText)
        }
    }

    // Zero-permission Photo Picker & SAF launchers
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val staged = MediaHelper.stageUriToCache(context, uri, "photo")
                if (staged != null) {
                    val caption = composerText
                    composerText = ""
                    viewModel.sendPhoto(staged.localPath, caption) { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                } else {
                    snackbarHostState.showSnackbar("Unable to read selected photo.")
                }
            }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val staged = MediaHelper.stageUriToCache(context, uri, "video")
                if (staged != null) {
                    val caption = composerText
                    composerText = ""
                    viewModel.sendVideo(staged.localPath, caption) { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                } else {
                    snackbarHostState.showSnackbar("Unable to read selected video.")
                }
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val staged = MediaHelper.stageUriToCache(context, uri, "doc")
                if (staged != null) {
                    val caption = composerText
                    composerText = ""
                    viewModel.sendDocument(staged.localPath, caption) { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                } else {
                    snackbarHostState.showSnackbar("Unable to read selected document.")
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val started = voiceRecorder.startRecording()
            isRecordingVoice = started
            if (!started) {
                coroutineScope.launch { snackbarHostState.showSnackbar("Unable to start microphone recorder on this device.") }
            }
        } else {
            coroutineScope.launch { snackbarHostState.showSnackbar("Microphone permission is required to record voice notes.") }
        }
    }

    val startVoiceRecording: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val started = voiceRecorder.startRecording()
            isRecordingVoice = started
            if (!started) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Unable to start voice recorder on this device.")
                }
            }
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val messageLookup = remember(uiState.messages) {
        uiState.messages.associateBy { it.messageId }
    }
    val displayedMessages = if (uiState.isSearchActive && uiState.searchQuery.isNotBlank()) {
        uiState.searchResults
    } else {
        uiState.filteredMessages
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (uiState.isSelectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = viewModel::clearSelection,
                            modifier = Modifier.testTag("chat_detail_clear_selection"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Exit multi-select")
                        }
                    },
                    title = {
                        Text(
                            text = "${uiState.selectedMessageIds.size} selected",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = viewModel::selectAllVisible,
                            modifier = Modifier.testTag("chat_detail_select_all"),
                        ) {
                            Icon(Icons.Filled.SelectAll, contentDescription = "Select all visible messages")
                        }
                        IconButton(
                            onClick = { showBulkForwardSheet = true },
                            modifier = Modifier.testTag("chat_detail_bulk_forward"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Forward, contentDescription = "Forward selected messages")
                        }
                        IconButton(
                            onClick = {
                                val transcript = viewModel.buildSelectedTranscript()
                                if (transcript != null) {
                                    clipboard.setText(AnnotatedString(transcript))
                                    viewModel.clearSelection()
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Selected messages copied") }
                                } else {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Protected or secret messages cannot be copied.")
                                    }
                                }
                            },
                            modifier = Modifier.testTag("chat_detail_bulk_copy"),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy selected messages")
                        }
                        IconButton(
                            onClick = {
                                val transcript = viewModel.buildSelectedTranscript()
                                if (transcript != null) {
                                    sharePlainText(context, transcript)
                                    viewModel.clearSelection()
                                } else {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Protected or secret messages cannot be shared.")
                                    }
                                }
                            },
                            modifier = Modifier.testTag("chat_detail_bulk_share"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share selected messages")
                        }
                        IconButton(
                            onClick = {
                                viewModel.bulkArchiveSelected { feedback ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                                }
                            },
                            modifier = Modifier.testTag("chat_detail_bulk_archive"),
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Archive selected to Vault")
                        }
                        IconButton(
                            onClick = { showBulkDeleteDialog = true },
                            modifier = Modifier.testTag("chat_detail_bulk_delete"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete selected messages",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("chat_detail_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to chats",
                            )
                        }
                    },
                    title = {
                        if (uiState.isSearchActive) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = viewModel::updateSearchQuery,
                                placeholder = { Text("Search messages…") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_detail_search_input"),
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TelegramAvatar(
                                    title = uiState.chat?.title ?: "Chat",
                                    localFilePath = uiState.chat?.avatarLocalPath,
                                    size = 38.dp,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.chat?.title ?: "Conversation",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            append(uiState.chat?.kind?.label ?: "Telegram")
                                            if (uiState.chat?.hasProtectedContent == true) append(" · Protected")
                                            if ((uiState.chat?.activeGroupCallId ?: 0) > 0) append(" · Voice Chat Live")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        val callId = uiState.chat?.activeGroupCallId ?: 0
                        if (callId > 0 && !uiState.isSearchActive) {
                            IconButton(
                                onClick = { showVoiceChatSheet = true },
                                modifier = Modifier.testTag("chat_detail_voice_chat_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = "Open group voice chat",
                                    tint = ext.verified,
                                )
                            }
                        }
                        if (!uiState.isSearchActive) {
                            IconButton(
                                onClick = { showFilterBar = !showFilterBar },
                                modifier = Modifier.testTag("chat_detail_filter_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FilterList,
                                    contentDescription = "Filter messages by type",
                                    tint = if (showFilterBar || uiState.messageFilter != ChatMessageFilter.ALL) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.toggleSearch(!uiState.isSearchActive) },
                            modifier = Modifier.testTag("chat_detail_search_button"),
                        ) {
                            Icon(
                                imageVector = if (uiState.isSearchActive) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = if (uiState.isSearchActive) "Close search" else "Search messages",
                            )
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (showScrollToBottom) {
                SmallFloatingActionButton(
                    onClick = {
                        coroutineScope.launch { listState.animateScrollToItem(0) }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("chat_detail_scroll_bottom_fab"),
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll to newest message")
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                HorizontalDivider(color = ext.silverHairline)

                // Reply or Edit Context Banner
                val bannerTarget = uiState.editingMessage ?: uiState.replyingTo
                if (bannerTarget != null) {
                    val isEdit = uiState.editingMessage != null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEdit) "Editing message" else "Replying to ${bannerTarget.senderLabel}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = bannerTarget.text.ifBlank { bannerTarget.mediaBadge ?: "Media message" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isEdit) composerText = ""
                                viewModel.clearComposerMode()
                            },
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply or edit")
                        }
                    }
                }

                if (showEmojiBar) {
                    EmojiPickerBar(
                        onSelectEmoji = { emoji -> composerText += emoji },
                    )
                }

                if (isRecordingVoice) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Recording microphone active",
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recording voice note · ${formatDuration(recordingSeconds)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        Row {
                            TextButton(
                                onClick = {
                                    voiceRecorder.stopAndDiscard()
                                    isRecordingVoice = false
                                },
                            ) {
                                Text("Cancel")
                            }
                            IconButton(
                                onClick = {
                                    isRecordingVoice = false
                                    val finalized = voiceRecorder.stopAndFinalize()
                                    if (finalized != null) {
                                        viewModel.sendVoiceNote(finalized.first, finalized.second) { msg ->
                                            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    } else {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Voice recording was empty or cancelled.")
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("chat_detail_stop_send_voice"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Stop and send voice note",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { showEmojiBar = !showEmojiBar },
                            modifier = Modifier.testTag("chat_detail_emoji_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mood,
                                contentDescription = "Toggle emoji picker",
                                tint = if (showEmojiBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { showAttachmentSheet = true },
                            modifier = Modifier.testTag("chat_detail_attach_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AttachFile,
                                contentDescription = "Attach photo, video, or document",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedTextField(
                            value = composerText,
                            onValueChange = { next ->
                                composerText = next
                                if (next.isNotBlank()) {
                                    viewModel.notifyTyping()
                                }
                            },
                            placeholder = {
                                Text(
                                    if (uiState.editingMessage != null) "Edit message…" else "Message…",
                                )
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_detail_message_input"),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        if (composerText.isNotBlank() || uiState.editingMessage != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(46.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        val payload = composerText
                                        viewModel.sendOrEditText(payload) {
                                            composerText = ""
                                        }
                                    },
                                    enabled = composerText.isNotBlank() && !uiState.isSending,
                                    modifier = Modifier.testTag("chat_detail_send_button"),
                                ) {
                                    if (uiState.isSending) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send message",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(46.dp),
                            ) {
                                IconButton(
                                    onClick = startVoiceRecording,
                                    modifier = Modifier.testTag("chat_detail_record_voice_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = "Record voice note",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            ChatBackgroundLayer(preset = uiState.backgroundPreset)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
            ) {
                if (uiState.ghostHoldReadReceipts && !uiState.isSelectionMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_detail_ghost_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (uiState.ghostMarkReadAfterSend) {
                                        "Ghost Mode: Read receipts held · Marks read on send"
                                    } else {
                                        "Ghost Mode: Read receipts held"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            TextButton(
                                onClick = {
                                    viewModel.markMessagesRead { feedback ->
                                        coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                                    }
                                },
                                modifier = Modifier.testTag("chat_detail_ghost_mark_read"),
                            ) {
                                Text("Mark Read")
                            }
                        }
                    }
                }

                val pinnedMsg = uiState.pinnedMessage
                if (pinnedMsg != null && !uiState.isSelectionMode && !uiState.isSearchActive) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val targetIndex = displayedMessages.indexOfFirst { it.messageId == pinnedMsg.messageId }
                                if (targetIndex >= 0) {
                                    coroutineScope.launch { listState.animateScrollToItem(targetIndex) }
                                } else {
                                    viewModel.setMessageFilter(ChatMessageFilter.PINNED)
                                }
                            }
                            .testTag("chat_detail_pinned_banner"),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = "Pinned message",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pinned Message · ${pinnedMsg.senderLabel}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = pinnedMsg.text.ifBlank { pinnedMsg.mediaBadge ?: pinnedMsg.mediaKind.label },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            HorizontalDivider(color = ext.silverHairline)
                        }
                    }
                }

                if ((showFilterBar || uiState.messageFilter != ChatMessageFilter.ALL) && !uiState.isSearchActive) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(ChatMessageFilter.entries, key = { it.name }) { filter ->
                                FilterChip(
                                    selected = uiState.messageFilter == filter,
                                    onClick = { viewModel.setMessageFilter(filter) },
                                    label = { Text(filter.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.testTag("chat_filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                uiState.errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }

                if (uiState.isSearching) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (displayedMessages.isEmpty() && uiState.isLoadingHistory) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (displayedMessages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when {
                                uiState.isSearchActive -> "No matching messages found in this chat."
                                uiState.messageFilter != ChatMessageFilter.ALL ->
                                    "No ${uiState.messageFilter.label.lowercase()} messages in loaded history."
                                else -> "No messages loaded yet. Pull older history or send a message below."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val lastReadOutboxId = uiState.chat?.lastReadOutboxMessageId ?: 0L
                    val lastReadInboxId = uiState.chat?.lastReadInboxMessageId ?: 0L

                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(displayedMessages, key = { _, msg -> msg.messageId }) { index, msg ->
                            val olderMsg = displayedMessages.getOrNull(index + 1)
                            val showDateSeparator = olderMsg == null ||
                                dayKey(olderMsg.timestampSec) != dayKey(msg.timestampSec)
                            val showUnreadSeparator = !uiState.isSearchActive &&
                                lastReadInboxId > 0L &&
                                !msg.isOutgoing &&
                                msg.messageId > lastReadInboxId &&
                                (olderMsg == null || olderMsg.messageId <= lastReadInboxId)
                            val isSelected = msg.messageId in uiState.selectedMessageIds

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (showDateSeparator) {
                                    DateSeparatorPill(label = formatDayHeader(msg.timestampSec))
                                }
                                if (showUnreadSeparator) {
                                    UnreadSeparatorPill()
                                }
                                MessageBubbleRow(
                                    message = msg,
                                    repliedMessage = msg.replyToMessageId?.let { messageLookup[it] },
                                    transfer = msg.mediaFileId?.let { uiState.trackedFiles[it] },
                                    isReadByRecipient = msg.isOutgoing && lastReadOutboxId >= msg.messageId,
                                    bubbleStyle = uiState.bubbleStyle,
                                    isSelectionMode = uiState.isSelectionMode,
                                    isSelected = isSelected,
                                    onToggleSelect = { viewModel.toggleMessageSelection(msg.messageId) },
                                    onLongClick = {
                                        if (uiState.isSelectionMode) {
                                            viewModel.toggleMessageSelection(msg.messageId)
                                        } else {
                                            actionTargetMessage = msg
                                        }
                                    },
                                    onDownloadMedia = {
                                        viewModel.downloadMedia(msg) { feedback ->
                                            coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                                        }
                                    },
                                    onCancelDownload = { fileId -> viewModel.cancelDownload(fileId) },
                                    onOpenImage = { path, title -> viewingImagePath = path to title },
                                    onOpenVideo = { path, title -> viewingVideoPath = path to title },
                                    onReactionClick = { emoji ->
                                        viewModel.reactToMessage(msg, emoji) { feedback ->
                                            coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                                        }
                                    },
                                )
                            }
                        }

                        if (!uiState.isSearchActive) {
                            item(key = "load_older_footer") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (uiState.isLoadingHistory) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    } else {
                                        TextButton(onClick = viewModel::loadOlderMessages) {
                                            Text("Load older messages")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    actionTargetMessage?.let { msg ->
        MessageActionsSheet(
            message = msg,
            chatHasProtectedContent = uiState.chat?.hasProtectedContent == true,
            onReact = { emoji ->
                viewModel.reactToMessage(msg, emoji) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onReply = { viewModel.startReply(msg) },
            onSelectMultiple = { viewModel.startSelectionWith(msg.messageId) },
            onEdit = { viewModel.startEdit(msg) },
            onCopy = {
                clipboard.setText(AnnotatedString(msg.text))
                coroutineScope.launch { snackbarHostState.showSnackbar("Message text copied") }
            },
            onShare = {
                sharePlainText(context, "${msg.senderLabel}: ${msg.text}")
            },
            onForward = { forwardTargetMessage = msg },
            onTogglePin = {
                viewModel.togglePinMessage(msg) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onArchiveToVault = {
                viewModel.archiveEligibleMessage(msg) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onDeleteForMe = {
                viewModel.deleteMessage(msg, revoke = false) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onDeleteForEveryone = {
                viewModel.deleteMessage(msg, revoke = true) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onDismiss = { actionTargetMessage = null },
        )
    }

    forwardTargetMessage?.let { msg ->
        ForwardTargetSheet(
            chats = uiState.availableForwardChats,
            title = "Forward Message To",
            onSelectChat = { targetChat ->
                viewModel.forwardMessage(msg, targetChat) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onDismiss = { forwardTargetMessage = null },
        )
    }

    if (showBulkForwardSheet && uiState.isSelectionMode) {
        ForwardTargetSheet(
            chats = uiState.availableForwardChats,
            title = "Forward ${uiState.selectedMessageIds.size} Message(s) To",
            onSelectChat = { targetChat ->
                viewModel.bulkForwardSelected(targetChat) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onDismiss = { showBulkForwardSheet = false },
        )
    }

    if (showBulkDeleteDialog && uiState.isSelectionMode) {
        val count = uiState.selectedMessageIds.size
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            title = { Text("Delete $count Selected Message(s)?") },
            text = {
                Text("Choose whether to remove these messages only on your account or delete for everyone where Telegram permits.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBulkDeleteDialog = false
                        viewModel.bulkDeleteSelected(revoke = true) { feedback ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                        }
                    },
                ) {
                    Text("Delete for Everyone", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showBulkDeleteDialog = false }) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = {
                            showBulkDeleteDialog = false
                            viewModel.bulkDeleteSelected(revoke = false) { feedback ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                            }
                        },
                    ) {
                        Text("Delete for Me")
                    }
                }
            },
        )
    }

    if (showAttachmentSheet) {
        AttachmentPickerSheet(
            onPickPhoto = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickVideo = {
                videoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onPickDocument = {
                documentPickerLauncher.launch(arrayOf("*/*"))
            },
            onRecordVoiceNote = startVoiceRecording,
            onDismiss = { showAttachmentSheet = false },
        )
    }

    if (showVoiceChatSheet && (uiState.chat?.activeGroupCallId ?: 0) > 0) {
        val callId = uiState.chat!!.activeGroupCallId
        VoiceChatSheet(
            groupCallId = callId,
            chatTitle = uiState.chat?.title ?: "Group",
            snapshot = uiState.activeGroupCall,
            micAppearanceStyle = uiState.micAppearanceStyle,
            nonBlinkingMicIndicator = uiState.nonBlinkingMicIndicator,
            onToggleNonBlinkingMic = viewModel::setNonBlinkingMicIndicator,
            onRefresh = {
                viewModel.inspectGroupCall(callId) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onToggleSelfMute = { mute ->
                viewModel.toggleSelfMuteInGroupCall(callId, mute) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onLeaveCall = {
                viewModel.leaveGroupCall(callId) { feedback ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(feedback) }
                }
            },
            onDismiss = { showVoiceChatSheet = false },
        )
    }

    viewingImagePath?.let { (path, title) ->
        FullScreenImageViewerDialog(
            localPath = path,
            title = title,
            onDismiss = { viewingImagePath = null },
        )
    }

    viewingVideoPath?.let { (path, title) ->
        VideoPlayerDialog(
            localPath = path,
            title = title,
            onDismiss = { viewingVideoPath = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    message: TelegramMessageItem,
    repliedMessage: TelegramMessageItem?,
    transfer: TelegramFileTransfer?,
    isReadByRecipient: Boolean,
    bubbleStyle: ChatBubbleStyle,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onLongClick: () -> Unit,
    onDownloadMedia: () -> Unit,
    onCancelDownload: (Int) -> Unit,
    onOpenImage: (String, String) -> Unit,
    onOpenVideo: (String, String) -> Unit,
    onReactionClick: (String) -> Unit,
) {
    val ext = LocalNexagramColors.current
    val radius = bubbleStyle.cornerDp.dp
    val bubbleShape = if (message.isOutgoing) {
        RoundedCornerShape(topStart = radius, topEnd = 4.dp, bottomEnd = radius, bottomStart = radius)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = radius, bottomEnd = radius, bottomStart = radius)
    }
    val bubbleColor = if (message.isOutgoing) ext.outgoingBubble else ext.incomingBubble
    val textColor = if (message.isOutgoing) ext.onOutgoingBubble else ext.onIncomingBubble
    val metaColor = if (message.isOutgoing) {
        ext.onOutgoingBubble.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val effectivePath = transfer?.localPath?.takeIf { File(it).exists() }
        ?: message.mediaLocalPath?.takeIf { File(it).exists() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .padding(vertical = if (isSelected) 2.dp else 0.dp),
    ) {
        if (isSelectionMode) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier
                    .align(if (message.isOutgoing) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 6.dp)
                    .size(20.dp),
            )
        }
        Surface(
            shape = bubbleShape,
            color = bubbleColor,
            border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier
                .align(if (message.isOutgoing) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = 320.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {
                        if (isSelectionMode) {
                            onToggleSelect()
                        } else if (effectivePath != null) {
                            when (message.mediaKind) {
                                TelegramMediaKind.PHOTO -> onOpenImage(effectivePath, message.senderLabel)
                                TelegramMediaKind.VIDEO, TelegramMediaKind.ANIMATION ->
                                    onOpenVideo(effectivePath, message.mediaFileName ?: "Video")
                                else -> onLongClick()
                            }
                        } else if (message.mediaFileId != null) {
                            onDownloadMedia()
                        } else {
                            onLongClick()
                        }
                    },
                    onLongClick = onLongClick,
                )
                .testTag("message_bubble_${message.messageId}"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (!message.isOutgoing) {
                    Text(
                        text = message.senderLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                // Reply preview strip
                if (message.replyToMessageId != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = textColor.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(
                                text = repliedMessage?.senderLabel ?: "Replied message #${message.replyToMessageId}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = textColor,
                            )
                            Text(
                                text = repliedMessage?.text?.ifBlank { repliedMessage.mediaBadge ?: "Media" }
                                    ?: "Original message",
                                style = MaterialTheme.typography.bodySmall,
                                color = metaColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Media content rendering
                if (message.mediaKind != TelegramMediaKind.NONE) {
                    MessageMediaBlock(
                        message = message,
                        effectivePath = effectivePath,
                        transfer = transfer,
                        textColor = textColor,
                        metaColor = metaColor,
                        onDownload = onDownloadMedia,
                        onCancelDownload = onCancelDownload,
                        onOpenImage = onOpenImage,
                        onOpenVideo = onOpenVideo,
                    )
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                    )
                }

                // Emoji reaction pills
                if (message.reactions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(message.reactions, key = { it.emoji }) { reaction ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (reaction.isChosen) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                } else {
                                    textColor.copy(alpha = 0.12f)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onReactionClick(reaction.emoji) },
                            ) {
                                Text(
                                    text = "${reaction.emoji} ${reaction.count}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                // Metadata footer (pinned, edited, protected, timestamp, delivery checkmarks)
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (message.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = metaColor,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    if (!message.canBeSaved || message.isSelfDestructing) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Protected content",
                            tint = metaColor,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    if (message.isEdited) {
                        Text(
                            text = "edited",
                            style = MaterialTheme.typography.labelSmall,
                            color = metaColor,
                        )
                    }
                    Text(
                        text = formatMessageTime(message.timestampSec),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = metaColor,
                    )
                    if (message.isOutgoing) {
                        Icon(
                            imageVector = if (isReadByRecipient) Icons.Filled.DoneAll else Icons.Filled.Done,
                            contentDescription = if (isReadByRecipient) "Read" else "Sent",
                            tint = if (isReadByRecipient) Color(0xFF93C5FD) else metaColor,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageMediaBlock(
    message: TelegramMessageItem,
    effectivePath: String?,
    transfer: TelegramFileTransfer?,
    textColor: Color,
    metaColor: Color,
    onDownload: () -> Unit,
    onCancelDownload: (Int) -> Unit,
    onOpenImage: (String, String) -> Unit,
    onOpenVideo: (String, String) -> Unit,
) {
    val isDownloading = transfer?.isDownloadingActive == true

    when {
        message.mediaKind == TelegramMediaKind.PHOTO && effectivePath != null -> {
            AsyncImage(
                model = File(effectivePath),
                contentDescription = "Photo attachment",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 230.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenImage(effectivePath, message.senderLabel) },
            )
        }
        (message.mediaKind == TelegramMediaKind.VOICE || message.mediaKind == TelegramMediaKind.AUDIO) && effectivePath != null -> {
            val label = buildString {
                append(message.mediaFileName ?: message.mediaKind.label)
                if (message.mediaDurationSec > 0) append(" (${formatDuration(message.mediaDurationSec)})")
            }
            InlineAudioPlayer(
                localPath = effectivePath,
                label = label,
                tint = textColor,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        (message.mediaKind == TelegramMediaKind.VIDEO || message.mediaKind == TelegramMediaKind.ANIMATION) && effectivePath != null -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0x33000000),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenVideo(effectivePath, message.mediaFileName ?: "Video") },
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = textColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = message.mediaFileName ?: "Play Video",
                            style = MaterialTheme.typography.titleSmall,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (message.mediaDurationSec > 0) {
                            Text(
                                text = formatDuration(message.mediaDurationSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = metaColor,
                            )
                        }
                    }
                }
            }
        }
        else -> {
            // Downloadable or document card with progress
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = textColor.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (isDownloading && message.mediaFileId != null) {
                            onCancelDownload(message.mediaFileId)
                        } else if (effectivePath == null && message.mediaFileId != null) {
                            onDownload()
                        }
                    },
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (effectivePath != null) Icons.Filled.InsertDriveFile else Icons.Filled.Download,
                            contentDescription = "Media file",
                            tint = textColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = message.mediaFileName ?: message.mediaBadge ?: message.mediaKind.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = when {
                                isDownloading && transfer != null -> "Downloading ${(transfer.progressFraction * 100).toInt()}% · Tap to cancel"
                                effectivePath != null -> "Saved locally · ${formatByteSize(message.mediaFileSizeBytes)}"
                                !message.canBeSaved -> "Protected media"
                                else -> "Tap to download (${formatByteSize(message.mediaFileSizeBytes)})"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = metaColor,
                            )
                        }
                    }
                    if (isDownloading && transfer != null) {
                        LinearProgressIndicator(
                            progress = { transfer.progressFraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = textColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DateSeparatorPill(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, LocalNexagramColors.current.silverHairline),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun UnreadSeparatorPill() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                text = "Unread Messages",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }
    }
}

private fun formatMessageTime(epochSec: Int): String {
    if (epochSec <= 0) return ""
    return SimpleDateFormat("HH:mm", Locale.US).format(Date(epochSec.toLong() * 1000L))
}

private fun dayKey(epochSec: Int): String {
    if (epochSec <= 0) return ""
    return SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(epochSec.toLong() * 1000L))
}

private fun formatDayHeader(epochSec: Int): String {
    if (epochSec <= 0) return "Today"
    return SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(Date(epochSec.toLong() * 1000L))
}

private fun formatDuration(totalSec: Int): String {
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

private fun sharePlainText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Message"))
}
