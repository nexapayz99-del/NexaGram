package com.example

import com.example.data.preferences.NexagramPreferences
import com.example.data.preferences.NotificationPrivacyMode
import com.example.data.preferences.VisibilityRule
import com.example.data.repository.formatByteSize
import com.example.data.telegram.TdLibCredentials
import com.example.data.telegram.TelegramAuthStateMachine
import com.example.data.telegram.TelegramClient
import com.example.data.telegram.TelegramClientAuthState
import com.example.data.telegram.TelegramFileTransfer
import com.example.data.telegram.TelegramMediaKind
import com.example.navigation.NexagramRoute
import com.example.navigation.resolveAuthRoute
import com.example.ui.theme.ThemeMode
import dev.g000sha256.tdl.dto.AuthenticationCodeInfo
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSms
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun `telegram client phone normalization validates international E164 format`() {
        assertEquals("+15551234567", TelegramClient.normalizePhoneNumber(" +1 555-123-4567 "))
        assertEquals("+447911123456", TelegramClient.normalizePhoneNumber("+44 7911 123456"))
        assertNull(TelegramClient.normalizePhoneNumber("15551234567"))
        assertNull(TelegramClient.normalizePhoneNumber("+12345"))
        assertNull(TelegramClient.normalizePhoneNumber("+1555ABC4567"))
        assertNull(TelegramClient.normalizePhoneNumber("   "))
    }

    @Test
    fun `telegram client maps TDLib authorization states to navigation auth states`() {
        assertEquals(
            TelegramClientAuthState.WaitingForPhone,
            TelegramClient.mapAuthorizationState(AuthorizationStateWaitPhoneNumber()),
        )

        val codeMapped = TelegramClient.mapAuthorizationState(
            AuthorizationStateWaitCode(
                codeInfo = AuthenticationCodeInfo(
                    phoneNumber = "+15551234567",
                    type = AuthenticationCodeTypeSms(length = 6),
                    nextType = null,
                    timeout = 60,
                )
            )
        )
        assertTrue(codeMapped is TelegramClientAuthState.WaitingForCode)
        val waitingCode = codeMapped as TelegramClientAuthState.WaitingForCode
        assertEquals(6, waitingCode.codeLength)
        assertEquals(60, waitingCode.timeoutSeconds)
        assertEquals("Sent via SMS", waitingCode.deliveryDescription)
        assertTrue(waitingCode.maskedPhone.endsWith("67"))

        val passwordMapped = TelegramClient.mapAuthorizationState(
            AuthorizationStateWaitPassword(
                passwordHint = "royal-blue",
                hasRecoveryEmailAddress = true,
                hasPassportData = false,
                recoveryEmailAddressPattern = "a***@example.com",
            )
        )
        assertEquals(
            TelegramClientAuthState.WaitingForPassword(
                passwordHint = "royal-blue",
                hasRecoveryEmail = true,
                recoveryEmailPattern = "a***@example.com",
            ),
            passwordMapped,
        )

        assertEquals(
            TelegramClientAuthState.Authenticated,
            TelegramClient.mapAuthorizationState(AuthorizationStateReady()),
        )

        val errorState = TelegramClientAuthState.Error(code = 400, message = "API_ID_INVALID")
        assertEquals(400, errorState.code)
        assertEquals("API_ID_INVALID", errorState.message)
    }

    @Test
    fun `auth state machine manages full login flow StateFlow and error recovery`() {
        val machine = TelegramAuthStateMachine()
        assertEquals(TelegramClientAuthState.Initializing, machine.authState.value)

        // Step 1: TDLib asks for phone number
        machine.onTdlibState(AuthorizationStateWaitPhoneNumber())
        assertEquals(TelegramClientAuthState.WaitingForPhone, machine.authState.value)

        // Invalid phone emits Error while preserving WaitingForPhone for recovery
        machine.onError(400, "PHONE_NUMBER_INVALID")
        val phoneErr = machine.authState.value as TelegramClientAuthState.Error
        assertEquals(TelegramClientAuthState.WaitingForPhone, phoneErr.recoverableState)
        assertFalse(phoneErr.isExpiredCode)
        machine.clearError()
        assertEquals(TelegramClientAuthState.WaitingForPhone, machine.authState.value)

        // Step 2: TDLib transitions to OTP code entry
        machine.onTdlibState(
            AuthorizationStateWaitCode(
                codeInfo = AuthenticationCodeInfo(
                    phoneNumber = "+15551234567",
                    type = AuthenticationCodeTypeSms(length = 6),
                    nextType = null,
                    timeout = 45,
                )
            )
        )
        assertTrue(machine.authState.value is TelegramClientAuthState.WaitingForCode)

        // Expired OTP sets isExpiredCode=true and preserves WaitingForCode metadata
        machine.onError(400, "PHONE_CODE_EXPIRED")
        val codeErr = machine.authState.value as TelegramClientAuthState.Error
        assertTrue(codeErr.isExpiredCode)
        assertTrue(codeErr.recoverableState is TelegramClientAuthState.WaitingForCode)
        machine.clearError()
        assertTrue(machine.authState.value is TelegramClientAuthState.WaitingForCode)

        // Step 3: TDLib transitions to 2FA password, then Authenticated
        machine.onTdlibState(
            AuthorizationStateWaitPassword(
                passwordHint = "nexa-hint",
                hasRecoveryEmailAddress = false,
                hasPassportData = false,
                recoveryEmailAddressPattern = "",
            )
        )
        assertTrue(machine.authState.value is TelegramClientAuthState.WaitingForPassword)

        machine.onError(400, "PASSWORD_HASH_INVALID")
        val passErr = machine.authState.value as TelegramClientAuthState.Error
        assertTrue(passErr.recoverableState is TelegramClientAuthState.WaitingForPassword)

        machine.onTdlibState(AuthorizationStateReady())
        assertEquals(TelegramClientAuthState.Authenticated, machine.authState.value)
    }

    @Test
    fun `main navigation graph resolves correct auth route for every TelegramClientAuthState`() {
        assertEquals(NexagramRoute.AUTH, resolveAuthRoute(TelegramClientAuthState.WaitingForPhone))
        assertEquals(
            NexagramRoute.OTP_ENTRY,
            resolveAuthRoute(
                TelegramClientAuthState.WaitingForCode(
                    maskedPhone = "+1 •••• ••67",
                    codeLength = 6,
                    deliveryDescription = "Sent via SMS",
                    timeoutSeconds = 60,
                    hasNextDeliveryMethod = false,
                )
            ),
        )
        assertEquals(
            NexagramRoute.AUTH_PASSWORD,
            resolveAuthRoute(
                TelegramClientAuthState.WaitingForPassword(
                    passwordHint = "hint",
                    hasRecoveryEmail = false,
                    recoveryEmailPattern = "",
                )
            ),
        )
        assertEquals(NexagramRoute.CHATS, resolveAuthRoute(TelegramClientAuthState.Authenticated))
        assertNull(resolveAuthRoute(TelegramClientAuthState.Initializing))
        assertNull(resolveAuthRoute(TelegramClientAuthState.Error(400, "PHONE_CODE_INVALID")))
    }

    @Test
    fun `logout transitions authenticated state back to phone login route`() {
        val machine = TelegramAuthStateMachine()
        machine.onTdlibState(AuthorizationStateReady())
        assertEquals(TelegramClientAuthState.Authenticated, machine.authState.value)

        machine.onLoggedOut()
        assertEquals(TelegramClientAuthState.WaitingForPhone, machine.authState.value)
        assertEquals(NexagramRoute.AUTH, resolveAuthRoute(machine.authState.value))
    }
}
