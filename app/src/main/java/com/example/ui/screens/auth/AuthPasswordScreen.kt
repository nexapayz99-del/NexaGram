package com.example.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.telegram.TelegramClient
import com.example.data.telegram.TelegramClientAuthState
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalNexagramColors
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.ConnectionStateConnecting
import dev.g000sha256.tdl.dto.ConnectionStateConnectingToProxy
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.ConnectionStateUpdating
import dev.g000sha256.tdl.dto.ConnectionStateWaitingForNetwork
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthPasswordUiState(
    val authState: TelegramClientAuthState = TelegramClientAuthState.Initializing,
    val connectionLabel: String = "Connecting…",
    val passwordHint: String = "",
    val hasRecoveryEmail: Boolean = false,
    val recoveryEmailPattern: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * ViewModel backed by [TelegramClient] for Telegram two-step verification (2FA) cloud password entry.
 * Consumes [TelegramClient.authState] and [TelegramClient.isAuthRequestInFlight] and dispatches
 * official TDLib `checkAuthenticationPassword`.
 */
class AuthPasswordViewModel(
    private val telegramClient: TelegramClient,
) : ViewModel() {

    val uiState: StateFlow<AuthPasswordUiState> = combine(
        telegramClient.authState,
        telegramClient.connectionState,
        telegramClient.isAuthRequestInFlight,
    ) { authState, connectionState, submitting ->
        val errorState = authState as? TelegramClientAuthState.Error
        val waitingPassword = (authState as? TelegramClientAuthState.WaitingForPassword)
            ?: (errorState?.recoverableState as? TelegramClientAuthState.WaitingForPassword)
        AuthPasswordUiState(
            authState = authState,
            connectionLabel = formatAuthPasswordConnectionLabel(connectionState),
            passwordHint = waitingPassword?.passwordHint.orEmpty(),
            hasRecoveryEmail = waitingPassword?.hasRecoveryEmail ?: false,
            recoveryEmailPattern = waitingPassword?.recoveryEmailPattern.orEmpty(),
            isSubmitting = submitting,
            errorMessage = errorState?.friendlyMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AuthPasswordUiState(),
    )

    fun clearError() {
        telegramClient.clearAuthError()
    }

    fun submitPassword(password: String) {
        if (password.isEmpty() || telegramClient.isAuthRequestInFlight.value) return
        viewModelScope.launch {
            telegramClient.checkAuthenticationPassword(password)
        }
    }

    companion object {
        fun factory(telegramClient: TelegramClient): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AuthPasswordViewModel(telegramClient) as T
            }
    }
}

/**
 * Dedicated Telegram Two-Step Verification (2FA) password screen consuming
 * [TelegramClient.authState] and triggering TDLib's `checkAuthenticationPassword`.
 * Screen transitions are driven centrally by the main navigation graph observing [TelegramClient.authState].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthPasswordScreen(
    telegramClient: TelegramClient,
    onChangePhoneNumber: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthPasswordViewModel = viewModel(factory = AuthPasswordViewModel.factory(telegramClient)),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalNexagramColors.current

    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Clear sensitive password state from memory as soon as authentication leaves password entry
    LaunchedEffect(uiState.authState) {
        val stillOnPassword = uiState.authState is TelegramClientAuthState.WaitingForPassword ||
            (uiState.authState as? TelegramClientAuthState.Error)?.recoverableState is TelegramClientAuthState.WaitingForPassword
        if (!stillOnPassword) {
            passwordInput = ""
            passwordVisible = false
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auth_password_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_password_navigate_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.password_screen_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "TDLib · ${uiState.connectionLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AuthPasswordBrandBanner(
                    gradientStart = ext.royalGradientStart,
                    gradientEnd = ext.royalGradientEnd,
                )

                AuthPasswordStepBar()

                AnimatedVisibility(
                    visible = uiState.errorMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    uiState.errorMessage?.let { error ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_error_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }

                NexagramCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(icon = Icons.Filled.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.password_card_heading),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = stringResource(R.string.password_card_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (uiState.passwordHint.isNotBlank()) {
                            StatusPill(
                                label = stringResource(R.string.password_hint_label, uiState.passwordHint),
                                dotColor = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (uiState.hasRecoveryEmail && uiState.recoveryEmailPattern.isNotBlank()) {
                            Text(
                                text = stringResource(
                                    R.string.password_recovery_email_label,
                                    uiState.recoveryEmailPattern,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { updated ->
                                passwordInput = updated
                                viewModel.clearError()
                            },
                            label = { Text(stringResource(R.string.password_input_label)) },
                            placeholder = { Text(stringResource(R.string.password_input_placeholder)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("auth_password_toggle_visibility"),
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Filled.VisibilityOff
                                        } else {
                                            Icons.Filled.Visibility
                                        },
                                        contentDescription = stringResource(
                                            if (passwordVisible) {
                                                R.string.cd_password_hide
                                            } else {
                                                R.string.cd_password_show
                                            }
                                        ),
                                    )
                                }
                            },
                            singleLine = true,
                            enabled = !uiState.isSubmitting,
                            isError = uiState.errorMessage != null,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!uiState.isSubmitting && passwordInput.isNotEmpty()) {
                                        viewModel.submitPassword(passwordInput)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("auth_password_input"),
                        )

                        Button(
                            onClick = { viewModel.submitPassword(passwordInput) },
                            enabled = !uiState.isSubmitting && passwordInput.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_password_submit_button"),
                        ) {
                            if (uiState.isSubmitting) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.password_unlock_button))
                            }
                        }

                        TextButton(
                            onClick = {
                                passwordInput = ""
                                passwordVisible = false
                                onChangePhoneNumber()
                            },
                            enabled = !uiState.isSubmitting,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("auth_password_change_phone_button"),
                        ) {
                            Text(stringResource(R.string.password_change_phone_button))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthPasswordBrandBanner(
    gradientStart: Color,
    gradientEnd: Color,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color(0x4D94B8FF)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(gradientStart, gradientEnd)))
                .drawBehind {
                    drawCircle(
                        color = Color(0x1EFFFFFF),
                        radius = size.height * 0.95f,
                        center = Offset(size.width * 0.92f, size.height * 0.15f),
                    )
                }
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_nexagram_logo),
                contentDescription = stringResource(R.string.cd_nexagram_emblem),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.password_banner_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.password_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFDCE6FA),
                )
            }
        }
    }
}

@Composable
private fun AuthPasswordStepBar() {
    val steps = listOf("Phone", "OTP Code", "Security")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.forEachIndexed { index, label ->
            val isCompleted = index < 2
            val isActive = index == 2
            Surface(
                shape = RoundedCornerShape(50),
                color = when {
                    isActive -> MaterialTheme.colorScheme.primary
                    isCompleted -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    1.dp,
                    if (isActive) MaterialTheme.colorScheme.primary else LocalNexagramColors.current.silverHairline,
                ),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = "${index + 1}. $label",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            isActive -> MaterialTheme.colorScheme.onPrimary
                            isCompleted -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun formatAuthPasswordConnectionLabel(state: ConnectionState?): String = when (state) {
    is ConnectionStateWaitingForNetwork -> "Waiting for network"
    is ConnectionStateConnectingToProxy -> "Connecting via proxy…"
    is ConnectionStateConnecting -> "Connecting…"
    is ConnectionStateUpdating -> "Updating…"
    is ConnectionStateReady -> "Connected"
    null -> "Initializing…"
}
