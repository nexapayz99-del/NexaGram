package com.example.ui.screens.settings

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.repository.formatByteSize
import com.example.data.telegram.TelegramAuthState
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.NexagramSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TelegramAvatar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateToAuth: () -> Unit,
    onNavigateToAppearance: () -> Unit,
    onNavigateToMediaManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val ext = LocalNexagramColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clearCacheSuccessMsg = stringResource(R.string.settings_clear_cache_success)

    var showDeleteAllDialog by remember { mutableStateOf(false) }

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
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Account · Appearance · Media · Local Storage",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                // Active Telegram Account & Session Card
                item(key = "account_header") {
                    NexagramSectionHeader(
                        title = "Telegram Account & Session",
                        badge = "${uiState.accounts.size} slot(s)",
                    )
                }

                item(key = "account_card") {
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val user = uiState.currentUser
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TelegramAvatar(
                                    title = user?.displayName ?: "Nexagram",
                                    localFilePath = user?.avatarLocalPath,
                                    size = 50.dp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user?.displayName ?: "Not Signed In",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = if (user != null) {
                                            buildString {
                                                if (user.username.isNotBlank()) append("@${user.username} · ")
                                                append(user.maskedPhone)
                                            }
                                        } else {
                                            "Connect with official Telegram TDLib to sync chats."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(
                                    label = if (uiState.authState is TelegramAuthState.Ready) "Active" else "Idle",
                                    dotColor = if (uiState.authState is TelegramAuthState.Ready) ext.verified else ext.pending,
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Button(
                                    onClick = onNavigateToAuth,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_open_auth_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (user != null) "Manage / Add" else "Sign In")
                                }
                                if (uiState.authState is TelegramAuthState.Ready) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.logOutActiveAccount { msg ->
                                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_logout_button"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Log Out")
                                    }
                                }
                            }
                        }
                    }
                }

                // Customization & Media Shortcuts
                item(key = "customization_header") {
                    NexagramSectionHeader(title = "Customization & Offline Media")
                }

                item(key = "customization_nav_card") {
                    NexagramCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsNavRow(
                                icon = Icons.Filled.Palette,
                                title = "Appearance & Customization",
                                subtitle = "${prefs.effectiveThemeMode(uiState.activeSlotId).label} · ${prefs.fontProfile.displayName} · ${prefs.chatBackgroundPreset.label}",
                                onClick = onNavigateToAppearance,
                                testTag = "settings_nav_appearance",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsNavRow(
                                icon = Icons.Filled.FolderOpen,
                                title = "Local Media & Download Manager",
                                subtitle = "Browse offline permitted photos, videos, voice notes & active transfers",
                                onClick = onNavigateToMediaManager,
                                testTag = "settings_nav_media_manager",
                            )
                        }
                    }
                }

                // Local Storage & Auto-Download Preferences
                item(key = "storage_header") {
                    NexagramSectionHeader(
                        title = stringResource(R.string.settings_storage_section),
                        badge = formatByteSize(uiState.storage.totalBytes),
                    )
                }

                item(key = "storage_card") {
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(icon = Icons.Filled.Storage, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("On-Device Footprint", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Room Vault, DataStore, TDLib media & cache",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = viewModel::refreshStorage,
                                    modifier = Modifier.testTag("settings_refresh_storage_button"),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh storage stats")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StorageStatTile("Vault DB", formatByteSize(uiState.storage.databaseBytes), Modifier.weight(1f))
                                StorageStatTile("TDLib", formatByteSize(uiState.storage.tdLibFilesBytes), Modifier.weight(1f))
                                StorageStatTile("Cache", formatByteSize(uiState.storage.cacheBytes), Modifier.weight(1f))
                            }

                            Button(
                                onClick = {
                                    viewModel.clearCache {
                                        coroutineScope.launch { snackbarHostState.showSnackbar(clearCacheSuccessMsg) }
                                    }
                                },
                                enabled = !uiState.isClearingCache,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_clear_cache_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CleaningServices,
                                    contentDescription = stringResource(R.string.cd_clear_cache),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (uiState.isClearingCache) "Cleaning Cache…" else "Clear App Cache")
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            SettingsSwitchRow(
                                icon = Icons.Filled.Wifi,
                                title = "Auto-Download on Wi-Fi Only",
                                subtitle = "Pause automatic downloads over cellular networks.",
                                checked = prefs.autoDownloadWifiOnly,
                                onCheckedChange = viewModel::setAutoDownloadWifiOnly,
                                testTag = "settings_wifi_only_switch",
                            )
                            SettingsSwitchRow(
                                icon = Icons.Filled.Image,
                                title = "Auto-Download Photos",
                                subtitle = "Automatically fetch permitted chat photos.",
                                checked = prefs.autoDownloadPhotos,
                                onCheckedChange = viewModel::setAutoDownloadPhotos,
                                testTag = "settings_auto_photos_switch",
                            )
                            SettingsSwitchRow(
                                icon = Icons.Filled.Videocam,
                                title = "Auto-Download Videos",
                                subtitle = "Off by default to keep local cache lean.",
                                checked = prefs.autoDownloadVideos,
                                onCheckedChange = viewModel::setAutoDownloadVideos,
                                testTag = "settings_auto_videos_switch",
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Cache Size Cap", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(256, 512, 1024, 2048).forEach { limitMb ->
                                        val label = if (limitMb >= 1024) "${limitMb / 1024} GB" else "$limitMb MB"
                                        FilterChip(
                                            selected = prefs.maxCacheLimitMb == limitMb,
                                            onClick = { viewModel.setMaxCacheLimitMb(limitMb) },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Local Cache Retention", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(7, 30, 90, 365).forEach { days ->
                                        FilterChip(
                                            selected = prefs.mediaRetentionDays == days,
                                            onClick = { viewModel.setMediaRetentionDays(days) },
                                            label = { Text("${days}d") },
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            OutlinedButton(
                                onClick = { showDeleteAllDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_delete_all_local_button"),
                            ) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Delete All Local Data & Sessions")
                            }
                        }
                    }
                }

                // Architecture Diagnostics
                item(key = "architecture_header") {
                    NexagramSectionHeader(
                        title = stringResource(R.string.settings_architecture_section),
                        badge = "v${BuildConfig.VERSION_NAME}",
                    )
                }

                item(key = "architecture_card") {
                    NexagramCard {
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(icon = Icons.Filled.Memory, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("NEXAGRAM Core", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = stringResource(R.string.brand_tagline),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                StatusPill(label = "TDLib 1.8", dotColor = ext.verified)
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            ArchitectureMetaRow("Application ID", uiState.readiness.applicationId)
                            ArchitectureMetaRow("Android API Level", "API ${uiState.readiness.androidApiLevel}")
                            ArchitectureMetaRow("Storage Stack", "Room 2.7 (KSP) + DataStore 1.1")
                            ArchitectureMetaRow("Telegram Engine", "Official TDLib (tdl-coroutines 18.0.0)")
                            ArchitectureMetaRow("Session Key Protection", "Android Keystore AES-256-GCM")
                        }
                    }
                }
            }
        }
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Delete All Local Data?") },
            text = {
                Text(
                    "This removes all local TDLib session directories, encryption keys, archived Vault messages, cache files, and resets all app preferences on this device."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAllDialog = false
                        viewModel.deleteAllLocalData {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("All local data and sessions erased.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Erase Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = icon, contentDescription = null)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = icon, contentDescription = null)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun StorageStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ArchitectureMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
