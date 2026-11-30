package com.example.data.preferences

import com.example.ui.theme.FontProfile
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

enum class MicAppearanceStyle(val label: String) {
    CLASSIC_SILVER("Silver Ring"),
    ROYAL_PULSE("Royal Crest"),
    MINIMAL_RING("Minimal Halo"),
}

data class NexagramPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontProfile: FontProfile = FontProfile.ROYAL_OUTFIT,
    val useDynamicColor: Boolean = false,
    val chatBubbleStyle: ChatBubbleStyle = ChatBubbleStyle.MODERN,
    // Privacy Suite
    val onlineVisibility: VisibilityRule = VisibilityRule.MY_CONTACTS,
    val lastSeenVisibility: VisibilityRule = VisibilityRule.MY_CONTACTS,
    val profilePhotoVisibility: VisibilityRule = VisibilityRule.MY_CONTACTS,
    val forwardedLinkPrivacy: VisibilityRule = VisibilityRule.NOBODY,
    val chatPreviewsEnabled: Boolean = true,
    val notificationPrivacyMode: NotificationPrivacyMode = NotificationPrivacyMode.SENDER_ONLY,
    val screenSecurityEnabled: Boolean = false,
    // Voice Chat Transparency (non-blinking strictly OFF by default per spec)
    val nonBlinkingMicIndicator: Boolean = false,
    val micAppearanceStyle: MicAppearanceStyle = MicAppearanceStyle.CLASSIC_SILVER,
    // Local Storage Rules
    val autoDownloadWifiOnly: Boolean = true,
    val mediaRetentionDays: Int = 30,
    val maxCacheLimitMb: Int = 512,
) {
    /**
     * Computes a transparent 0-100 local privacy posture score based on active preferences.
     */
    fun computePrivacyScore(): Int {
        var score = 20 // Baseline: protected media rules always respected + local-only vault
        score += when (onlineVisibility) {
            VisibilityRule.NOBODY -> 15
            VisibilityRule.MY_CONTACTS -> 10
            VisibilityRule.EVERYBODY -> 2
        }
        score += when (lastSeenVisibility) {
            VisibilityRule.NOBODY -> 15
            VisibilityRule.MY_CONTACTS -> 10
            VisibilityRule.EVERYBODY -> 2
        }
        score += when (profilePhotoVisibility) {
            VisibilityRule.NOBODY -> 10
            VisibilityRule.MY_CONTACTS -> 7
            VisibilityRule.EVERYBODY -> 2
        }
        score += when (forwardedLinkPrivacy) {
            VisibilityRule.NOBODY -> 10
            VisibilityRule.MY_CONTACTS -> 6
            VisibilityRule.EVERYBODY -> 1
        }
        score += when (notificationPrivacyMode) {
            NotificationPrivacyMode.HIDDEN -> 15
            NotificationPrivacyMode.SENDER_ONLY -> 10
            NotificationPrivacyMode.FULL -> 3
        }
        if (screenSecurityEnabled) score += 10
        if (chatPreviewsEnabled) score += 5
        return score.coerceIn(0, 100)
    }
}
