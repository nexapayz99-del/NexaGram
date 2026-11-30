package com.example.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.telegram.TelegramAuthState
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelegramAuthScreen(
    viewModel: TelegramAuthViewModel,
    onAuthenticated: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalNexagramColors.current

    var phoneInput by rememberSaveable { mutableStateOf("+") }
    var otpInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var firstNameInput by rememberSaveable { mutableStateOf("") }
    var lastNameInput by rememberSaveable { mutableStateOf("") }

    // Clear sensitive inputs whenever auth step changes and auto-navigate once Ready
    LaunchedEffect(uiState.authState) {
        if (uiState.authState !is TelegramAuthState.WaitCode) {
            otpInput = ""
        }
        if (uiState.authState !is TelegramAuthState.WaitPassword) {
            passwordInput = ""
            passwordVisible = false
        }
        if (uiState.authState is TelegramAuthState.Ready) {
            onAuthenticated()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("auth_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Telegram Sign-In",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Official TDLib · ${uiState.connectionStatus.label}",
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
                // Branded Royal Blue Header
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color(0x4D94B8FF)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ext.royalGradientStart, ext.royalGradientEnd)
                                )
                            )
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
                                text = "NEXAGRAM × Telegram",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Direct MTProto via TDLib · Sessions encrypted locally with Android Keystore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDCE6FA),
                            )
                        }
                    }
                }

                // Error feedback banner
                uiState.errorMessage?.let { error ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_error_banner"),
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

                uiState.infoMessage?.let { info ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = info,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }

                // Main State-Driven Auth Card
                when (val state = uiState.authState) {
                    is TelegramAuthState.CredentialsMissing -> {
                        CredentialsMissingCard(onRetry = viewModel::retryInit)
                    }

                    is TelegramAuthState.Initializing,
                    is TelegramAuthState.LoggingOut -> {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = if (state is TelegramAuthState.LoggingOut) {
                                        "Signing out and wiping local session…"
                                    } else {
                                        "Connecting to Telegram MTProto network…"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Initializing encrypted TDLib storage for this account slot.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    is TelegramAuthState.WaitPhoneNumber -> {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(icon = Icons.Filled.Phone, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Phone Number", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = "Enter your Telegram number with country code.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { value ->
                                        phoneInput = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                                        viewModel.clearFeedback()
                                    },
                                    label = { Text("International phone number") },
                                    placeholder = { Text("+1 555 123 4567") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Phone,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!uiState.isSubmitting) {
                                                viewModel.submitPhoneNumber(phoneInput)
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_phone_input"),
                                )

                                Button(
                                    onClick = { viewModel.submitPhoneNumber(phoneInput) },
                                    enabled = !uiState.isSubmitting && phoneInput.length >= 7,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("auth_phone_submit_button"),
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Text("Request Telegram Verification Code")
                                    }
                                }
                            }
                        }
                    }

                    is TelegramAuthState.WaitCode -> {
                        var remainingSec by remember(state) { mutableIntStateOf(state.timeoutSeconds.coerceAtLeast(0)) }
                        LaunchedEffect(state) {
                            while (remainingSec > 0) {
                                delay(1_000L)
                                remainingSec -= 1
                            }
                        }

                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(icon = Icons.Filled.Sms, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Verification Code", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = "${state.deliveryDescription} · ${state.maskedPhone}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = otpInput,
                                    onValueChange = { value ->
                                        val digits = value.filter { it.isDigit() }
                                        if (digits.length <= state.codeLength.coerceAtLeast(6)) {
                                            otpInput = digits
                                            viewModel.clearFeedback()
                                        }
                                    },
                                    label = { Text("${state.codeLength}-digit OTP code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!uiState.isSubmitting && otpInput.isNotBlank()) {
                                                viewModel.submitCode(otpInput)
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_otp_input"),
                                )

                                Button(
                                    onClick = { viewModel.submitCode(otpInput) },
                                    enabled = !uiState.isSubmitting && otpInput.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("auth_otp_submit_button"),
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Text("Verify Code")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = {
                                            otpInput = ""
                                            viewModel.resetToPhoneStep()
                                        },
                                        enabled = !uiState.isSubmitting,
                                        modifier = Modifier.testTag("auth_change_phone_button"),
                                    ) {
                                        Text("Change Number")
                                    }

                                    TextButton(
                                        onClick = {
                                            otpInput = ""
                                            viewModel.resendCode()
                                        },
                                        enabled = !uiState.isSubmitting && (remainingSec == 0 || uiState.isExpiredCodeError),
                                        modifier = Modifier.testTag("auth_resend_code_button"),
                                    ) {
                                        Text(
                                            if (remainingSec > 0 && !uiState.isExpiredCodeError) {
                                                "Resend in ${remainingSec}s"
                                            } else {
                                                "Resend Code"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is TelegramAuthState.WaitPassword -> {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(icon = Icons.Filled.Lock, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Two-Step Verification", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = "Enter your Telegram cloud password to unlock this session.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (state.passwordHint.isNotBlank()) {
                                    StatusPill(
                                        label = "Password hint: ${state.passwordHint}",
                                        dotColor = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                if (state.hasRecoveryEmail && state.recoveryEmailPattern.isNotBlank()) {
                                    Text(
                                        text = "Recovery email configured: ${state.recoveryEmailPattern}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = {
                                        passwordInput = it
                                        viewModel.clearFeedback()
                                    },
                                    label = { Text("2FA cloud password") },
                                    singleLine = true,
                                    visualTransformation = if (passwordVisible) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                            )
                                        }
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
                                        .testTag("auth_password_input"),
                                )

                                Button(
                                    onClick = { viewModel.submitPassword(passwordInput) },
                                    enabled = !uiState.isSubmitting && passwordInput.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("auth_password_submit_button"),
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Text("Unlock Telegram Account")
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        passwordInput = ""
                                        viewModel.resetToPhoneStep()
                                    },
                                    enabled = !uiState.isSubmitting,
                                ) {
                                    Text("Use Different Phone Number")
                                }
                            }
                        }
                    }

                    is TelegramAuthState.WaitRegistration -> {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(icon = Icons.Filled.Person, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Complete Registration", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = "This number is new to Telegram. Enter your display name.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = firstNameInput,
                                    onValueChange = { firstNameInput = it },
                                    label = { Text("First name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = lastNameInput,
                                    onValueChange = { lastNameInput = it },
                                    label = { Text("Last name (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = { viewModel.registerUser(firstNameInput, lastNameInput) },
                                    enabled = !uiState.isSubmitting && firstNameInput.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                ) {
                                    Text("Finish Sign-Up")
                                }
                            }
                        }
                    }

                    is TelegramAuthState.Error -> {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text("Engine Error (${state.code})", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = viewModel::retryInit,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Retry TDLib Connection")
                                }
                            }
                        }
                    }

                    is TelegramAuthState.Closed -> {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text("Session Closed", style = MaterialTheme.typography.titleLarge)
                                Button(
                                    onClick = viewModel::retryInit,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Start New Session")
                                }
                            }
                        }
                    }

                    is TelegramAuthState.Ready -> {
                        NexagramCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator()
                                Text("Authenticated · Opening Chats…", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }

                // If user already has other signed-in accounts, allow returning immediately
                if (uiState.savedSignedInAccounts.isNotEmpty() && uiState.authState !is TelegramAuthState.Ready) {
                    NexagramCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Switch Back to Signed-In Account", style = MaterialTheme.typography.titleSmall)
                            uiState.savedSignedInAccounts.forEach { account ->
                                OutlinedButton(
                                    onClick = { viewModel.switchToExistingAccount(account.slotId) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "${account.displayName.ifBlank { "Account" }} (${account.maskedPhone})",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CredentialsMissingCard(
    onRetry: () -> Unit,
) {
    NexagramCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = Icons.Filled.Key, contentDescription = null)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Telegram API Credentials Needed", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Official TDLib is ready · Supply your my.telegram.org keys.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "NEXAGRAM connects directly to Telegram via official TDLib and never hardcodes API credentials or simulates login.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("1. Open my.telegram.org → API development tools.", style = MaterialTheme.typography.bodySmall)
                    Text("2. Copy your numeric api_id and 32-char api_hash.", style = MaterialTheme.typography.bodySmall)
                    Text("3. Add them in the AI Studio Secrets panel as:", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "TELEGRAM_API_ID\nTELEGRAM_API_HASH",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("4. Rebuild the app so Secrets Gradle Plugin injects them into BuildConfig.", style = MaterialTheme.typography.bodySmall)
                }
            }

            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_recheck_credentials_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Re-check BuildConfig Credentials")
            }
        }
    }
}
