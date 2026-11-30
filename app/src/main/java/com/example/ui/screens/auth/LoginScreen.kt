package com.example.ui.screens.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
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

private val QuickCountryPrefixes = listOf(
    "+1" to "US/CA",
    "+44" to "UK",
    "+91" to "IN",
    "+49" to "DE",
    "+61" to "AU",
    "+81" to "JP",
    "+971" to "UAE",
)

private fun authStepIndex(state: TelegramAuthState): Int = when (state) {
    is TelegramAuthState.WaitPhoneNumber -> 0
    is TelegramAuthState.WaitCode -> 1
    is TelegramAuthState.WaitPassword,
    is TelegramAuthState.WaitRegistration -> 2
    is TelegramAuthState.Ready -> 3
    else -> -1
}

/**
 * Primary Telegram TDLib LoginScreen with animated Phone Number -> OTP -> 2FA transitions.
 * Integrates directly with [TelegramAuthViewModel] and [com.example.data.telegram.TdLibEngine]
 * to trigger real MTProto authentication via official TDLib RPCs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: TelegramAuthViewModel,
    onAuthenticated: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToOtp: () -> Unit = {},
    onNavigateToPassword: () -> Unit = {},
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

    // Clear sensitive inputs whenever auth step changes (routing is owned centrally by NexagramNavigation)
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
                        modifier = Modifier.testTag("login_back_button"),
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
                            text = "Telegram Login",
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
                LoginBrandHero(ext = ext)

                // Animated Step Progress Indicator (Phone -> OTP -> 2FA)
                val stepIndex = authStepIndex(uiState.authState)
                AnimatedVisibility(visible = stepIndex >= 0) {
                    LoginStepIndicator(currentStep = stepIndex)
                }

                // Error feedback banner
                AnimatedVisibility(visible = uiState.errorMessage != null) {
                    uiState.errorMessage?.let { error ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_error_banner"),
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

                AnimatedVisibility(visible = uiState.infoMessage != null) {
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
                }

                // Smooth spring transition between Phone Entry, OTP Verification, 2FA Password, and Status states
                AnimatedContent(
                    targetState = uiState.authState,
                    transitionSpec = {
                        val forward = authStepIndex(targetState) >= authStepIndex(initialState)
                        val slideIn = slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            initialOffsetX = { width -> if (forward) width / 3 else -width / 3 },
                        ) + fadeIn()
                        val slideOut = slideOutHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            targetOffsetX = { width -> if (forward) -width / 3 else width / 3 },
                        ) + fadeOut()
                        slideIn togetherWith slideOut
                    },
                    label = "login_step_transition",
                ) { state ->
                    when (state) {
                        is TelegramAuthState.CredentialsMissing -> {
                            CredentialsMissingCard(onRetry = viewModel::retryInit)
                        }

                        is TelegramAuthState.Initializing,
                        is TelegramAuthState.LoggingOut -> {
                            AuthLoadingCard(isLoggingOut = state is TelegramAuthState.LoggingOut)
                        }

                        is TelegramAuthState.WaitPhoneNumber -> {
                            PhoneNumberStepCard(
                                phoneInput = phoneInput,
                                isSubmitting = uiState.isSubmitting,
                                onPhoneChange = { updated ->
                                    phoneInput = updated
                                    viewModel.clearFeedback()
                                },
                                onSubmit = { viewModel.submitPhoneNumber(phoneInput) },
                            )
                        }

                        is TelegramAuthState.WaitCode -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(
                                    onClick = onNavigateToOtp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("login_open_otp_screen_button"),
                                ) {
                                    Text("Open Dedicated 6-Digit OTP Screen")
                                }
                                OtpEntryStepCard(
                                    state = state,
                                    otpInput = otpInput,
                                    isSubmitting = uiState.isSubmitting,
                                    isExpiredCodeError = uiState.isExpiredCodeError,
                                    onOtpChange = { digits ->
                                        otpInput = digits
                                        viewModel.clearFeedback()
                                        val expectedLen = state.codeLength.coerceIn(4, 8)
                                        if (digits.length == expectedLen && !uiState.isSubmitting) {
                                            viewModel.submitCode(digits)
                                        }
                                    },
                                    onSubmit = { viewModel.submitCode(otpInput) },
                                    onResendCode = {
                                        otpInput = ""
                                        viewModel.resendCode()
                                    },
                                    onChangePhone = {
                                        otpInput = ""
                                        viewModel.resetToPhoneStep()
                                    },
                                )
                            }
                        }

                        is TelegramAuthState.WaitPassword -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(
                                    onClick = onNavigateToPassword,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("login_open_password_screen_button"),
                                ) {
                                    Text("Open Dedicated 2FA Password Screen")
                                }
                                PasswordStepCard(
                                    state = state,
                                    passwordInput = passwordInput,
                                    passwordVisible = passwordVisible,
                                    isSubmitting = uiState.isSubmitting,
                                    onPasswordChange = {
                                        passwordInput = it
                                        viewModel.clearFeedback()
                                    },
                                    onToggleVisibility = { passwordVisible = !passwordVisible },
                                    onSubmit = { viewModel.submitPassword(passwordInput) },
                                    onChangePhone = {
                                        passwordInput = ""
                                        viewModel.resetToPhoneStep()
                                    },
                                )
                            }
                        }

                        is TelegramAuthState.WaitRegistration -> {
                            RegistrationStepCard(
                                firstName = firstNameInput,
                                lastName = lastNameInput,
                                isSubmitting = uiState.isSubmitting,
                                onFirstNameChange = { firstNameInput = it },
                                onLastNameChange = { lastNameInput = it },
                                onSubmit = { viewModel.registerUser(firstNameInput, lastNameInput) },
                            )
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
                }

                // Multi-account return shortcut if user already has signed-in accounts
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
                                    Text("${account.displayName.ifBlank { "Account" }} (${account.maskedPhone})")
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
private fun LoginBrandHero(ext: com.example.ui.theme.NexagramExtendedColors) {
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
}

@Composable
private fun LoginStepIndicator(currentStep: Int) {
    val steps = listOf("Phone", "OTP Code", "Security")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.forEachIndexed { index, label ->
            val isCompleted = currentStep > index
            val isActive = currentStep == index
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

@Composable
private fun PhoneNumberStepCard(
    phoneInput: String,
    isSubmitting: Boolean,
    onPhoneChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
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
                        text = "Enter your Telegram number with international country code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Quick country code presets
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QuickCountryPrefixes, key = { it.first }) { (code, region) ->
                    val selected = phoneInput.startsWith(code)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val stripped = phoneInput.trimStart('+').trimStart()
                            val rest = QuickCountryPrefixes
                                .firstOrNull { phoneInput.startsWith(it.first) }
                                ?.let { phoneInput.removePrefix(it.first).trimStart() }
                                ?: stripped
                            onPhoneChange("$code $rest".trimEnd())
                        },
                        label = { Text("$region $code", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = phoneInput,
                onValueChange = { value ->
                    val filtered = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                    onPhoneChange(if (filtered.isEmpty()) "+" else filtered)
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
                        if (!isSubmitting && phoneInput.length >= 7) onSubmit()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_phone_input"),
            )

            Button(
                onClick = onSubmit,
                enabled = !isSubmitting && phoneInput.filter { it.isDigit() }.length >= 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("login_phone_submit_button"),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text("Send Verification Code")
                }
            }
        }
    }
}

@Composable
private fun OtpEntryStepCard(
    state: TelegramAuthState.WaitCode,
    otpInput: String,
    isSubmitting: Boolean,
    isExpiredCodeError: Boolean,
    onOtpChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onResendCode: () -> Unit,
    onChangePhone: () -> Unit,
) {
    val codeLength = state.codeLength.coerceIn(4, 8)
    val focusRequester = remember { FocusRequester() }
    var remainingSec by remember(state) { mutableIntStateOf(state.timeoutSeconds.coerceAtLeast(0)) }

    LaunchedEffect(state) {
        runCatching { focusRequester.requestFocus() }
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = Icons.Filled.Sms, contentDescription = null)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Enter OTP Code", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${state.deliveryDescription} · ${state.maskedPhone}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Segmented Monospace OTP Digit Cells backed by a single accessible BasicTextField
            BasicTextField(
                value = otpInput,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(codeLength)
                    onOtpChange(digits)
                },
                enabled = !isSubmitting,
                singleLine = true,
                cursorBrush = SolidColor(Color.Transparent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (!isSubmitting && otpInput.isNotBlank()) onSubmit()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("login_otp_input"),
                decorationBox = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        repeat(codeLength) { index ->
                            val char = otpInput.getOrNull(index)?.toString().orEmpty()
                            val isFocusedCell = index == otpInput.length.coerceAtMost(codeLength - 1) &&
                                otpInput.length < codeLength
                            val borderColor = when {
                                isFocusedCell -> MaterialTheme.colorScheme.primary
                                char.isNotEmpty() -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                else -> LocalNexagramColors.current.silverHairline
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (char.isNotEmpty()) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                    )
                                    .border(
                                        width = if (isFocusedCell) 2.dp else 1.dp,
                                        color = borderColor,
                                        shape = RoundedCornerShape(14.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = char.ifEmpty { "•" },
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (char.isNotEmpty()) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    },
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                },
            )

            Button(
                onClick = onSubmit,
                enabled = !isSubmitting && otpInput.length >= 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("login_otp_submit_button"),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text("Verify OTP Code")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onChangePhone,
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("login_change_phone_button"),
                ) {
                    Text("Change Number")
                }

                TextButton(
                    onClick = onResendCode,
                    enabled = !isSubmitting && (remainingSec == 0 || isExpiredCodeError),
                    modifier = Modifier.testTag("login_resend_code_button"),
                ) {
                    Text(
                        if (remainingSec > 0 && !isExpiredCodeError) {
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

@Composable
private fun PasswordStepCard(
    state: TelegramAuthState.WaitPassword,
    passwordInput: String,
    passwordVisible: Boolean,
    isSubmitting: Boolean,
    onPasswordChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onChangePhone: () -> Unit,
) {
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
                onValueChange = onPasswordChange,
                label = { Text("2FA cloud password") },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = onToggleVisibility) {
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
                        if (!isSubmitting && passwordInput.isNotEmpty()) onSubmit()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password_input"),
            )

            Button(
                onClick = onSubmit,
                enabled = !isSubmitting && passwordInput.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("login_password_submit_button"),
            ) {
                if (isSubmitting) {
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
                onClick = onChangePhone,
                enabled = !isSubmitting,
            ) {
                Text("Use Different Phone Number")
            }
        }
    }
}

@Composable
private fun RegistrationStepCard(
    firstName: String,
    lastName: String,
    isSubmitting: Boolean,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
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
                value = firstName,
                onValueChange = onFirstNameChange,
                label = { Text("First name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = lastName,
                onValueChange = onLastNameChange,
                label = { Text("Last name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting && firstName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Finish Sign-Up")
            }
        }
    }
}

@Composable
private fun AuthLoadingCard(isLoggingOut: Boolean) {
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
                text = if (isLoggingOut) {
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
                    .testTag("login_recheck_credentials_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Re-check BuildConfig Credentials")
            }
        }
    }
}
