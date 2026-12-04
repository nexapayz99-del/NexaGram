package com.example.ui.screens.privacy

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.ForwardToInbox
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.MicAppearanceStyle
import com.example.data.preferences.NotificationPrivacyMode
import com.example.data.preferences.VisibilityRule
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.NexagramSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalNexagramColors

private enum class VisibilityTarget(val title: String, val subtitle: String) {
    ONLINE("Online Status", "Official Telegram online indicator visibility"),
    LAST_SEEN("Last Seen Timestamp", "Official Telegram last-seen precision rule"),
    PROFILE_PHOTO("Profile Photo", "Control who can view your Telegram profile photo"),
    FORWARDED_LINKS("Forwarded Message Links", "Control whether forwarded messages link back to your account"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDashboardScreen(
    viewModel: PrivacyViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val ghost = uiState.effectiveGhostMode
    val ext = LocalNexagramColors.current
    val privacyScore = remember(prefs, uiState.activeSlotId) { prefs.computePrivacyScore(uiState.activeSlotId) }
    val snackbarHostState = remember { SnackbarHostState() }

    var activePicker by remember { mutableStateOf<VisibilityTarget?>(null) }

    LaunchedEffect(uiState.lastSyncFeedback) {
        uiState.lastSyncFeedback?.let { feedback ->
            snackbarHostState.showSnackbar(feedback)
            viewModel.consumeSyncFeedback()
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
                            text = stringResource(R.string.privacy_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "On-Device Protection & Official Telegram Controls",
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
                // Privacy Posture Hero Card
                item(key = "privacy_hero") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = Color(0xFF071C3B),
                        border = BorderStroke(1.dp, Color(0x5594B8FF)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                painter = painterResource(id = R.drawable.img_royal_vault_backdrop),
                                contentDescription = stringResource(R.string.cd_privacy_backdrop),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .matchParentSize()
                                    .alpha(0.42f),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xDD071838), Color(0xCC123285))
                                        )
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.privacy_score_label),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFDCE6FA),
                                    )
                                    StatusPill(
                                        label = when {
                                            privacyScore >= 80 -> "Hardened"
                                            privacyScore >= 55 -> "Balanced"
                                            else -> "Relaxed"
                                        },
                                        dotColor = if (privacyScore >= 70) Color(0xFF34D399) else Color(0xFFFBBF24),
                                        containerColor = Color(0x33000000),
                                        contentColor = Color.White,
                                    )
                                }

                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "$privacyScore",
                                        style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.testTag("privacy_score_value"),
                                    )
                                    Text(
                                        text = " / 100",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color(0xFFB8C7DC),
                                        modifier = Modifier.padding(bottom = 6.dp),
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { privacyScore / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = Color(0xFF6B9EFF),
                                    trackColor = Color(0x40FFFFFF),
                                )

                                Text(
                                    text = buildString {
                                        if (prefs.appLockEnabled) append("App Lock active · ")
                                        if (prefs.screenSecurityEnabled) {
                                            append("FLAG_SECURE active · ")
                                        } else {
                                            append("Enable Screen Security or App Lock below for maximum protection. ")
                                        }
                                        append("TDLib database encrypted via Android Keystore.")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC8D7F2),
                                )
                            }
                        }
                    }
                }

                // Dedicated Ghost Mode Dashboard
                item(key = "ghost_mode_header") {
                    NexagramSectionHeader(
                        title = "Ghost Mode Dashboard",
                        badge = if (ghost.isAnyEnabled) "${ghost.activeControlCount} Active" else "Off",
                    )
                }

                item(key = "ghost_mode_card") {
                    NexagramCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            PrivacySwitchRow(
                                icon = Icons.Filled.VisibilityOff,
                                title = "Ghost Mode Quick Toggle",
                                description = "Enable read-receipt hold, typing suppression, and foreground online pause together.",
                                checked = ghost.holdReadReceipts &&
                                    ghost.suppressTypingIndicators &&
                                    ghost.suppressOnlinePresence,
                                onCheckedChange = viewModel::toggleAllGhostMode,
                                testTag = "ghost_mode_master_switch",
                            )
                            if (uiState.activeSlotId != null) {
                                HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Scope:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FilterChip(
                                        selected = !uiState.hasAccountGhostOverride,
                                        onClick = { viewModel.setGhostModeScopePerAccount(false) },
                                        label = { Text("Global Default") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier.testTag("ghost_scope_global"),
                                    )
                                    FilterChip(
                                        selected = uiState.hasAccountGhostOverride,
                                        onClick = { viewModel.setGhostModeScopePerAccount(true) },
                                        label = { Text("Account #${uiState.activeSlotId}") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier.testTag("ghost_scope_account"),
                                    )
                                }
                            }
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacySwitchRow(
                                icon = Icons.Filled.MarkChatUnread,
                                title = "Hold Read Receipts on Open",
                                description = "Do not invoke TDLib viewMessages automatically when opening a chat. Use Mark Read inside the chat when ready.",
                                checked = ghost.holdReadReceipts,
                                onCheckedChange = viewModel::setHoldReadReceipts,
                                testTag = "ghost_hold_read_receipts_switch",
                            )
                            if (ghost.holdReadReceipts) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Apply Read-Receipt Hold To:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = ghost.holdPrivateReadReceipts,
                                            onClick = { viewModel.setHoldPrivateReadReceipts(!ghost.holdPrivateReadReceipts) },
                                            label = { Text("Private") },
                                            leadingIcon = if (ghost.holdPrivateReadReceipts) {
                                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            modifier = Modifier.testTag("ghost_scope_private_reads"),
                                        )
                                        FilterChip(
                                            selected = ghost.holdGroupReadReceipts,
                                            onClick = { viewModel.setHoldGroupReadReceipts(!ghost.holdGroupReadReceipts) },
                                            label = { Text("Groups") },
                                            leadingIcon = if (ghost.holdGroupReadReceipts) {
                                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            modifier = Modifier.testTag("ghost_scope_group_reads"),
                                        )
                                        FilterChip(
                                            selected = ghost.holdChannelReadReceipts,
                                            onClick = { viewModel.setHoldChannelReadReceipts(!ghost.holdChannelReadReceipts) },
                                            label = { Text("Channels") },
                                            leadingIcon = if (ghost.holdChannelReadReceipts) {
                                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            modifier = Modifier.testTag("ghost_scope_channel_reads"),
                                        )
                                    }
                                }
                                HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                                PrivacySwitchRow(
                                    icon = Icons.Filled.Visibility,
                                    title = "Mark Read Only After Sending",
                                    description = "Keep messages unread while reading, then automatically mark the chat read once you send a reply.",
                                    checked = ghost.markReadAfterSend,
                                    onCheckedChange = viewModel::setMarkReadAfterSend,
                                    testTag = "ghost_mark_read_after_send_switch",
                                )
                            }
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacySwitchRow(
                                icon = Icons.Filled.EditOff,
                                title = "Suppress Typing Indicators",
                                description = "Stop sending TDLib ChatActionTyping updates while composing messages.",
                                checked = ghost.suppressTypingIndicators,
                                onCheckedChange = viewModel::setSuppressTypingIndicators,
                                testTag = "ghost_suppress_typing_switch",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacySwitchRow(
                                icon = Icons.Filled.DoNotDisturbOn,
                                title = "Pause Foreground Online Heartbeat",
                                description = "Sets TDLib option online=false while browsing. Replying or another Telegram device still updates server status.",
                                checked = ghost.suppressOnlinePresence,
                                onCheckedChange = viewModel::setSuppressOnlinePresence,
                                testTag = "ghost_suppress_online_switch",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacySwitchRow(
                                icon = Icons.Filled.Archive,
                                title = "Auto-Archive Eligible Deleted Messages",
                                description = "Optionally snapshot already-received non-protected messages into your local Vault before remote deletion. Never captures secret chats or self-destructing media.",
                                checked = ghost.autoArchiveBeforeDelete,
                                onCheckedChange = viewModel::setAutoArchiveBeforeDelete,
                                testTag = "ghost_auto_archive_deleted_switch",
                            )
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Honest Telegram API Scope: Ghost Mode uses only client-side TDLib controls (deferring viewMessages, omitting sendChatAction, and setting option online=false). Sending messages or reading chats on another device will still update status on Telegram servers.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                // Active On-Device Privacy Controls
                item(key = "active_controls_header") {
                    NexagramSectionHeader(
                        title = stringResource(R.string.privacy_active_section),
                        badge = "On-Device",
                    )
                }

                item(key = "active_controls_card") {
                    NexagramCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            PrivacySwitchRow(
                                icon = Icons.Filled.Fingerprint,
                                title = "Local App Lock (PIN / Biometric)",
                                description = "Require Android device credential unlock whenever Nexagram opens.",
                                checked = prefs.appLockEnabled,
                                onCheckedChange = viewModel::setAppLockEnabled,
                                testTag = "privacy_app_lock_switch",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacySwitchRow(
                                icon = Icons.Filled.PhonelinkLock,
                                title = stringResource(R.string.privacy_screen_security_title),
                                description = stringResource(R.string.privacy_screen_security_desc),
                                checked = prefs.screenSecurityEnabled,
                                onCheckedChange = viewModel::setScreenSecurityEnabled,
                                testTag = "privacy_screen_security_switch",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacySwitchRow(
                                icon = Icons.Filled.RemoveRedEye,
                                title = stringResource(R.string.privacy_chat_preview_title),
                                description = stringResource(R.string.privacy_chat_preview_desc),
                                checked = prefs.chatPreviewsEnabled,
                                onCheckedChange = viewModel::setChatPreviewsEnabled,
                                testTag = "privacy_chat_preview_switch",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacySwitchRow(
                                icon = Icons.Filled.Sync,
                                title = "Background Session Sync",
                                description = "Keep TDLib session refreshed while app is active; disable to conserve battery & data.",
                                checked = prefs.backgroundSyncEnabled,
                                onCheckedChange = viewModel::setBackgroundSyncEnabled,
                                testTag = "privacy_background_sync_switch",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))

                            // Notification Privacy Selector
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(icon = Icons.Filled.NotificationsOff, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Notification Privacy", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = prefs.notificationPrivacyMode.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    NotificationPrivacyMode.entries.forEach { mode ->
                                        val selected = prefs.notificationPrivacyMode == mode
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.setNotificationPrivacyMode(mode) },
                                            label = {
                                                Text(
                                                    text = mode.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                            modifier = Modifier.testTag("notif_privacy_${mode.name.lowercase()}"),
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))

                            // Non-bypassable Protected Media Compliance Indicator
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconBadge(
                                    icon = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = ext.verified,
                                    containerColor = ext.verified.copy(alpha = 0.14f),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.privacy_protected_media_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = stringResource(R.string.privacy_protected_media_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(label = "Enforced", dotColor = ext.verified)
                            }
                        }
                    }
                }

                // Official Telegram Account Privacy Rules (Live TDLib Sync)
                item(key = "telegram_rules_header") {
                    NexagramSectionHeader(
                        title = stringResource(R.string.privacy_telegram_section),
                        badge = if (uiState.isTelegramConnected) "TDLib Live Sync" else "Saved Locally",
                    )
                }

                item(key = "telegram_rules_card") {
                    NexagramCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            PrivacyRuleRow(
                                icon = Icons.Filled.Visibility,
                                title = "Online Status",
                                value = prefs.onlineVisibility.label,
                                onClick = { activePicker = VisibilityTarget.ONLINE },
                                testTag = "privacy_rule_online",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacyRuleRow(
                                icon = Icons.Filled.Schedule,
                                title = "Last Seen Timestamp",
                                value = prefs.lastSeenVisibility.label,
                                onClick = { activePicker = VisibilityTarget.LAST_SEEN },
                                testTag = "privacy_rule_last_seen",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacyRuleRow(
                                icon = Icons.Filled.AccountCircle,
                                title = "Profile Photo Visibility",
                                value = prefs.profilePhotoVisibility.label,
                                onClick = { activePicker = VisibilityTarget.PROFILE_PHOTO },
                                testTag = "privacy_rule_photo",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            PrivacyRuleRow(
                                icon = Icons.Filled.ForwardToInbox,
                                title = "Forwarded Message Links",
                                value = prefs.forwardedLinkPrivacy.label,
                                onClick = { activePicker = VisibilityTarget.FORWARDED_LINKS },
                                testTag = "privacy_rule_forwarded",
                            )
                        }
                    }
                }

                // Voice Chat Transparency Section
                item(key = "voice_section_header") {
                    NexagramSectionHeader(
                        title = stringResource(R.string.privacy_voice_section),
                        badge = "Honest Mic Status",
                    )
                }

                item(key = "voice_section_card") {
                    NexagramCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            PrivacySwitchRow(
                                icon = Icons.Filled.Mic,
                                title = stringResource(R.string.privacy_non_blinking_mic_title),
                                description = stringResource(R.string.privacy_non_blinking_mic_desc),
                                checked = prefs.nonBlinkingMicIndicator,
                                onCheckedChange = viewModel::setNonBlinkingMicIndicator,
                                testTag = "privacy_non_blinking_mic_switch",
                            )
                            HorizontalDivider(color = ext.silverHairline, modifier = Modifier.padding(horizontal = 16.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.GppGood,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Custom Microphone Appearance",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MicAppearanceStyle.entries.forEach { style ->
                                        val selected = prefs.micAppearanceStyle == style
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.setMicAppearanceStyle(style) },
                                            label = { Text(style.label) },
                                            leadingIcon = if (selected) {
                                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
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

    activePicker?.let { target ->
        val currentRule = when (target) {
            VisibilityTarget.ONLINE -> prefs.onlineVisibility
            VisibilityTarget.LAST_SEEN -> prefs.lastSeenVisibility
            VisibilityTarget.PROFILE_PHOTO -> prefs.profilePhotoVisibility
            VisibilityTarget.FORWARDED_LINKS -> prefs.forwardedLinkPrivacy
        }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activePicker = null },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(target.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = if (uiState.isTelegramConnected) {
                        "${target.subtitle}. Selecting an option immediately syncs via official TDLib setUserPrivacySettingRules."
                    } else {
                        "${target.subtitle}. Saved in local DataStore and applied via official Telegram privacy API when signed in."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                VisibilityRule.entries.forEach { rule ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (rule == currentRule) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                when (target) {
                                    VisibilityTarget.ONLINE -> viewModel.setOnlineVisibility(rule)
                                    VisibilityTarget.LAST_SEEN -> viewModel.setLastSeenVisibility(rule)
                                    VisibilityTarget.PROFILE_PHOTO -> viewModel.setProfilePhotoVisibility(rule)
                                    VisibilityTarget.FORWARDED_LINKS -> viewModel.setForwardedLinkPrivacy(rule)
                                }
                                activePicker = null
                            }
                            .testTag("visibility_option_${rule.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = rule == currentRule, onClick = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(rule.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = rule.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun PrivacySwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = icon, contentDescription = null)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun PrivacyRuleRow(
    icon: ImageVector,
    title: String,
    value: String,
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
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Edit $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
