package com.example.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.ChatBubbleStyle
import com.example.data.preferences.NexagramPreferences
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.LocalStorageInspector
import com.example.data.repository.LocalStorageSnapshot
import com.example.data.telegram.TdLibGateway
import com.example.data.telegram.TdLibReadinessSnapshot
import com.example.ui.theme.FontProfile
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: NexagramPreferences = NexagramPreferences(),
    val storage: LocalStorageSnapshot = LocalStorageSnapshot(),
    val readiness: TdLibReadinessSnapshot,
    val isClearingCache: Boolean = false,
)

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val storageInspector: LocalStorageInspector,
    private val tdLibGateway: TdLibGateway,
) : ViewModel() {

    private val storageState = MutableStateFlow(LocalStorageSnapshot())
    private val isClearingCache = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferencesFlow,
        storageState,
        tdLibGateway.readiness,
        isClearingCache,
    ) { prefs, storage, readiness, clearing ->
        SettingsUiState(
            preferences = prefs,
            storage = storage,
            readiness = readiness,
            isClearingCache = clearing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(readiness = tdLibGateway.readiness.value),
    )

    init {
        refreshStorage()
    }

    fun refreshStorage() {
        viewModelScope.launch {
            storageState.value = storageInspector.inspect()
        }
    }

    fun clearCache(onCleared: () -> Unit) {
        viewModelScope.launch {
            isClearingCache.value = true
            storageState.value = storageInspector.clearCache()
            isClearingCache.value = false
            onCleared()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setFontProfile(profile: FontProfile) {
        viewModelScope.launch { preferencesRepository.setFontProfile(profile) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseDynamicColor(enabled) }
    }

    fun setChatBubbleStyle(style: ChatBubbleStyle) {
        viewModelScope.launch { preferencesRepository.setChatBubbleStyle(style) }
    }

    fun setAutoDownloadWifiOnly(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoDownloadWifiOnly(enabled) }
    }

    fun setMediaRetentionDays(days: Int) {
        viewModelScope.launch { preferencesRepository.setMediaRetentionDays(days) }
    }

    fun setMaxCacheLimitMb(limitMb: Int) {
        viewModelScope.launch { preferencesRepository.setMaxCacheLimitMb(limitMb) }
    }

    companion object {
        fun factory(
            preferencesRepository: PreferencesRepository,
            storageInspector: LocalStorageInspector,
            tdLibGateway: TdLibGateway,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(preferencesRepository, storageInspector, tdLibGateway) as T
        }
    }
}
