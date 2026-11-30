package com.example.ui.screens.media

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.media.LocalMediaRecord
import com.example.data.repository.formatByteSize
import com.example.ui.components.FullScreenImageViewerDialog
import com.example.ui.components.IconBadge
import com.example.ui.components.InlineAudioPlayer
import com.example.ui.components.NexagramCard
import com.example.ui.components.NexagramSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VideoPlayerDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import java.io.File
import kotlinx.coroutines.launch

private val MediaCategories = listOf("All", "Photos", "Videos", "Audio", "Documents")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaManagerScreen(
    viewModel: MediaManagerViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalNexagramColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var viewingImage by remember { mutableStateOf<LocalMediaRecord?>(null) }
    var viewingVideo by remember { mutableStateOf<LocalMediaRecord?>(null) }
    var pendingExportRecord by remember { mutableStateOf<LocalMediaRecord?>(null) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val record = pendingExportRecord
        pendingExportRecord = null
        if (uri != null && record != null) {
            viewModel.exportLocalFileToUri(record.path, uri) { ok ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (ok) "Saved ${record.name} via Android Storage Access Framework."
                        else "Unable to save copy of ${record.name}."
                    )
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("media_manager_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Local Media & Downloads",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Offline Permitted Files · TDLib Cache",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = viewModel::refreshAll,
                        modifier = Modifier.testTag("media_manager_refresh_button"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Rescan local files")
                    }
                },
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                // Storage summary card
                item(key = "media_storage_summary") {
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("Local Storage Summary", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Protected & self-destructing media are excluded automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(
                                    label = formatByteSize(uiState.storage.totalBytes),
                                    dotColor = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "TDLib Media: ${formatByteSize(uiState.storage.tdLibFilesBytes)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                )
                                Text(
                                    text = "App Cache: ${formatByteSize(uiState.storage.cacheBytes)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                )
                            }
                            Button(
                                onClick = {
                                    viewModel.clearCache {
                                        scope.launch { snackbarHostState.showSnackbar("App cache cleared.") }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("media_manager_clear_cache_button"),
                            ) {
                                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Clear Temporary App Cache")
                            }
                        }
                    }
                }

                // Active & recent TDLib transfers
                if (uiState.activeTransfers.isNotEmpty()) {
                    item(key = "active_transfers_header") {
                        NexagramSectionHeader(
                            title = "TDLib Download Queue",
                            badge = "${uiState.activeTransfers.size}",
                        )
                    }
                    items(uiState.activeTransfers, key = { "transfer_${it.fileId}" }) { transfer ->
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = transfer.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${transfer.mediaKind.label} · ${formatByteSize(transfer.downloadedSize)} / ${formatByteSize(transfer.expectedSize)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (transfer.isDownloadingActive) {
                                        IconButton(onClick = { viewModel.cancelTransfer(transfer.fileId) }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Cancel download")
                                        }
                                    } else if (transfer.isCompleted) {
                                        StatusPill(label = "Saved", dotColor = ext.verified)
                                    } else {
                                        IconButton(
                                            onClick = {
                                                viewModel.resumeTransfer(transfer) { feedback ->
                                                    scope.launch { snackbarHostState.showSnackbar(feedback) }
                                                }
                                            },
                                            modifier = Modifier.testTag("media_resume_transfer_${transfer.fileId}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Download,
                                                contentDescription = "Resume download",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                                if (transfer.isDownloadingActive) {
                                    LinearProgressIndicator(
                                        progress = { transfer.progressFraction },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                // Search & Category filter for downloaded local files
                item(key = "local_media_header") {
                    NexagramSectionHeader(
                        title = "Downloaded Offline Media",
                        badge = "${uiState.visibleFiles.size} files",
                    )
                }

                item(key = "local_media_search") {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        placeholder = { Text("Search downloaded files…") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("media_manager_search_input"),
                    )
                }

                item(key = "local_media_categories") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MediaCategories, key = { it }) { cat ->
                            FilterChip(
                                selected = uiState.selectedCategory == cat,
                                onClick = { viewModel.selectCategory(cat) },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }

                if (uiState.visibleFiles.isEmpty()) {
                    item(key = "local_media_empty") {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "No Downloaded Media Files Found",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Permitted photos, videos, voice notes, and documents downloaded from your Telegram chats will appear here for offline access.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.visibleFiles, key = { it.path }) { record ->
                        LocalMediaItemCard(
                            record = record,
                            onOpen = {
                                when (record.category) {
                                    "Photos" -> viewingImage = record
                                    "Videos" -> viewingVideo = record
                                    else -> scope.launch {
                                        snackbarHostState.showSnackbar("Saved locally at app storage (${formatByteSize(record.sizeBytes)})")
                                    }
                                }
                            },
                            onExportCopy = {
                                pendingExportRecord = record
                                exportFileLauncher.launch(record.name)
                            },
                            onDelete = {
                                viewModel.deleteLocalFile(record.path) { removed ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (removed) "Deleted ${record.name}" else "Unable to delete file"
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    viewingImage?.let { rec ->
        FullScreenImageViewerDialog(
            localPath = rec.path,
            title = rec.name,
            onDismiss = { viewingImage = null },
        )
    }

    viewingVideo?.let { rec ->
        VideoPlayerDialog(
            localPath = rec.path,
            title = rec.name,
            onDismiss = { viewingVideo = null },
        )
    }
}

@Composable
private fun LocalMediaItemCard(
    record: LocalMediaRecord,
    onOpen: () -> Unit,
    onExportCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    NexagramCard(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (record.category == "Photos" && File(record.path).exists()) {
                    AsyncImage(
                        model = File(record.path),
                        contentDescription = record.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                } else {
                    val icon = when (record.category) {
                        "Photos" -> Icons.Filled.Image
                        "Videos" -> Icons.Filled.Videocam
                        "Audio" -> Icons.Filled.AudioFile
                        else -> Icons.Filled.Description
                    }
                    IconBadge(icon = icon, contentDescription = null)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${record.category} · ${formatByteSize(record.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onExportCopy) {
                    Icon(
                        imageVector = Icons.Filled.SaveAlt,
                        contentDescription = "Save copy via SAF",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete local copy",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (record.category == "Audio" && File(record.path).exists()) {
                InlineAudioPlayer(
                    localPath = record.path,
                    label = record.name,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
