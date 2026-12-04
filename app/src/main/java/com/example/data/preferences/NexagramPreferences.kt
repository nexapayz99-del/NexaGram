package com.example.data.preferences

import com.example.ui.theme.FontProfile
import com.example.ui.theme.FontSizeScale
import com.example.ui.theme.ThemeMode

enum class VisibilityRule(val label: String, val summary: String) {
    EVERYBODY("Everybody", "Visible to all Telegram users"),
    MY_CONTACTS("My Contacts", "Restricted to saved contacts"),
    NOBODY("Nobody", "Hidden from all accounts"),
}

enum class NotificationPrivacyMode(val label: String, val summary: String) {
    HIDDEN("Hidden", "Show generic alert without sender or text"),
    SENDER_ONLY("Sender Only", "Display sender name, hide message text"),
    FULL("Full Preview", "Show sender name and message excerpt"),
}

enum class ChatBubbleStyle(val label: String, val cornerDp: Int) {
    MODERN("Modern", 20),
    CLASSIC("Classic", 14),
    COMPACT("Compact", 10),
}

enum class ChatBackgroundPreset(val label: String, val description: String) {
    ROYAL_CLEAN("Royal Clean", "Adaptive surface tone"),
    ROYAL_LATTICE("Royal Lattice", "Nexagram geometric navy weave"),
    SILVER_MIST("Silver Mist", "Soft brushed silver sheen"),
    DEEP_OBSIDIAN("Deep Obsidian", "High-contrast dark canvas"),
}

enum class ChatListDensity(val label: String, val verticalPaddingDp: Int, val avatarSizeDp: Int) {
    COMPACT("Compact", 8, 42),
    STANDARD("Standard", 12, 48),
    COMFORTABLE("Spacious", 16, 54),
}

enum class NavigationAppearance(val label: String) {
    LABELED("Icons + Labels"),
    COMPACT_ICONS("Minimal Icons"),
}

enum class NotificationSoundProfile(val label: String) {
    ROYAL_CHIME("Royal Chime"),
    SILVER_TAP("Silver Tap"),
    CRYSTAL_PULSE("Crystal Pulse"),
    SILENT("Silent"),
}

enum class MicAppearanceStyle(val label: String) {
    CLASSIC_SILVER("Silver Ring"),
    ROYAL_PULSE("Royal Crest"),
    MINIMAL_RING("Minimal Halo"),
}

/**
 * Ghost Mode & client-supported presence controls.
 * Strictly honors Telegram API capabilities — never fakes server-side offline states
 * or bypasses protected content / secret chat / self-destructing media restrictions.
 */
data class GhostModeConfig(
    val holdReadReceipts: Boolean = false,
    val holdPrivateReadReceipts: Boolean = true,
    val holdGroupReadReceipts: Boolean = true,
    val holdChannelReadReceipts: Boolean = true,
    val markReadAfterSend: Boolean = false,
    val suppressTypingIndicators: Boolean = false,
    val suppressOnlinePresence: Boolean = false,
    val autoArchiveBeforeDelete: Boolean = false,
) {
    val isAnyEnabled: Boolean
        get() = holdReadReceipts || suppressTypingIndicators || suppressOnlinePresence || autoArchiveBeforeDelete

    val activeControlCount: Int
        get() = listOf(
            holdReadReceipts,
            suppressTypingIndicators,
            suppressOnlinePresence,
            autoArchiveBeforeDelete,
        ).count { it }

    val isAnyActive: Boolean
        get() = holdReadReceipts || suppressTypingIndicators || suppressOnlinePresence

    fun shouldHoldReadReceiptsFor(chatKind: com.example.data.telegram.TelegramChatKind?): Boolean {
        if (!holdReadReceipts) return false
        return when (chatKind) {
            com.example.data.telegram.TelegramChatKind.PRIVATE,
            com.example.data.telegram.TelegramChatKind.SECRET -> holdPrivateReadReceipts
            com.example.data.telegram.TelegramChatKind.GROUP -> holdGroupReadReceipts
            com.example.data.telegram.TelegramChatKind.CHANNEL -> holdChannelReadReceipts
            null -> holdPrivateReadReceipts || holdGroupReadReceipts || holdChannelReadReceipts
        }
    }
}

data class NexagramPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontProfile: FontProfile = FontProfile.ROYAL_OUTFIT,
    val fontSizeScale: FontSizeScale = FontSizeScale.STANDARD,
    val useDynamicColor: Boolean = false,
    val chatBubbleStyle: ChatBubbleStyle = ChatBubbleStyle.MODERN,
    val chatBackgroundPreset: ChatBackgroundPreset = ChatBackgroundPreset.ROYAL_CLEAN,
    val chatListDensity: ChatListDensity = ChatListDensity.STANDARD,
    val navigationAppearance: NavigationAppearance = NavigationAppearance.LABELED,
    val notificationSoundProfile: NotificationSoundProfile = NotificationSoundProfile.ROYAL_CHIME,
    val perAccountThemeOverrides: Map<Long, ThemeMode> = emptyMap(),
    // Privacy Suite & Ghost Mode
    val ghostMode: GhostModeConfig = GhostModeConfig(),
    val perAccountGhostModeOverrides: Map<Long, GhostModeConfig> = emptyMap(),
    val onlineVisibility: VisibilityRule = VisibilityRule.MY_CONTACTS,
    val lastSeenVisibility: VisibilityRule = VisibilityRule.MY_CONTACTS,
    val profilePhotoVisibility: VisibilityRule = VisibilityRule.MY_CONTACTS,
    val forwardedLinkPrivacy: VisibilityRule = VisibilityRule.NOBODY,
    val chatPreviewsEnabled: Boolean = true,
    val notificationPrivacyMode: NotificationPrivacyMode = NotificationPrivacyMode.SENDER_ONLY,
    val screenSecurityEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val backgroundSyncEnabled: Boolean = true,
    // Voice Chat Transparency (non-blinking strictly OFF by default per spec)
    val nonBlinkingMicIndicator: Boolean = false,
    val micAppearanceStyle: MicAppearanceStyle = MicAppearanceStyle.CLASSIC_SILVER,
    // Local Storage Rules
    val autoDownloadWifiOnly: Boolean = true,
    val autoDownloadPhotos: Boolean = true,
    val autoDownloadVideos: Boolean = false,
    val mediaRetentionDays: Int = 30,
    val maxCacheLimitMb: Int = 512,
) {
    fun effectiveThemeMode(activeSlotId: Long?): ThemeMode =
        if (activeSlotId != null) perAccountThemeOverrides[activeSlotId] ?: themeMode else themeMode

    fun effectiveGhostMode(activeSlotId: Long?): GhostModeConfig =
        if (activeSlotId != null) perAccountGhostModeOverrides[activeSlotId] ?: ghostMode else ghostMode

    fun computePrivacyScore(activeSlotId: Long? = null): Int {
        val activeGhost = effectiveGhostMode(activeSlotId)
        var score = 15 // Baseline: protected media rules strictly enforced + Keystore encrypted TDLib DB
        score += when (onlineVisibility) {
            VisibilityRule.NOBODY -> 14
            VisibilityRule.MY_CONTACTS -> 9
            VisibilityRule.EVERYBODY -> 2
        }
        score += when (lastSeenVisibility) {
            VisibilityRule.NOBODY -> 14
            VisibilityRule.MY_CONTACTS -> 9
            VisibilityRule.EVERYBODY -> 2
        }
        score += when (profilePhotoVisibility) {
            VisibilityRule.NOBODY -> 9
            VisibilityRule.MY_CONTACTS -> 6
            VisibilityRule.EVERYBODY -> 2
        }
        score += when (forwardedLinkPrivacy) {
            VisibilityRule.NOBODY -> 9
            VisibilityRule.MY_CONTACTS -> 5
            VisibilityRule.EVERYBODY -> 1
        }
        score += when (notificationPrivacyMode) {
            NotificationPrivacyMode.HIDDEN -> 14
            NotificationPrivacyMode.SENDER_ONLY -> 9
            NotificationPrivacyMode.FULL -> 3
        }
        if (screenSecurityEnabled) score += 10
        if (appLockEnabled) score += 10
        if (chatPreviewsEnabled) score += 5
        if (activeGhost.holdReadReceipts) score += 3
        if (activeGhost.suppressTypingIndicators) score += 2
        if (activeGhost.suppressOnlinePresence) score += 3
        return score.coerceIn(0, 100)
    }
}
