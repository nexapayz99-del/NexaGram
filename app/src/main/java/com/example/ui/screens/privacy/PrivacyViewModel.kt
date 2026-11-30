package com.example.ui.screens.privacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.MicAppearanceStyle
import com.example.data.preferences.NexagramPreferences
import com.example.data.preferences.NotificationPrivacyMode
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.VisibilityRule
import com.example.data.telegram.OfficialPrivacySetting
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TelegramActionResult
import com.example.data.telegram.TelegramAuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PrivacyUiState(
    val preferences: NexagramPreferences = NexagramPreferences(),
    val isTelegramConnected: Boolean = false,
    val lastSyncFeedback: String? = null,
)

class PrivacyViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val tdLibEngine: TdLibEngine,
) : ViewModel() {

    private val lastSyncFeedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<PrivacyUiState> = combine(
        preferencesRepository.preferencesFlow,
        tdLibEngine.authState,
        lastSyncFeedback,
    ) { prefs, authState, feedback ->
        PrivacyUiState(
            preferences = prefs,
            isTelegramConnected = authState is TelegramAuthState.Ready,
            lastSyncFeedback = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PrivacyUiState(),
    )

    fun consumeSyncFeedback() {
        lastSyncFeedback.value = null
    }

    fun setOnlineVisibility(rule: VisibilityRule) {
        viewModelScope.launch {
            preferencesRepository.setOnlineVisibility(rule)
            syncRule(OfficialPrivacySetting.ONLINE_AND_LAST_SEEN, rule, "Online & Last Seen")
        }
    }

    fun setLastSeenVisibility(rule: VisibilityRule) {
        viewModelScope.launch {
            preferencesRepository.setLastSeenVisibility(rule)
            syncRule(OfficialPrivacySetting.ONLINE_AND_LAST_SEEN, rule, "Last Seen")
        }
    }

    fun setProfilePhotoVisibility(rule: VisibilityRule) {
        viewModelScope.launch {
            preferencesRepository.setProfilePhotoVisibility(rule)
            syncRule(OfficialPrivacySetting.PROFILE_PHOTO, rule, "Profile Photo")
        }
    }

    fun setForwardedLinkPrivacy(rule: VisibilityRule) {
        viewModelScope.launch {
            preferencesRepository.setForwardedLinkPrivacy(rule)
            syncRule(OfficialPrivacySetting.FORWARDED_LINKS, rule, "Forwarded Links")
        }
    }

    private suspend fun syncRule(setting: OfficialPrivacySetting, rule: VisibilityRule, label: String) {
        val connected = tdLibEngine.authState.value is TelegramAuthState.Ready
        when (val res = tdLibEngine.syncOfficialPrivacyRule(setting, rule)) {
            is TelegramActionResult.Success -> {
                lastSyncFeedback.value = if (connected) {
                    "$label synced with Telegram (${rule.label})."
                } else {
                    "$label saved locally (will apply on Telegram sign-in)."
                }
            }
            is TelegramActionResult.Failure -> {
                lastSyncFeedback.value = "Saved locally; Telegram sync note: ${res.friendlyMessage}"
            }
        }
    }

    fun setChatPreviewsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setChatPreviewsEnabled(enabled) }
    }

    fun setNotificationPrivacyMode(mode: NotificationPrivacyMode) {
        viewModelScope.launch { preferencesRepository.setNotificationPrivacyMode(mode) }
    }

    fun setScreenSecurityEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setScreenSecurityEnabled(enabled) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAppLockEnabled(enabled) }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBackgroundSyncEnabled(enabled) }
    }

    fun setNonBlinkingMicIndicator(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNonBlinkingMicIndicator(enabled) }
    }

    fun setMicAppearanceStyle(style: MicAppearanceStyle) {
        viewModelScope.launch { preferencesRepository.setMicAppearanceStyle(style) }
    }

    companion object {
        fun factory(
            preferencesRepository: PreferencesRepository,
            tdLibEngine: TdLibEngine,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                PrivacyViewModel(preferencesRepository, tdLibEngine) as T
        }
    }
}
