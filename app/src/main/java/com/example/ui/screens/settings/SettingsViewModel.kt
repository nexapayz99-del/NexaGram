package com.example.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.TelegramAccountEntity
import com.example.data.preferences.ChatBackgroundPreset
import com.example.data.preferences.ChatBubbleStyle
import com.example.data.preferences.ChatListDensity
import com.example.data.preferences.NavigationAppearance
import com.example.data.preferences.NexagramPreferences
import com.example.data.preferences.NotificationSoundProfile
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.LocalStorageInspector
import com.example.data.repository.LocalStorageSnapshot
import com.example.data.repository.VaultRepository
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TdLibGateway
import com.example.data.telegram.TdLibReadinessSnapshot
import com.example.data.telegram.TelegramActionResult
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramUserSummary
import com.example.ui.theme.FontProfile
import com.example.ui.theme.FontSizeScale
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
    val activeSlotId: Long? = null,
    val currentUser: TelegramUserSummary? = null,
    val authState: TelegramAuthState = TelegramAuthState.Initializing,
    val accounts: List<TelegramAccountEntity> = emptyList(),
    val isClearingCache: Boolean = false,
)

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val storageInspector: LocalStorageInspector,
    private val tdLibGateway: TdLibGateway,
    private val tdLibEngine: TdLibEngine,
    private val vaultRepository: VaultRepository,
) : ViewModel() {

    private val storageState = MutableStateFlow(LocalStorageSnapshot())
    private val isClearingCache = MutableStateFlow(false)

    private data class AccountSlice(
        val activeSlotId: Long?,
        val currentUser: TelegramUserSummary?,
        val authState: TelegramAuthState,
        val accounts: List<TelegramAccountEntity>,
    )

    private val accountSlice = combine(
        tdLibEngine.activeSlotIdFlow,
        tdLibEngine.currentUser,
        tdLibEngine.authState,
        tdLibEngine.accountsFlow,
    ) { slotId, user, auth, accounts ->
        AccountSlice(slotId, user, auth, accounts)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferencesFlow,
        storageState,
        tdLibGateway.readiness,
        accountSlice,
        isClearingCache,
    ) { prefs, storage, readiness, acct, clearing ->
        SettingsUiState(
            preferences = prefs,
            storage = storage,
            readiness = readiness,
            activeSlotId = acct.activeSlotId,
            currentUser = acct.currentUser,
            authState = acct.authState,
            accounts = acct.accounts,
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

    fun logOutActiveAccount(onComplete: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = tdLibEngine.logOutActiveAccount()) {
                is TelegramActionResult.Success -> {
                    refreshStorage()
                    onComplete("Signed out and erased local session files.")
                }
                is TelegramActionResult.Failure -> onComplete(res.friendlyMessage)
            }
        }
    }

    fun deleteAllLocalData(onComplete: () -> Unit) {
        viewModelScope.launch {
            isClearingCache.value = true
            tdLibEngine.wipeAllLocalSessions()
            vaultRepository.clearAll()
            preferencesRepository.resetAllPreferences()
            storageState.value = storageInspector.clearCache()
            isClearingCache.value = false
            onComplete()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setAccountThemeOverride(slotId: Long, mode: ThemeMode?) {
        viewModelScope.launch { preferencesRepository.setAccountThemeOverride(slotId, mode) }
    }

    fun setFontProfile(profile: FontProfile) {
        viewModelScope.launch { preferencesRepository.setFontProfile(profile) }
    }

    fun setFontSizeScale(scale: FontSizeScale) {
        viewModelScope.launch { preferencesRepository.setFontSizeScale(scale) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseDynamicColor(enabled) }
    }

    fun setChatBubbleStyle(style: ChatBubbleStyle) {
        viewModelScope.launch { preferencesRepository.setChatBubbleStyle(style) }
    }

    fun setChatBackgroundPreset(preset: ChatBackgroundPreset) {
        viewModelScope.launch { preferencesRepository.setChatBackgroundPreset(preset) }
    }

    fun setChatListDensity(density: ChatListDensity) {
        viewModelScope.launch { preferencesRepository.setChatListDensity(density) }
    }

    fun setNavigationAppearance(appearance: NavigationAppearance) {
        viewModelScope.launch { preferencesRepository.setNavigationAppearance(appearance) }
    }

    fun setNotificationSoundProfile(profile: NotificationSoundProfile) {
        viewModelScope.launch { preferencesRepository.setNotificationSoundProfile(profile) }
    }

    fun setAutoDownloadWifiOnly(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoDownloadWifiOnly(enabled) }
    }

    fun setAutoDownloadPhotos(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoDownloadPhotos(enabled) }
    }

    fun setAutoDownloadVideos(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoDownloadVideos(enabled) }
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
            tdLibEngine: TdLibEngine,
            vaultRepository: VaultRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(
                    preferencesRepository,
                    storageInspector,
                    tdLibGateway,
                    tdLibEngine,
                    vaultRepository,
                ) as T
        }
    }
}
