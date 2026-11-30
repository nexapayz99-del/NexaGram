package com.example.ui.screens.vault

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.VaultCategory
import com.example.data.local.VaultMessageEntity
import com.example.data.local.VaultSourceType
import com.example.ui.components.IconBadge
import com.example.ui.components.MetricColumn
import com.example.ui.components.NexagramCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageVaultScreen(
    viewModel: VaultViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalNexagramColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    var showArchiveSheet by remember { mutableStateOf(false) }
    var inspectedEntry by remember { mutableStateOf<VaultMessageEntity?>(null) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val content = pendingExportText
        pendingExportText = null
        if (uri != null && content != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (ok) "Evidence report exported to file" else "Unable to write export file"
                )
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.vault_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Local SQLite Evidence & Message Archive",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showArchiveSheet = true },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.cd_archive_message),
                    )
                },
                text = { Text(stringResource(R.string.vault_add_entry)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("vault_add_fab"),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                // Vault Hero Metrics Card
                item(key = "vault_hero") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color(0x4D94B8FF)),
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
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusPill(
                                        label = "SHA-256 Tamper-Evident",
                                        dotColor = Color(0xFF34D399),
                                        containerColor = Color(0x2B000000),
                                        contentColor = Color(0xFFD1FAE5),
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color(0xFFCFE0FF),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    MetricColumn(
                                        value = uiState.totalCount.toString(),
                                        label = "Archived",
                                    )
                                    MetricColumn(
                                        value = uiState.evidenceFlagCount.toString(),
                                        label = "Scam / Impersonation",
                                    )
                                    MetricColumn(
                                        value = "100%",
                                        label = "On-Device",
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.vault_policy_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC8D7F2),
                                )
                            }
                        }
                    }
                }

                // Search input
                item(key = "vault_search") {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        placeholder = { Text(stringResource(R.string.vault_search_hint)) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.cd_close_search),
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_search_input"),
                    )
                }

                // Category filter chips
                item(key = "vault_filters") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("vault_category_filters"),
                    ) {
                        item(key = "filter_all") {
                            FilterChip(
                                selected = uiState.selectedCategory == null,
                                onClick = { viewModel.selectCategory(null) },
                                label = { Text("All (${uiState.totalCount})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                        items(VaultCategory.entries, key = { it.name }) { category ->
                            FilterChip(
                                selected = uiState.selectedCategory == category,
                                onClick = { viewModel.selectCategory(category) },
                                label = { Text(category.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }

                if (uiState.entries.isEmpty()) {
                    item(key = "vault_empty") {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 30.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IconBadge(
                                    icon = Icons.Filled.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp),
                                )
                                Text(
                                    text = if (uiState.totalCount == 0) {
                                        stringResource(R.string.vault_empty_title)
                                    } else {
                                        "No Matching Vault Entries"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = if (uiState.totalCount == 0) {
                                        stringResource(R.string.vault_empty_body)
                                    } else {
                                        "Try adjusting your search query or category filter."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                if (uiState.totalCount == 0) {
                                    Button(
                                        onClick = { showArchiveSheet = true },
                                        modifier = Modifier.testTag("vault_empty_cta_button"),
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Archive First Message")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(uiState.entries, key = { it.id }) { entry ->
                        VaultEntryCard(
                            entry = entry,
                            onClick = { inspectedEntry = entry },
                        )
                    }
                }
            }
        }
    }

    if (showArchiveSheet) {
        ArchiveMessageSheet(
            onDismiss = { showArchiveSheet = false },
            onSave = { sender, handle, telegramId, chatTitle, body, category, source, notes ->
                viewModel.archiveMessage(
                    senderName = sender,
                    senderHandle = handle,
                    senderTelegramId = telegramId,
                    chatTitle = chatTitle,
                    messageBody = body,
                    category = category,
                    sourceType = source,
                    evidenceNotes = notes,
                )
                showArchiveSheet = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Archived locally with SHA-256 fingerprint")
                }
            },
        )
    }

    inspectedEntry?.let { entry ->
        VaultDetailSheet(
            entry = entry,
            onDismiss = { inspectedEntry = null },
            onCopyReport = { reportText ->
                clipboardManager.setText(AnnotatedString(reportText))
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Evidence report copied to clipboard")
                }
            },
            onExportReport = { reportText ->
                pendingExportText = reportText
                exportFileLauncher.launch("nexagram_evidence_${entry.id}.txt")
            },
            onUpdate = { updatedCategory, updatedNotes ->
                viewModel.updateEntry(entry, updatedCategory, updatedNotes)
                inspectedEntry = null
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Vault entry updated")
                }
            },
            onDelete = {
                viewModel.deleteEntry(entry.id)
                inspectedEntry = null
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Vault entry removed")
                }
            },
        )
    }
}

@Composable
private fun VaultEntryCard(
    entry: VaultMessageEntity,
    onClick: () -> Unit,
) {
    val ext = LocalNexagramColors.current
    val category = entry.categoryEnum()
    val badgeColor = when (category) {
        VaultCategory.SCAM_EVIDENCE, VaultCategory.IMPERSONATION -> ext.evidence
        VaultCategory.IMPORTANT -> MaterialTheme.colorScheme.primary
        VaultCategory.RECEIPT -> ext.verified
        VaultCategory.GENERAL -> MaterialTheme.colorScheme.secondary
    }

    NexagramCard(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("vault_entry_card_${entry.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.senderName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildString {
                        if (entry.senderHandle.isNotBlank()) {
                            append(if (entry.senderHandle.startsWith("@")) entry.senderHandle else "@${entry.senderHandle}")
                            append(" · ")
                        }
                        append(entry.chatTitle)
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(label = category.label, dotColor = badgeColor)
            }

            // Modern message bubble container
            Surface(
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 18.dp,
                    bottomEnd = 18.dp,
                    bottomStart = 18.dp,
                ),
                color = ext.incomingBubble,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = entry.messageBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.onIncomingBubble,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SHA-256: ${entry.contentHashSha256.take(12)}…",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = formatTimestamp(entry.archivedAtMillis),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveMessageSheet(
    onDismiss: () -> Unit,
    onSave: (
        sender: String,
        handle: String,
        telegramId: String,
        chatTitle: String,
        body: String,
        category: VaultCategory,
        source: VaultSourceType,
        notes: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var senderName by remember { mutableStateOf("") }
    var senderHandle by remember { mutableStateOf("") }
    var senderTelegramId by remember { mutableStateOf("") }
    var chatTitle by remember { mutableStateOf("") }
    var messageBody by remember { mutableStateOf("") }
    var evidenceNotes by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(VaultCategory.SCAM_EVIDENCE) }
    var selectedSource by remember { mutableStateOf(VaultSourceType.PRIVATE_CHAT) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Archive Message to Vault",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "Preserves sender metadata, exact UTC timestamp, and generates a local SHA-256 verification hash.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = senderName,
                onValueChange = { senderName = it },
                label = { Text("Sender display name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_input_sender"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = senderHandle,
                    onValueChange = { senderHandle = it },
                    label = { Text("@username") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = senderTelegramId,
                    onValueChange = { senderTelegramId = it },
                    label = { Text("User ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = chatTitle,
                onValueChange = { chatTitle = it },
                label = { Text("Chat, group, or channel name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VaultCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                    )
                }
            }

            Text("Source Type", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VaultSourceType.entries) { source ->
                    FilterChip(
                        selected = selectedSource == source,
                        onClick = { selectedSource = source },
                        label = { Text(source.label) },
                    )
                }
            }

            OutlinedTextField(
                value = messageBody,
                onValueChange = { messageBody = it },
                label = { Text("Message content *") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_input_body"),
            )

            OutlinedTextField(
                value = evidenceNotes,
                onValueChange = { evidenceNotes = it },
                label = { Text("Evidence / context notes (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            senderName,
                            senderHandle,
                            senderTelegramId,
                            chatTitle,
                            messageBody,
                            selectedCategory,
                            selectedSource,
                            evidenceNotes,
                        )
                    },
                    enabled = senderName.isNotBlank() && messageBody.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_save_entry_button"),
                ) {
                    Text("Save to Vault")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultDetailSheet(
    entry: VaultMessageEntity,
    onDismiss: () -> Unit,
    onCopyReport: (String) -> Unit,
    onExportReport: (String) -> Unit,
    onUpdate: (VaultCategory, String) -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editedCategory by remember(entry.id) { mutableStateOf(entry.categoryEnum()) }
    var editedNotes by remember(entry.id) { mutableStateOf(entry.evidenceNotes) }
    var confirmDelete by remember { mutableStateOf(false) }

    val formattedReport = remember(entry) {
        buildString {
            appendLine("=== NEXAGRAM LOCAL MESSAGE VAULT EVIDENCE ===")
            appendLine("Sender: ${entry.senderName}")
            if (entry.senderHandle.isNotBlank()) appendLine("Handle: ${entry.senderHandle}")
            if (entry.senderTelegramId.isNotBlank()) appendLine("Telegram ID: ${entry.senderTelegramId}")
            appendLine("Chat: ${entry.chatTitle} (${entry.sourceTypeEnum().label})")
            appendLine("Category: ${entry.categoryEnum().label}")
            appendLine("Archived At: ${formatTimestamp(entry.archivedAtMillis)}")
            appendLine("SHA-256: ${entry.contentHashSha256}")
            appendLine()
            appendLine("Message:")
            appendLine(entry.messageBody)
            if (entry.evidenceNotes.isNotBlank()) {
                appendLine()
                appendLine("Notes:")
                appendLine(entry.evidenceNotes)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.GppMaybe,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Evidence Record #${entry.id}", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.testTag("vault_detail_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_entry),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${entry.senderName} ${if (entry.senderHandle.isNotBlank()) "(${entry.senderHandle})" else ""}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${entry.chatTitle} · ${entry.sourceTypeEnum().label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (entry.senderTelegramId.isNotBlank()) {
                        Text(
                            text = "Telegram ID: ${entry.senderTelegramId}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = entry.messageBody,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Archived: ${formatTimestamp(entry.archivedAtMillis)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "SHA-256: ${entry.contentHashSha256}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Text("Update Classification", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VaultCategory.entries) { cat ->
                    FilterChip(
                        selected = editedCategory == cat,
                        onClick = { editedCategory = cat },
                        label = { Text(cat.label) },
                    )
                }
            }

            OutlinedTextField(
                value = editedNotes,
                onValueChange = { editedNotes = it },
                label = { Text("Evidence notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = { onCopyReport(formattedReport) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_copy_report_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_report),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = { onExportReport(formattedReport) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_export_report_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = "Export report to file",
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export .txt")
                }
            }

            Button(
                onClick = { onUpdate(editedCategory, editedNotes) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
                    .testTag("vault_update_entry_button"),
            ) {
                Text("Save Changes")
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove Vault Entry?") },
            text = { Text("This permanently deletes the archived evidence record from local Room storage.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

private fun formatTimestamp(epochMillis: Long): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    return formatter.format(Date(epochMillis))
}
