package com.example.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.TelegramAccountEntity
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TelegramActionResult
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramConnectionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TelegramAuthUiState(
    val authState: TelegramAuthState = TelegramAuthState.Initializing,
    val connectionStatus: TelegramConnectionStatus = TelegramConnectionStatus.OFFLINE,
    val savedSignedInAccounts: List<TelegramAccountEntity> = emptyList(),
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val isExpiredCodeError: Boolean = false,
    val infoMessage: String? = null,
)

class TelegramAuthViewModel(
    private val tdLibEngine: TdLibEngine,
) : ViewModel() {

    private val isSubmitting = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val isExpiredCodeError = MutableStateFlow(false)
    private val infoMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TelegramAuthUiState> = combine(
        tdLibEngine.authState,
        tdLibEngine.connectionStatus,
        tdLibEngine.accountsFlow,
        isSubmitting,
        errorMessage,
        isExpiredCodeError,
        infoMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val accounts = values[2] as List<TelegramAccountEntity>
        TelegramAuthUiState(
            authState = values[0] as TelegramAuthState,
            connectionStatus = values[1] as TelegramConnectionStatus,
            savedSignedInAccounts = accounts.filter { it.isSignedIn },
            isSubmitting = values[3] as Boolean,
            errorMessage = values[4] as String?,
            isExpiredCodeError = values[5] as Boolean,
            infoMessage = values[6] as String?,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TelegramAuthUiState(),
    )

    fun clearFeedback() {
        errorMessage.value = null
        isExpiredCodeError.value = false
        infoMessage.value = null
    }

    fun submitPhoneNumber(phoneNumber: String) {
        viewModelScope.launch {
            clearFeedback()
            isSubmitting.value = true
            when (val res = tdLibEngine.submitPhoneNumber(phoneNumber)) {
                is TelegramActionResult.Success -> Unit
                is TelegramActionResult.Failure -> {
                    errorMessage.value = res.friendlyMessage
                    isExpiredCodeError.value = res.isExpiredCode
                }
            }
            isSubmitting.value = false
        }
    }

    fun submitCode(code: String) {
        viewModelScope.launch {
            clearFeedback()
            isSubmitting.value = true
            when (val res = tdLibEngine.submitAuthCode(code)) {
                is TelegramActionResult.Success -> Unit
                is TelegramActionResult.Failure -> {
                    errorMessage.value = res.friendlyMessage
                    isExpiredCodeError.value = res.isExpiredCode
                }
            }
            isSubmitting.value = false
        }
    }

    fun resendCode() {
        viewModelScope.launch {
            clearFeedback()
            isSubmitting.value = true
            when (val res = tdLibEngine.resendAuthCode()) {
                is TelegramActionResult.Success -> {
                    infoMessage.value = "A fresh verification code was requested from Telegram."
                }
                is TelegramActionResult.Failure -> {
                    errorMessage.value = res.friendlyMessage
                    isExpiredCodeError.value = res.isExpiredCode
                }
            }
            isSubmitting.value = false
        }
    }

    fun submitPassword(password: String) {
        viewModelScope.launch {
            clearFeedback()
            isSubmitting.value = true
            when (val res = tdLibEngine.submitPassword(password)) {
                is TelegramActionResult.Success -> Unit
                is TelegramActionResult.Failure -> {
                    errorMessage.value = res.friendlyMessage
                }
            }
            isSubmitting.value = false
        }
    }

    fun registerUser(firstName: String, lastName: String) {
        viewModelScope.launch {
            clearFeedback()
            isSubmitting.value = true
            when (val res = tdLibEngine.registerUser(firstName, lastName)) {
                is TelegramActionResult.Success -> Unit
                is TelegramActionResult.Failure -> {
                    errorMessage.value = res.friendlyMessage
                }
            }
            isSubmitting.value = false
        }
    }

    fun resetToPhoneStep() {
        viewModelScope.launch {
            clearFeedback()
            isSubmitting.value = true
            tdLibEngine.resetToPhoneEntry()
            isSubmitting.value = false
        }
    }

    fun retryInit() {
        viewModelScope.launch {
            clearFeedback()
            tdLibEngine.retryInitialization()
        }
    }

    fun switchToExistingAccount(slotId: Long) {
        viewModelScope.launch {
            clearFeedback()
            tdLibEngine.switchToAccount(slotId)
        }
    }

    companion object {
        fun factory(tdLibEngine: TdLibEngine): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    TelegramAuthViewModel(tdLibEngine) as T
            }
    }
}
