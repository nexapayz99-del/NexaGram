package com.example.ui.screens.chats

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.telegram.TdLibReadinessSnapshot
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.NexagramSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalNexagramColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(
    viewModel: ChatsViewModel,
    onNavigateToVault: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalNexagramColors.current

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showManageFoldersSheet by remember { mutableStateOf(false) }
    var showReadinessSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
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
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.brand_wordmark),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = uiState.tdLibReadiness.connectionSummary,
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

        AnimatedVisibility(visible = uiState.isSearchActive) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = { Text("Filter chat folders…") },
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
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
                items(uiState.filteredFolders, key = { it.id }) { folder ->
                    val selected = folder.id == uiState.activeFolder?.id
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectFolder(folder.id) },
                        label = {
                            Text(
                                text = folder.name,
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
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                // Honest Phase 2 TDLib Status Banner
                item(key = "tdlib_banner") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color(0x4D94B8FF)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(ext.royalGradientStart, ext.royalGradientEnd)
                                    )
                                )
                                .padding(18.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusPill(
                                        label = "TDLib · Phase 2 Pending",
                                        dotColor = Color(0xFFFBBF24),
                                        containerColor = Color(0x2B000000),
                                        contentColor = Color(0xFFFFF3C4),
                                    )
                                    Text(
                                        text = uiState.tdLibReadiness.applicationId,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFC8D7F2),
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.chats_tdlib_banner_title),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White,
                                )

                                Text(
                                    text = stringResource(R.string.chats_tdlib_banner_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFDCE6FA),
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Button(
                                        onClick = {
                                            viewModel.refreshDiagnostics()
                                            showReadinessSheet = true
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color(0xFF0E2B7A),
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("chats_sdk_readiness_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.chats_readiness_button))
                                    }

                                    OutlinedButton(
                                        onClick = { showManageFoldersSheet = true },
                                        border = BorderStroke(1.dp, Color(0x99E2E8F0)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = Color.White,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("chats_manage_folders_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.FolderOpen,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.chats_folders_button))
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Folder Conversation Empty State
                item(key = "chat_list_empty_state") {
                    val activeFolderName = uiState.activeFolder?.name ?: "All"
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            IconBadge(
                                icon = Icons.Outlined.Forum,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                            )
                            Text(
                                text = stringResource(R.string.chats_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.chats_empty_subtitle, activeFolderName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            StatusPill(
                                label = "Folder: $activeFolderName · 0 synced dialogs",
                                dotColor = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }

                // Ready-Now Local Modules
                item(key = "ready_now_section") {
                    NexagramSectionHeader(
                        title = "Available Now in Phase 1",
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
                            subtitle = "Configure screen security, notification privacy & staged TDLib rules",
                            icon = Icons.Filled.Shield,
                            onClick = onNavigateToPrivacy,
                            testTag = "chats_jump_privacy_card",
                        )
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(icon = icon, contentDescription = null)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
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
                    text = "Folders are persisted locally in Room and will filter Telegram chats once TDLib syncs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { if (it.length <= 24) folderName = it },
                    label = { Text("Folder name") },
                    placeholder = { Text("e.g., Work, Trading, VIP") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_folder_name_input"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeMuted = !includeMuted },
                ) {
                    Checkbox(
                        checked = includeMuted,
                        onCheckedChange = { includeMuted = it },
                    )
                    Text(
                        text = "Include muted conversations",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(folderName, includeMuted) },
                enabled = folderName.isNotBlank(),
                modifier = Modifier.testTag("create_folder_confirm_button"),
            ) {
                Text("Save Folder")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "SDK & TDLib Readiness",
                style = MaterialTheme.typography.headlineSmall,
            )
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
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
