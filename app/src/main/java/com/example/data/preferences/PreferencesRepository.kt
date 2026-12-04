package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.FontProfile
import com.example.ui.theme.FontSizeScale
import com.example.ui.theme.ThemeMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.nexagramDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nexagram_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_PROFILE = stringPreferencesKey("font_profile")
        val FONT_SIZE_SCALE = stringPreferencesKey("font_size_scale")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val CHAT_BUBBLE_STYLE = stringPreferencesKey("chat_bubble_style")
        val CHAT_BACKGROUND = stringPreferencesKey("chat_background")
        val CHAT_LIST_DENSITY = stringPreferencesKey("chat_list_density")
        val NAV_APPEARANCE = stringPreferencesKey("nav_appearance")
        val NOTIFICATION_SOUND = stringPreferencesKey("notification_sound")
        val PER_ACCOUNT_THEMES = stringPreferencesKey("per_account_themes")
        val GHOST_HOLD_READ_RECEIPTS = booleanPreferencesKey("ghost_hold_read_receipts")
        val GHOST_HOLD_PRIVATE_READS = booleanPreferencesKey("ghost_hold_private_reads")
        val GHOST_HOLD_GROUP_READS = booleanPreferencesKey("ghost_hold_group_reads")
        val GHOST_HOLD_CHANNEL_READS = booleanPreferencesKey("ghost_hold_channel_reads")
        val GHOST_MARK_READ_AFTER_SEND = booleanPreferencesKey("ghost_mark_read_after_send")
        val GHOST_SUPPRESS_TYPING = booleanPreferencesKey("ghost_suppress_typing")
        val GHOST_SUPPRESS_ONLINE = booleanPreferencesKey("ghost_suppress_online")
        val GHOST_AUTO_ARCHIVE_DELETED = booleanPreferencesKey("ghost_auto_archive_deleted")
        val PER_ACCOUNT_GHOST_MODES = stringPreferencesKey("per_account_ghost_modes")
        val ONLINE_VISIBILITY = stringPreferencesKey("online_visibility")
        val LAST_SEEN_VISIBILITY = stringPreferencesKey("last_seen_visibility")
        val PROFILE_PHOTO_VISIBILITY = stringPreferencesKey("profile_photo_visibility")
        val FORWARDED_LINK_PRIVACY = stringPreferencesKey("forwarded_link_privacy")
        val CHAT_PREVIEWS_ENABLED = booleanPreferencesKey("chat_previews_enabled")
        val NOTIFICATION_PRIVACY = stringPreferencesKey("notification_privacy")
        val SCREEN_SECURITY = booleanPreferencesKey("screen_security")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val BACKGROUND_SYNC = booleanPreferencesKey("background_sync")
        val NON_BLINKING_MIC = booleanPreferencesKey("non_blinking_mic")
        val MIC_APPEARANCE = stringPreferencesKey("mic_appearance")
        val AUTO_DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("auto_download_wifi_only")
        val AUTO_DOWNLOAD_PHOTOS = booleanPreferencesKey("auto_download_photos")
        val AUTO_DOWNLOAD_VIDEOS = booleanPreferencesKey("auto_download_videos")
        val MEDIA_RETENTION_DAYS = intPreferencesKey("media_retention_days")
        val MAX_CACHE_LIMIT_MB = intPreferencesKey("max_cache_limit_mb")
    }

    val preferencesFlow: Flow<NexagramPreferences> = context.nexagramDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            NexagramPreferences(
                themeMode = prefs[Keys.THEME_MODE].toEnumOrDefault(ThemeMode.SYSTEM),
                fontProfile = prefs[Keys.FONT_PROFILE].toEnumOrDefault(FontProfile.ROYAL_OUTFIT),
                fontSizeScale = prefs[Keys.FONT_SIZE_SCALE].toEnumOrDefault(FontSizeScale.STANDARD),
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
                chatBubbleStyle = prefs[Keys.CHAT_BUBBLE_STYLE].toEnumOrDefault(ChatBubbleStyle.MODERN),
                chatBackgroundPreset = prefs[Keys.CHAT_BACKGROUND].toEnumOrDefault(ChatBackgroundPreset.ROYAL_CLEAN),
                chatListDensity = prefs[Keys.CHAT_LIST_DENSITY].toEnumOrDefault(ChatListDensity.STANDARD),
                navigationAppearance = prefs[Keys.NAV_APPEARANCE].toEnumOrDefault(NavigationAppearance.LABELED),
                notificationSoundProfile = prefs[Keys.NOTIFICATION_SOUND].toEnumOrDefault(NotificationSoundProfile.ROYAL_CHIME),
                perAccountThemeOverrides = decodePerAccountThemes(prefs[Keys.PER_ACCOUNT_THEMES]),
                ghostMode = GhostModeConfig(
                    holdReadReceipts = prefs[Keys.GHOST_HOLD_READ_RECEIPTS] ?: false,
                    holdPrivateReadReceipts = prefs[Keys.GHOST_HOLD_PRIVATE_READS] ?: true,
                    holdGroupReadReceipts = prefs[Keys.GHOST_HOLD_GROUP_READS] ?: true,
                    holdChannelReadReceipts = prefs[Keys.GHOST_HOLD_CHANNEL_READS] ?: true,
                    markReadAfterSend = prefs[Keys.GHOST_MARK_READ_AFTER_SEND] ?: false,
                    suppressTypingIndicators = prefs[Keys.GHOST_SUPPRESS_TYPING] ?: false,
                    suppressOnlinePresence = prefs[Keys.GHOST_SUPPRESS_ONLINE] ?: false,
                    autoArchiveBeforeDelete = prefs[Keys.GHOST_AUTO_ARCHIVE_DELETED] ?: false,
                ),
                perAccountGhostModeOverrides = decodePerAccountGhostModes(prefs[Keys.PER_ACCOUNT_GHOST_MODES]),
                onlineVisibility = prefs[Keys.ONLINE_VISIBILITY].toEnumOrDefault(VisibilityRule.MY_CONTACTS),
                lastSeenVisibility = prefs[Keys.LAST_SEEN_VISIBILITY].toEnumOrDefault(VisibilityRule.MY_CONTACTS),
                profilePhotoVisibility = prefs[Keys.PROFILE_PHOTO_VISIBILITY].toEnumOrDefault(VisibilityRule.MY_CONTACTS),
                forwardedLinkPrivacy = prefs[Keys.FORWARDED_LINK_PRIVACY].toEnumOrDefault(VisibilityRule.NOBODY),
                chatPreviewsEnabled = prefs[Keys.CHAT_PREVIEWS_ENABLED] ?: true,
                notificationPrivacyMode = prefs[Keys.NOTIFICATION_PRIVACY].toEnumOrDefault(NotificationPrivacyMode.SENDER_ONLY),
                screenSecurityEnabled = prefs[Keys.SCREEN_SECURITY] ?: false,
                appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
                backgroundSyncEnabled = prefs[Keys.BACKGROUND_SYNC] ?: true,
                nonBlinkingMicIndicator = prefs[Keys.NON_BLINKING_MIC] ?: false,
                micAppearanceStyle = prefs[Keys.MIC_APPEARANCE].toEnumOrDefault(MicAppearanceStyle.CLASSIC_SILVER),
                autoDownloadWifiOnly = prefs[Keys.AUTO_DOWNLOAD_WIFI_ONLY] ?: true,
                autoDownloadPhotos = prefs[Keys.AUTO_DOWNLOAD_PHOTOS] ?: true,
                autoDownloadVideos = prefs[Keys.AUTO_DOWNLOAD_VIDEOS] ?: false,
                mediaRetentionDays = prefs[Keys.MEDIA_RETENTION_DAYS] ?: 30,
                maxCacheLimitMb = prefs[Keys.MAX_CACHE_LIMIT_MB] ?: 512,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nexagramDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccountThemeOverride(slotId: Long, mode: ThemeMode?) {
        context.nexagramDataStore.edit { prefs ->
            val current = decodePerAccountThemes(prefs[Keys.PER_ACCOUNT_THEMES]).toMutableMap()
            if (mode == null) current.remove(slotId) else current[slotId] = mode
            prefs[Keys.PER_ACCOUNT_THEMES] = encodePerAccountThemes(current)
        }
    }

    suspend fun setFontProfile(profile: FontProfile) {
        context.nexagramDataStore.edit { it[Keys.FONT_PROFILE] = profile.name }
    }

    suspend fun setFontSizeScale(scale: FontSizeScale) {
        context.nexagramDataStore.edit { it[Keys.FONT_SIZE_SCALE] = scale.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setChatBubbleStyle(style: ChatBubbleStyle) {
        context.nexagramDataStore.edit { it[Keys.CHAT_BUBBLE_STYLE] = style.name }
    }

    suspend fun setChatBackgroundPreset(preset: ChatBackgroundPreset) {
        context.nexagramDataStore.edit { it[Keys.CHAT_BACKGROUND] = preset.name }
    }

    suspend fun setChatListDensity(density: ChatListDensity) {
        context.nexagramDataStore.edit { it[Keys.CHAT_LIST_DENSITY] = density.name }
    }

    suspend fun setNavigationAppearance(appearance: NavigationAppearance) {
        context.nexagramDataStore.edit { it[Keys.NAV_APPEARANCE] = appearance.name }
    }

    suspend fun setNotificationSoundProfile(profile: NotificationSoundProfile) {
        context.nexagramDataStore.edit { it[Keys.NOTIFICATION_SOUND] = profile.name }
    }

    suspend fun setGhostModeConfig(config: GhostModeConfig, accountSlotId: Long? = null) {
        context.nexagramDataStore.edit { prefs ->
            if (accountSlotId == null) {
                prefs[Keys.GHOST_HOLD_READ_RECEIPTS] = config.holdReadReceipts
                prefs[Keys.GHOST_HOLD_PRIVATE_READS] = config.holdPrivateReadReceipts
                prefs[Keys.GHOST_HOLD_GROUP_READS] = config.holdGroupReadReceipts
                prefs[Keys.GHOST_HOLD_CHANNEL_READS] = config.holdChannelReadReceipts
                prefs[Keys.GHOST_MARK_READ_AFTER_SEND] = config.markReadAfterSend
                prefs[Keys.GHOST_SUPPRESS_TYPING] = config.suppressTypingIndicators
                prefs[Keys.GHOST_SUPPRESS_ONLINE] = config.suppressOnlinePresence
                prefs[Keys.GHOST_AUTO_ARCHIVE_DELETED] = config.autoArchiveBeforeDelete
            } else {
                val current = decodePerAccountGhostModes(prefs[Keys.PER_ACCOUNT_GHOST_MODES]).toMutableMap()
                current[accountSlotId] = config
                prefs[Keys.PER_ACCOUNT_GHOST_MODES] = encodePerAccountGhostModes(current)
            }
        }
    }

    suspend fun clearAccountGhostModeOverride(accountSlotId: Long) {
        context.nexagramDataStore.edit { prefs ->
            val current = decodePerAccountGhostModes(prefs[Keys.PER_ACCOUNT_GHOST_MODES]).toMutableMap()
            current.remove(accountSlotId)
            prefs[Keys.PER_ACCOUNT_GHOST_MODES] = encodePerAccountGhostModes(current)
        }
    }

    suspend fun setOnlineVisibility(rule: VisibilityRule) {
        context.nexagramDataStore.edit { it[Keys.ONLINE_VISIBILITY] = rule.name }
    }

    suspend fun setLastSeenVisibility(rule: VisibilityRule) {
        context.nexagramDataStore.edit { it[Keys.LAST_SEEN_VISIBILITY] = rule.name }
    }

    suspend fun setProfilePhotoVisibility(rule: VisibilityRule) {
        context.nexagramDataStore.edit { it[Keys.PROFILE_PHOTO_VISIBILITY] = rule.name }
    }

    suspend fun setForwardedLinkPrivacy(rule: VisibilityRule) {
        context.nexagramDataStore.edit { it[Keys.FORWARDED_LINK_PRIVACY] = rule.name }
    }

    suspend fun setChatPreviewsEnabled(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.CHAT_PREVIEWS_ENABLED] = enabled }
    }

    suspend fun setNotificationPrivacyMode(mode: NotificationPrivacyMode) {
        context.nexagramDataStore.edit { it[Keys.NOTIFICATION_PRIVACY] = mode.name }
    }

    suspend fun setScreenSecurityEnabled(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.SCREEN_SECURITY] = enabled }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.APP_LOCK] = enabled }
    }

    suspend fun setBackgroundSyncEnabled(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.BACKGROUND_SYNC] = enabled }
    }

    suspend fun setNonBlinkingMicIndicator(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.NON_BLINKING_MIC] = enabled }
    }

    suspend fun setMicAppearanceStyle(style: MicAppearanceStyle) {
        context.nexagramDataStore.edit { it[Keys.MIC_APPEARANCE] = style.name }
    }

    suspend fun setAutoDownloadWifiOnly(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.AUTO_DOWNLOAD_WIFI_ONLY] = enabled }
    }

    suspend fun setAutoDownloadPhotos(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.AUTO_DOWNLOAD_PHOTOS] = enabled }
    }

    suspend fun setAutoDownloadVideos(enabled: Boolean) {
        context.nexagramDataStore.edit { it[Keys.AUTO_DOWNLOAD_VIDEOS] = enabled }
    }

    suspend fun setMediaRetentionDays(days: Int) {
        context.nexagramDataStore.edit { it[Keys.MEDIA_RETENTION_DAYS] = days }
    }

    suspend fun setMaxCacheLimitMb(limitMb: Int) {
        context.nexagramDataStore.edit { it[Keys.MAX_CACHE_LIMIT_MB] = limitMb }
    }

    suspend fun resetAllPreferences() {
        context.nexagramDataStore.edit { it.clear() }
    }

    private fun decodePerAccountThemes(raw: String?): Map<Long, ThemeMode> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size != 2) return@mapNotNull null
            val slotId = parts[0].toLongOrNull() ?: return@mapNotNull null
            val mode = runCatching { ThemeMode.valueOf(parts[1]) }.getOrNull() ?: return@mapNotNull null
            slotId to mode
        }.toMap()
    }

    private fun encodePerAccountThemes(map: Map<Long, ThemeMode>): String =
        map.entries.joinToString(";") { (slotId, mode) -> "$slotId=${mode.name}" }

    private fun decodePerAccountGhostModes(raw: String?): Map<Long, GhostModeConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size != 2) return@mapNotNull null
            val slotId = parts[0].toLongOrNull() ?: return@mapNotNull null
            val bits = parts[1].split(",")
            if (bits.size < 4) return@mapNotNull null
            slotId to GhostModeConfig(
                holdReadReceipts = bits[0] == "1",
                suppressTypingIndicators = bits[1] == "1",
                suppressOnlinePresence = bits[2] == "1",
                autoArchiveBeforeDelete = bits[3] == "1",
                holdPrivateReadReceipts = bits.getOrNull(4)?.let { it == "1" } ?: true,
                holdGroupReadReceipts = bits.getOrNull(5)?.let { it == "1" } ?: true,
                holdChannelReadReceipts = bits.getOrNull(6)?.let { it == "1" } ?: true,
                markReadAfterSend = bits.getOrNull(7)?.let { it == "1" } ?: false,
            )
        }.toMap()
    }

    private fun encodePerAccountGhostModes(map: Map<Long, GhostModeConfig>): String =
        map.entries.joinToString(";") { (slotId, cfg) ->
            val flags = listOf(
                if (cfg.holdReadReceipts) "1" else "0",
                if (cfg.suppressTypingIndicators) "1" else "0",
                if (cfg.suppressOnlinePresence) "1" else "0",
                if (cfg.autoArchiveBeforeDelete) "1" else "0",
                if (cfg.holdPrivateReadReceipts) "1" else "0",
                if (cfg.holdGroupReadReceipts) "1" else "0",
                if (cfg.holdChannelReadReceipts) "1" else "0",
                if (cfg.markReadAfterSend) "1" else "0",
            ).joinToString(",")
            "$slotId=$flags"
        }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        if (this.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(this) }.getOrDefault(default)
    }
}
