package com.example

import com.example.data.preferences.NexagramPreferences
import com.example.data.preferences.NotificationPrivacyMode
import com.example.data.preferences.VisibilityRule
import com.example.data.repository.formatByteSize
import com.example.data.telegram.TdLibCredentials
import com.example.data.telegram.TelegramFileTransfer
import com.example.data.telegram.TelegramMediaKind
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexagramCoreUnitTest {

    @Test
    fun `non blinking mic indicator defaults strictly to false`() {
        val defaults = NexagramPreferences()
        assertFalse(defaults.nonBlinkingMicIndicator)
    }

    @Test
    fun `privacy score increases as protections are hardened`() {
        val relaxed = NexagramPreferences(
            onlineVisibility = VisibilityRule.EVERYBODY,
            lastSeenVisibility = VisibilityRule.EVERYBODY,
            profilePhotoVisibility = VisibilityRule.EVERYBODY,
            forwardedLinkPrivacy = VisibilityRule.EVERYBODY,
            notificationPrivacyMode = NotificationPrivacyMode.FULL,
            screenSecurityEnabled = false,
            appLockEnabled = false,
            chatPreviewsEnabled = false,
        )
        val hardened = NexagramPreferences(
            onlineVisibility = VisibilityRule.NOBODY,
            lastSeenVisibility = VisibilityRule.NOBODY,
            profilePhotoVisibility = VisibilityRule.NOBODY,
            forwardedLinkPrivacy = VisibilityRule.NOBODY,
            notificationPrivacyMode = NotificationPrivacyMode.HIDDEN,
            screenSecurityEnabled = true,
            appLockEnabled = true,
            chatPreviewsEnabled = true,
        )
        assertTrue(hardened.computePrivacyScore() > relaxed.computePrivacyScore())
        assertEquals(100, hardened.computePrivacyScore())
    }

    @Test
    fun `per account theme override takes precedence over global theme`() {
        val prefs = NexagramPreferences(
            themeMode = ThemeMode.LIGHT,
            perAccountThemeOverrides = mapOf(2L to ThemeMode.AMOLED),
        )
        assertEquals(ThemeMode.LIGHT, prefs.effectiveThemeMode(1L))
        assertEquals(ThemeMode.AMOLED, prefs.effectiveThemeMode(2L))
        assertEquals(ThemeMode.LIGHT, prefs.effectiveThemeMode(null))
    }

    @Test
    fun `tdlib credentials validation rejects placeholders and accepts valid format`() {
        val placeholder = TdLibCredentials(apiId = 0, apiHash = "YOUR_TELEGRAM_API_HASH")
        assertFalse(placeholder.isValid)

        val shortHash = TdLibCredentials(apiId = 123456, apiHash = "abc123")
        assertFalse(shortHash.isValid)

        val valid = TdLibCredentials(
            apiId = 12345678,
            apiHash = "0123456789abcdef0123456789abcdef",
        )
        assertTrue(valid.isValid)
    }

    @Test
    fun `file transfer progress fraction handles zero expected size and bounds`() {
        val unknown = TelegramFileTransfer(
            fileId = 1,
            label = "doc.pdf",
            mediaKind = TelegramMediaKind.DOCUMENT,
            expectedSize = 0L,
            downloadedSize = 0L,
            isDownloadingActive = true,
            isCompleted = false,
            localPath = null,
        )
        assertEquals(0f, unknown.progressFraction, 0.001f)

        val half = unknown.copy(expectedSize = 1000L, downloadedSize = 500L)
        assertEquals(0.5f, half.progressFraction, 0.001f)

        val overflow = unknown.copy(expectedSize = 1000L, downloadedSize = 1500L)
        assertEquals(1.0f, overflow.progressFraction, 0.001f)
    }

    @Test
    fun `formatByteSize renders bytes kilobytes and megabytes accurately`() {
        assertEquals("512 B", formatByteSize(512L))
        assertEquals("2.0 KB", formatByteSize(2048L))
        assertEquals("1.50 MB", formatByteSize((1.5 * 1024 * 1024).toLong()))
    }
}
