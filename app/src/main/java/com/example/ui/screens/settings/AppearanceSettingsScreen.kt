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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.ChatBackgroundPreset
import com.example.data.preferences.ChatBubbleStyle
import com.example.data.preferences.ChatListDensity
import com.example.data.preferences.NavigationAppearance
import com.example.data.preferences.NotificationSoundProfile
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.NexagramSectionHeader
import com.example.ui.screens.chats.ChatBackgroundLayer
import com.example.ui.theme.FontProfile
import com.example.ui.theme.FontSizeScale
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val ext = LocalNexagramColors.current
    val activeSlotId = uiState.activeSlotId
    val accountOverride = activeSlotId?.let { prefs.perAccountThemeOverrides[it] }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("appearance_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to settings",
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Appearance & Customization",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Themes · Fonts · Backgrounds · Density",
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
                // Live interactive chat preview
                item(key = "live_preview") {
                    NexagramSectionHeader(title = "Live Conversation Preview", badge = prefs.chatBackgroundPreset.label)
                    Spacer(modifier = Modifier.height(8.dp))
                    LiveAppearancePreviewCard(
                        bubbleStyle = prefs.chatBubbleStyle,
                        backgroundPreset = prefs.chatBackgroundPreset,
                    )
                }

                // Theme & AMOLED Black
                item(key = "theme_card") {
                    NexagramSectionHeader(title = "Theme Palette", badge = prefs.effectiveThemeMode(activeSlotId).label)
                    Spacer(modifier = Modifier.height(8.dp))
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text("Global App Theme", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ThemeMode.entries, key = { it.name }) { mode ->
                                    val icon = when (mode) {
                                        ThemeMode.SYSTEM -> Icons.Filled.PhoneAndroid
                                        ThemeMode.ROYAL_BLUE -> Icons.Filled.ColorLens
                                        ThemeMode.METALLIC_SILVER -> Icons.Filled.Wallpaper
                                        ThemeMode.LIGHT -> Icons.Filled.LightMode
                                        ThemeMode.DARK -> Icons.Filled.DarkMode
                                        ThemeMode.AMOLED -> Icons.Filled.NightlightRound
                                    }
                                    FilterChip(
                                        selected = prefs.themeMode == mode,
                                        onClick = { viewModel.setThemeMode(mode) },
                                        label = { Text(mode.label) },
                                        leadingIcon = {
                                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        colors = selectedChipColors(),
                                        modifier = Modifier.testTag("appearance_theme_${mode.name.lowercase()}"),
                                    )
                                }
                            }

                            if (activeSlotId != null) {
                                HorizontalDivider(color = ext.silverHairline)
                                Text(
                                    text = "Per-Account Theme Override (Slot #$activeSlotId)",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Optionally assign a distinct color theme to your currently active Telegram account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item(key = "inherit_global") {
                                        FilterChip(
                                            selected = accountOverride == null,
                                            onClick = { viewModel.setAccountThemeOverride(activeSlotId, null) },
                                            label = { Text("Use Global") },
                                            colors = selectedChipColors(),
                                        )
                                    }
                                    items(ThemeMode.entries, key = { "acct_${it.name}" }) { mode ->
                                        FilterChip(
                                            selected = accountOverride == mode,
                                            onClick = { viewModel.setAccountThemeOverride(activeSlotId, mode) },
                                            label = { Text(mode.label) },
                                            colors = selectedChipColors(),
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ext.silverHairline)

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
                                        text = "Off by default to keep Nexagram Royal Blue & Metallic Silver branding.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = prefs.useDynamicColor,
                                    onCheckedChange = viewModel::setUseDynamicColor,
                                    modifier = Modifier.testTag("appearance_dynamic_color_switch"),
                                )
                            }
                        }
                    }
                }

                // Typography & Font Size Scale
                item(key = "typography_card") {
                    NexagramSectionHeader(title = "Typography & Text Scale", badge = prefs.fontSizeScale.label)
                    Spacer(modifier = Modifier.height(8.dp))
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.FontDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Bundled Font Profile", style = MaterialTheme.typography.titleMedium)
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
                                        colors = selectedChipColors(),
                                        modifier = Modifier.testTag("appearance_font_${profile.name.lowercase()}"),
                                    )
                                }
                            }
                            Text(
                                text = prefs.fontProfile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            HorizontalDivider(color = ext.silverHairline)

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Font Size Scale", style = MaterialTheme.typography.titleMedium)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(FontSizeScale.entries, key = { it.name }) { scale ->
                                    FilterChip(
                                        selected = prefs.fontSizeScale == scale,
                                        onClick = { viewModel.setFontSizeScale(scale) },
                                        label = { Text(scale.label) },
                                        colors = selectedChipColors(),
                                        modifier = Modifier.testTag("appearance_scale_${scale.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                }

                // Chat Bubbles & Backgrounds
                item(key = "bubbles_backgrounds_card") {
                    NexagramSectionHeader(title = "Chat Canvas & Bubbles")
                    Spacer(modifier = Modifier.height(8.dp))
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text("Bubble Geometry", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChatBubbleStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = prefs.chatBubbleStyle == style,
                                        onClick = { viewModel.setChatBubbleStyle(style) },
                                        label = { Text(style.label) },
                                        colors = selectedChipColors(),
                                        modifier = Modifier.testTag("appearance_bubble_${style.name.lowercase()}"),
                                    )
                                }
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Chat Background Preset", style = MaterialTheme.typography.titleMedium)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ChatBackgroundPreset.entries, key = { it.name }) { preset ->
                                    FilterChip(
                                        selected = prefs.chatBackgroundPreset == preset,
                                        onClick = { viewModel.setChatBackgroundPreset(preset) },
                                        label = { Text(preset.label) },
                                        colors = selectedChipColors(),
                                        modifier = Modifier.testTag("appearance_bg_${preset.name.lowercase()}"),
                                    )
                                }
                            }
                            Text(
                                text = prefs.chatBackgroundPreset.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Layout Density, Navigation Style & Notification Sound Profile
                item(key = "layout_sound_card") {
                    NexagramSectionHeader(title = "Layout & Alert Tone")
                    Spacer(modifier = Modifier.height(8.dp))
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ViewAgenda, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Chat List Density", style = MaterialTheme.typography.titleMedium)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChatListDensity.entries.forEach { density ->
                                    FilterChip(
                                        selected = prefs.chatListDensity == density,
                                        onClick = { viewModel.setChatListDensity(density) },
                                        label = { Text(density.label) },
                                        colors = selectedChipColors(),
                                        modifier = Modifier.testTag("appearance_density_${density.name.lowercase()}"),
                                    )
                                }
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            Text("Navigation Bar Style", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NavigationAppearance.entries.forEach { navStyle ->
                                    FilterChip(
                                        selected = prefs.navigationAppearance == navStyle,
                                        onClick = { viewModel.setNavigationAppearance(navStyle) },
                                        label = { Text(navStyle.label) },
                                        colors = selectedChipColors(),
                                        modifier = Modifier.testTag("appearance_nav_${navStyle.name.lowercase()}"),
                                    )
                                }
                            }

                            HorizontalDivider(color = ext.silverHairline)

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Notification Sound Profile", style = MaterialTheme.typography.titleMedium)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(NotificationSoundProfile.entries, key = { it.name }) { sound ->
                                    FilterChip(
                                        selected = prefs.notificationSoundProfile == sound,
                                        onClick = { viewModel.setNotificationSoundProfile(sound) },
                                        label = { Text(sound.label) },
                                        colors = selectedChipColors(),
                                        modifier = Modifier.testTag("appearance_sound_${sound.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAppearancePreviewCard(
    bubbleStyle: ChatBubbleStyle,
    backgroundPreset: ChatBackgroundPreset,
) {
    val ext = LocalNexagramColors.current
    val radius = bubbleStyle.cornerDp.dp

    Surface(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, ext.silverHairline),
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(MaterialTheme.shapes.large),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ChatBackgroundLayer(preset = backgroundPreset)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "LIVE PREVIEW · ${bubbleStyle.label.uppercase()} · ${backgroundPreset.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = if (backgroundPreset == ChatBackgroundPreset.DEEP_OBSIDIAN) {
                        androidx.compose.ui.graphics.Color(0xFFA8BBE0)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = radius, bottomEnd = radius, bottomStart = radius),
                        color = ext.incomingBubble,
                        modifier = Modifier.fillMaxWidth(0.78f),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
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
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(topStart = radius, topEnd = 4.dp, bottomEnd = radius, bottomStart = radius),
                            color = ext.outgoingBubble,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxWidth(0.82f),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = "Royal Blue, Silver & AMOLED customization applies live.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.onOutgoingBubble,
                                )
                                Text(
                                    text = "09:42 ✓✓",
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
    }
}

@Composable
private fun selectedChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
)
