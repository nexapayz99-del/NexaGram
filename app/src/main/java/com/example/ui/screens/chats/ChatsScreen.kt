package com.example.ui.screens.chats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ChatFolderEntity
import com.example.data.local.TelegramAccountEntity
import com.example.data.preferences.ChatListDensity
import com.example.data.telegram.TdLibReadinessSnapshot
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramChatItem
import com.example.data.telegram.TelegramChatKind
import com.example.data.telegram.TelegramMessageItem
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.NexagramSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TelegramAvatar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    viewModel: ChatsViewModel,
    onNavigateToAuth: () -> Unit,
    onOpenChat: (Long) -> Unit,
    onNavigateToVault: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalNexagramColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showManageFoldersSheet by remember { mutableStateOf(false) }
    var showReadinessSheet by remember { mutableStateOf(false) }
    var showAccountSwitcherSheet by remember { mutableStateOf(false) }
    var contextMenuChat by remember { mutableStateOf<TelegramChatItem?>(null) }
    var previewChat by remember { mutableStateOf<TelegramChatItem?>(null) }
    var previewMessages by remember { mutableStateOf<List<TelegramMessageItem>>(emptyList()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showAccountSwitcherSheet = true }
                            .padding(end = 8.dp)
                            .testTag("chats_account_switcher_trigger"),
                    ) {
                        if (uiState.currentUser != null) {
                            TelegramAvatar(
                                title = uiState.currentUser!!.displayName,
                                localFilePath = uiState.currentUser!!.avatarLocalPath,
                                size = 36.dp,
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_nexagram_logo),
                                contentDescription = stringResource(R.string.cd_nexagram_emblem),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = uiState.currentUser?.displayName ?: stringResource(R.string.brand_wordmark),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (uiState.isAuthorized) {
                                    "Telegram · ${uiState.connectionStatus.label}"
                                } else {
                                    uiState.tdLibReadiness.connectionSummary
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.toggleQuickGhostMode { feedback ->
                                scope.launch { snackbarHostState.showSnackbar(feedback) }
                            }
                        },
                        modifier = Modifier.testTag("chats_ghost_quick_toggle"),
                    ) {
                        Icon(
                            imageVector = if (uiState.isGhostModeActive) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (uiState.isGhostModeActive) {
                                "Disable Ghost Mode (${uiState.activeGhostControlCount} controls active)"
                            } else {
                                "Enable Ghost Mode"
                            },
                            tint = if (uiState.isGhostModeActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleSearch(!uiState.isSearchActive) },
                        modifier = Modifier.testTag("chats_search_button"),
                    ) {
                        Icon(
                            imageVector = if (uiState.isSearchActive) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = stringResource(
                                if (uiState.isSearchActive) R.string.cd_close_search else R.string.cd_search_chats
                            ),
                        )
                    }
                    if (uiState.isAuthorized) {
                        IconButton(
                            onClick = viewModel::refreshChats,
                            modifier = Modifier.testTag("chats_sync_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Sync Telegram chats")
                        }
                    }
                    IconButton(
                        onClick = { showCreateFolderDialog = true },
                        modifier = Modifier.testTag("chats_add_folder_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = stringResource(R.string.cd_add_folder),
                        )
                    }
                },
            )

            if (uiState.isSyncingChats) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            AnimatedVisibility(visible = uiState.isSearchActive) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                    placeholder = { Text("Search conversations, drafts, or folders…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close_search))
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("chats_search_input"),
                )
            }

            // Room-backed Chat Folder Tabs
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("chats_folder_tabs"),
                ) {
                    items(uiState.folders, key = { it.id }) { folder ->
                        val selected = folder.id == uiState.activeFolder?.id
                        val unread = if (uiState.isAuthorized) uiState.unreadCountForFolder(folder) else 0
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectFolder(folder.id) },
                            label = {
                                Text(
                                    text = if (unread > 0) "${folder.name} ($unread)" else folder.name,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ext.silverHairline,
                                selectedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("folder_tab_${folder.name.lowercase()}"),
                        )
                    }
                    item(key = "add_folder_chip") {
                        FilterChip(
                            selected = false,
                            onClick = { showCreateFolderDialog = true },
                            label = { Text("New Folder") },
                            leadingIcon = {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("folder_tab_new"),
                        )
                    }
                }
            }

            HorizontalDivider(color = ext.silverHairline)

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                ) {
                    if (!uiState.isAuthorized) {
                        item(key = "telegram_connect_card") {
                            TelegramConnectHeroCard(
                                authState = uiState.authState,
                                readiness = uiState.tdLibReadiness,
                                onSignInClick = onNavigateToAuth,
                                onReadinessClick = {
                                    viewModel.refreshChats()
                                    showReadinessSheet = true
                                },
                                onManageFoldersClick = { showManageFoldersSheet = true },
                            )
                        }

                        item(key = "chat_list_empty_state") {
                            val activeFolderName = uiState.activeFolder?.name ?: "All"
                            NexagramCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    IconBadge(
                                        icon = Icons.Outlined.Forum,
                                        contentDescription = null,
                                        modifier = Modifier.size(52.dp),
                                    )
                                    Text(
                                        text = "Sign In to Sync “$activeFolderName”",
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = "NEXAGRAM never displays fabricated chats. Sign in with your real Telegram account above to sync private chats, groups, and channels via TDLib.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }

                        item(key = "ready_now_section") {
                            NexagramSectionHeader(
                                title = "Available Offline Right Now",
                                badge = "Local Engine Active",
                            )
                        }

                        item(key = "quick_actions") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                QuickModuleCard(
                                    title = stringResource(R.string.chats_quick_vault),
                                    subtitle = "${uiState.vaultCount} locally archived message(s) with SHA-256 verification",
                                    icon = Icons.Filled.Lock,
                                    onClick = onNavigateToVault,
                                    testTag = "chats_jump_vault_card",
                                )
                                QuickModuleCard(
                                    title = stringResource(R.string.chats_quick_privacy),
                                    subtitle = "Configure screen security, app lock & official Telegram privacy rules",
                                    icon = Icons.Filled.Shield,
                                    onClick = onNavigateToPrivacy,
                                    testTag = "chats_jump_privacy_card",
                                )
                            }
                        }
                    } else {
                        // Real synchronized Telegram conversations
                        if (uiState.visibleChats.isEmpty()) {
                            item(key = "synced_empty") {
                                NexagramCard {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        IconBadge(icon = Icons.Outlined.Forum, contentDescription = null)
                                        Text(
                                            text = if (uiState.searchQuery.isNotBlank()) {
                                                "No Matching Conversations"
                                            } else {
                                                "No Chats in ${uiState.activeFolder?.name ?: "Folder"}"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        FilledTonalButton(onClick = viewModel::refreshChats) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Sync Chats")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(uiState.visibleChats, key = { it.chatId }) { chat ->
                                RealTelegramChatRow(
                                    chat = chat,
                                    density = uiState.chatListDensity,
                                    onClick = { onOpenChat(chat.chatId) },
                                    onLongClick = { contextMenuChat = chat },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showCreateFolderDialog = false },
            onCreate = { name, includeMuted ->
                viewModel.createFolder(name, includeMuted)
                showCreateFolderDialog = false
            },
        )
    }

    if (showManageFoldersSheet) {
        ManageFoldersBottomSheet(
            folders = uiState.folders,
            onDismiss = { showManageFoldersSheet = false },
            onDeleteCustomFolder = viewModel::deleteCustomFolder,
            onCreateNewClick = {
                showManageFoldersSheet = false
                showCreateFolderDialog = true
            },
        )
    }

    if (showReadinessSheet) {
        TdLibReadinessBottomSheet(
            snapshot = uiState.tdLibReadiness,
            onDismiss = { showReadinessSheet = false },
        )
    }

    if (showAccountSwitcherSheet) {
        AccountSwitcherSheet(
            accounts = uiState.accounts,
            isAuthorized = uiState.isAuthorized,
            onDismiss = { showAccountSwitcherSheet = false },
            onSwitchAccount = { slotId ->
                showAccountSwitcherSheet = false
                viewModel.switchAccount(slotId)
            },
            onAddAccount = {
                showAccountSwitcherSheet = false
                viewModel.addAccount(onNavigateToAuth)
            },
            onSignInActive = {
                showAccountSwitcherSheet = false
                onNavigateToAuth()
            },
            onLogOut = {
                showAccountSwitcherSheet = false
                viewModel.logOutActiveAccount { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            },
        )
    }

    contextMenuChat?.let { chat ->
        ChatContextMenuSheet(
            chat = chat,
            chatPreviewsEnabled = uiState.chatPreviewsEnabled,
            onDismiss = { contextMenuChat = null },
            onOpen = {
                contextMenuChat = null
                onOpenChat(chat.chatId)
            },
            onPreview = {
                contextMenuChat = null
                previewChat = chat
                previewMessages = emptyList()
                viewModel.loadChatPreview(chat.chatId) { msgs -> previewMessages = msgs }
            },
            onTogglePin = {
                contextMenuChat = null
                viewModel.toggleChatPinned(chat) { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            },
            onToggleMute = {
                contextMenuChat = null
                viewModel.toggleChatMuted(chat) { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            },
        )
    }

    previewChat?.let { chat ->
        ChatPreviewPeekSheet(
            chat = chat,
            messages = previewMessages,
            onDismiss = { previewChat = null },
            onOpenFullChat = {
                previewChat = null
                onOpenChat(chat.chatId)
            },
        )
    }
}

@Composable
private fun TelegramConnectHeroCard(
    authState: TelegramAuthState,
    readiness: TdLibReadinessSnapshot,
    onSignInClick: () -> Unit,
    onReadinessClick: () -> Unit,
    onManageFoldersClick: () -> Unit,
) {
    val ext = LocalNexagramColors.current
    val pillLabel = when (authState) {
        is TelegramAuthState.CredentialsMissing -> "Secrets Required"
        is TelegramAuthState.Initializing -> "TDLib Starting"
        else -> "TDLib 1.8 Active"
    }
    val pillColor = if (authState is TelegramAuthState.CredentialsMissing) Color(0xFFFBBF24) else Color(0xFF34D399)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color(0x4D94B8FF)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(ext.royalGradientStart, ext.royalGradientEnd)))
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = pillLabel,
                        dotColor = pillColor,
                        containerColor = Color(0x2B000000),
                        contentColor = Color.White,
                    )
                    Text(
                        text = readiness.applicationId,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC8D7F2),
                    )
                }

                Text(
                    text = "Connect Your Telegram Account",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )

                Text(
                    text = if (authState is TelegramAuthState.CredentialsMissing) {
                        "Official TDLib native libraries are linked. Add TELEGRAM_API_ID and TELEGRAM_API_HASH in the AI Studio Secrets panel to enable live Telegram sign-in."
                    } else {
                        "Sign in directly over Telegram MTProto with phone OTP and two-step verification. Multi-account sessions are encrypted locally via Android Keystore."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFDCE6FA),
                )

                Button(
                    onClick = onSignInClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0E2B7A),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("chats_sign_in_telegram_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (authState is TelegramAuthState.CredentialsMissing) {
                            "Configure Telegram Sign-In"
                        } else {
                            "Sign In with Telegram"
                        }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onReadinessClick,
                        border = BorderStroke(1.dp, Color(0x88E2E8F0)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chats_sdk_readiness_button"),
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("TDLib Status")
                    }
                    OutlinedButton(
                        onClick = onManageFoldersClick,
                        border = BorderStroke(1.dp, Color(0x88E2E8F0)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chats_manage_folders_button"),
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Folders")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RealTelegramChatRow(
    chat: TelegramChatItem,
    density: ChatListDensity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val ext = LocalNexagramColors.current
    NexagramCard(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("telegram_chat_row_${chat.chatId}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = density.verticalPaddingDp.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                TelegramAvatar(
                    title = chat.title,
                    localFilePath = chat.avatarLocalPath,
                    size = density.avatarSizeDp.dp,
                )
                if (chat.activeGroupCallId > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(ext.verified),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = "Active voice chat",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (chat.kind == TelegramChatKind.GROUP) {
                            Icon(
                                imageVector = Icons.Filled.Group,
                                contentDescription = "Group",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        } else if (chat.kind == TelegramChatKind.CHANNEL) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = "Channel",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        } else if (chat.kind == TelegramChatKind.SECRET) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Secret chat",
                                tint = ext.verified,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = chat.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (chat.isMuted) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = "Muted",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (chat.hasProtectedContent) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Protected content",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatChatTimestamp(chat.lastMessageTimestampSec),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val previewText = if (!chat.draftText.isNullOrBlank()) {
                        "Draft: ${chat.draftText}"
                    } else if (chat.isOutgoingLastMessage) {
                        "You: ${chat.lastMessagePreview}"
                    } else {
                        chat.lastMessagePreview
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!chat.draftText.isNullOrBlank()) {
                            ext.evidence
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (chat.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (chat.unreadCount > 0 || chat.isMarkedAsUnread) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (chat.isMuted) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            ) {
                                Text(
                                    text = if (chat.unreadCount > 0) chat.unreadCount.toString() else "•",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (chat.isMuted) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimary
                                    },
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountSwitcherSheet(
    accounts: List<TelegramAccountEntity>,
    isAuthorized: Boolean,
    onDismiss: () -> Unit,
    onSwitchAccount: (Long) -> Unit,
    onAddAccount: () -> Unit,
    onSignInActive: () -> Unit,
    onLogOut: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmLogout by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Telegram Accounts", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Each account runs in an isolated, Android Keystore encrypted TDLib directory.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            accounts.forEach { account ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (account.isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable {
                            if (account.isActive && !account.isSignedIn) {
                                onSignInActive()
                            } else {
                                onSwitchAccount(account.slotId)
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TelegramAvatar(
                            title = account.displayName.ifBlank { "Slot ${account.slotId}" },
                            localFilePath = account.avatarLocalPath,
                            size = 40.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.displayName.ifBlank { "Unsigned Account Slot #${account.slotId}" },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (account.isSignedIn) {
                                    listOfNotNull(
                                        account.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                                        account.maskedPhone.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ")
                                } else {
                                    "Tap to sign in via Telegram TDLib"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (account.isActive) {
                            StatusPill(label = "Active", dotColor = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onAddAccount,
                    modifier = Modifier.weight(1f).testTag("accounts_add_button"),
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Account")
                }
                if (isAuthorized) {
                    OutlinedButton(
                        onClick = { confirmLogout = true },
                        modifier = Modifier.weight(1f).testTag("accounts_logout_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Log Out", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log Out of Telegram?") },
            text = { Text("This terminates the active Telegram session via TDLib and deletes its local encrypted database and encryption key.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmLogout = false
                        onLogOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Log Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatContextMenuSheet(
    chat: TelegramChatItem,
    chatPreviewsEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onPreview: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(chat.title, style = MaterialTheme.typography.headlineSmall)
            if (chatPreviewsEnabled) {
                OutlinedButton(onClick = onPreview, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.RemoveRedEye, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Private Chat Preview (Peek Without Opening)")
                }
            }
            OutlinedButton(onClick = onTogglePin, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (chat.isPinned) "Unpin Conversation" else "Pin Conversation")
            }
            OutlinedButton(onClick = onToggleMute, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (chat.isMuted) "Unmute Notifications" else "Mute Notifications")
            }
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                Text("Open Conversation")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatPreviewPeekSheet(
    chat: TelegramChatItem,
    messages: List<TelegramMessageItem>,
    onDismiss: () -> Unit,
    onOpenFullChat: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TelegramAvatar(chat.title, chat.avatarLocalPath, size = 36.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(chat.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Local preview · Read receipts are sent only when you open the chat",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (messages.isEmpty()) {
                Text(
                    text = "Loading cached messages…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                messages.take(6).reversed().forEach { msg ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(msg.senderLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = msg.text.ifBlank { msg.mediaBadge ?: "Media" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Button(onClick = onOpenFullChat, modifier = Modifier.fillMaxWidth()) {
                Text("Open Full Conversation")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun QuickModuleCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    NexagramCard(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(icon = icon, contentDescription = null)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onCreate: (String, Boolean) -> Unit,
) {
    var folderName by remember { mutableStateOf("") }
    var includeMuted by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Chat Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Folders are persisted locally in Room and filter your synchronized Telegram conversations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { if (it.length <= 24) folderName = it },
                    label = { Text("Folder name") },
                    placeholder = { Text("e.g., Work, Trading, VIP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_folder_name_input"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { includeMuted = !includeMuted },
                ) {
                    Checkbox(checked = includeMuted, onCheckedChange = { includeMuted = it })
                    Text("Include muted conversations", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(folderName, includeMuted) },
                enabled = folderName.isNotBlank(),
                modifier = Modifier.testTag("create_folder_confirm_button"),
            ) { Text("Save Folder") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageFoldersBottomSheet(
    folders: List<ChatFolderEntity>,
    onDismiss: () -> Unit,
    onDeleteCustomFolder: (Long) -> Unit,
    onCreateNewClick: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Manage Chat Folders", style = MaterialTheme.typography.headlineSmall)
                FilledTonalButton(onClick = onCreateNewClick) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            folders.forEach { folder ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(folder.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (folder.isSystemDefault) {
                                    "Default Telegram category"
                                } else {
                                    "Custom folder · ${if (folder.includeMuted) "Includes muted" else "Excludes muted"}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!folder.isSystemDefault) {
                            IconButton(
                                onClick = { onDeleteCustomFolder(folder.id) },
                                modifier = Modifier.testTag("delete_folder_${folder.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete ${folder.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TdLibReadinessBottomSheet(
    snapshot: TdLibReadinessSnapshot,
    onDismiss: () -> Unit,
) {
    val ext = LocalNexagramColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("SDK & TDLib Diagnostics", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Package ${snapshot.applicationId} · Android API ${snapshot.androidApiLevel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            snapshot.checks.forEach { check ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = if (check.isReady) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = if (check.isReady) ext.verified else ext.pending,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(check.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = check.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun formatChatTimestamp(epochSec: Int): String {
    if (epochSec <= 0) return ""
    val fmt = SimpleDateFormat("HH:mm", Locale.US)
    return fmt.format(Date(epochSec.toLong() * 1000L))
}
