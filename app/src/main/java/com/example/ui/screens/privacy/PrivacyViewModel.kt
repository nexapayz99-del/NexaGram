package com.example.ui.screens.privacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.MicAppearanceStyle
import com.example.data.preferences.NexagramPreferences
import com.example.data.preferences.NotificationPrivacyMode
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.VisibilityRule
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PrivacyViewModel(
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val preferences: StateFlow<NexagramPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = NexagramPreferences(),
        )

    fun setOnlineVisibility(rule: VisibilityRule) {
        viewModelScope.launch { preferencesRepository.setOnlineVisibility(rule) }
    }

    fun setLastSeenVisibility(rule: VisibilityRule) {
        viewModelScope.launch { preferencesRepository.setLastSeenVisibility(rule) }
    }

    fun setProfilePhotoVisibility(rule: VisibilityRule) {
        viewModelScope.launch { preferencesRepository.setProfilePhotoVisibility(rule) }
    }

    fun setForwardedLinkPrivacy(rule: VisibilityRule) {
        viewModelScope.launch { preferencesRepository.setForwardedLinkPrivacy(rule) }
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

    fun setNonBlinkingMicIndicator(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNonBlinkingMicIndicator(enabled) }
    }

    fun setMicAppearanceStyle(style: MicAppearanceStyle) {
        viewModelScope.launch { preferencesRepository.setMicAppearanceStyle(style) }
    }

    companion object {
        fun factory(preferencesRepository: PreferencesRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PrivacyViewModel(preferencesRepository) as T
            }
    }
}
