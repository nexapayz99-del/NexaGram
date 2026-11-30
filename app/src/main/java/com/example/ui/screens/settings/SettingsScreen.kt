package com.example.ui.screens.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.preferences.ChatBubbleStyle
import com.example.data.repository.formatByteSize
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.NexagramSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.FontProfile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val ext = LocalNexagramColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clearCacheSuccessMsg = stringResource(R.string.settings_clear_cache_success)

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
                            text = "Appearance · Typography · Local Storage",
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
                // Appearance & Typography
                item(key = "appearance_header") {
                    NexagramSectionHeader(
                        title = stringResource(R.string.settings_appearance_section),
                        badge = "Live Preview",
                    )
                }

                item(key = "appearance_card") {
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // Live Modern Chat Bubble Preview
                            ChatBubbleLivePreview(bubbleStyle = prefs.chatBubbleStyle)

                            // Theme Mode Selector
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    ThemeMode.entries.forEach { mode ->
                                        val selected = prefs.themeMode == mode
                                        val icon = when (mode) {
                                            ThemeMode.SYSTEM -> Icons.Filled.PhoneAndroid
                                            ThemeMode.LIGHT -> Icons.Filled.LightMode
                                            ThemeMode.DARK -> Icons.Filled.DarkMode
                                        }
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.setThemeMode(mode) },
                                            label = { Text(mode.label) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            // Custom Font Family Picker
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.FontDownload,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Custom Font Profile", style = MaterialTheme.typography.titleMedium)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(FontProfile.entries, key = { it.name }) { profile ->
                                        val selected = prefs.fontProfile == profile
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.setFontProfile(profile) },
                                            label = { Text(profile.displayName) },
                                            leadingIcon = if (selected) {
                                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            modifier = Modifier.testTag("font_profile_${profile.name.lowercase()}"),
                                        )
                                    }
                                }
                                Text(
                                    text = prefs.fontProfile.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            // Chat Bubble Corner Geometry
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Chat Bubble Geometry", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ChatBubbleStyle.entries.forEach { style ->
                                        val selected = prefs.chatBubbleStyle == style
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.setChatBubbleStyle(style) },
                                            label = { Text(style.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            modifier = Modifier.testTag("bubble_style_${style.name.lowercase()}"),
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            // Optional Dynamic Material You Toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setUseDynamicColor(!prefs.useDynamicColor) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconBadge(icon = Icons.Filled.ColorLens, contentDescription = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Android Dynamic Wallpaper Colors", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Off by default to preserve Nexagram Royal Blue & Silver branding.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = prefs.useDynamicColor,
                                    onCheckedChange = viewModel::setUseDynamicColor,
                                    modifier = Modifier.testTag("settings_dynamic_color_switch"),
                                )
                            }
                        }
                    }
                }

                // Local Storage & Cache Manager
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
                                            text = "Real disk usage across Room, DataStore & cache",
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                StorageStatTile(
                                    label = "Vault DB",
                                    value = formatByteSize(uiState.storage.databaseBytes),
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StorageStatTile(
                                    label = "Preferences",
                                    value = formatByteSize(uiState.storage.preferencesBytes),
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StorageStatTile(
                                    label = "App Cache",
                                    value = formatByteSize(uiState.storage.cacheBytes),
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.clearCache {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(clearCacheSuccessMsg)
                                        }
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

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setAutoDownloadWifiOnly(!prefs.autoDownloadWifiOnly) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconBadge(icon = Icons.Filled.Wifi, contentDescription = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-Download on Wi-Fi Only", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Applies to eligible media downloads once TDLib sync is active.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = prefs.autoDownloadWifiOnly,
                                    onCheckedChange = viewModel::setAutoDownloadWifiOnly,
                                    modifier = Modifier.testTag("settings_wifi_only_switch"),
                                )
                            }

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
                        }
                    }
                }

                // Build & Architecture Diagnostics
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
                                StatusPill(label = "Phase 1", dotColor = ext.verified)
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            ArchitectureMetaRow("Application ID", uiState.readiness.applicationId)
                            ArchitectureMetaRow("Android API Level", "API ${uiState.readiness.androidApiLevel}")
                            ArchitectureMetaRow("Storage Stack", "Room 2.7 (KSP) + DataStore 1.1")
                            ArchitectureMetaRow("Telegram Engine", "TDLib · Scheduled for Phase 2")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleLivePreview(
    bubbleStyle: ChatBubbleStyle,
) {
    val ext = LocalNexagramColors.current
    val radius = bubbleStyle.cornerDp.dp

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, ext.silverHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "CHAT BUBBLE PREVIEW",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Incoming silver-tinted bubble
            Surface(
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = radius,
                    bottomEnd = radius,
                    bottomStart = radius,
                ),
                color = ext.incomingBubble,
                modifier = Modifier.fillMaxWidth(0.82f),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = "Your Telegram, Your Rules.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.onIncomingBubble,
                    )
                    Text(
                        text = "09:41",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }

            // Outgoing royal blue bubble
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = radius,
                        topEnd = 4.dp,
                        bottomEnd = radius,
                        bottomStart = radius,
                    ),
                    color = ext.outgoingBubble,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxWidth(0.84f),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = "Royal Blue & Silver theme with custom typography active.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.onOutgoingBubble,
                        )
                        Text(
                            text = "09:42",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.onOutgoingBubble.copy(alpha = 0.78f),
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
            }
        }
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
