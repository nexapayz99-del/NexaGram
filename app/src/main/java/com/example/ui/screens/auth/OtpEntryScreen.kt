package com.example.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.telegram.TelegramClient
import com.example.data.telegram.TelegramClientAuthState
import com.example.data.telegram.TelegramClientResult
import com.example.ui.components.IconBadge
import com.example.ui.components.NexagramCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexagramColors
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.ConnectionStateConnecting
import dev.g000sha256.tdl.dto.ConnectionStateConnectingToProxy
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.ConnectionStateUpdating
import dev.g000sha256.tdl.dto.ConnectionStateWaitingForNetwork
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val OTP_DISPLAY_DIGIT_COUNT = 6

data class OtpEntryUiState(
    val authState: TelegramClientAuthState = TelegramClientAuthState.Initializing,
    val connectionLabel: String = "Connecting…",
    val maskedPhone: String = "",
    val deliveryDescription: String = "Sent by Telegram",
    val tdlibExpectedLength: Int = OTP_DISPLAY_DIGIT_COUNT,
    val resendTimeoutSeconds: Int = 0,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isCodeExpired: Boolean = false,
)

/**
 * ViewModel directly backed by the [TelegramClient] singleton.
 * Consumes [TelegramClient.authState] and [TelegramClient.connectionState]
 * and dispatches official TDLib `checkAuthenticationCode` and `resendAuthenticationCode` RPCs.
 */
class OtpEntryViewModel(
    private val telegramClient: TelegramClient,
) : ViewModel() {

    private val infoMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<OtpEntryUiState> = combine(
        telegramClient.authState,
        telegramClient.connectionState,
        telegramClient.isAuthRequestInFlight,
        infoMessage,
    ) { authState, connState, submitting, info ->
        val errorState = authState as? TelegramClientAuthState.Error
        val waitCode = (authState as? TelegramClientAuthState.WaitingForCode)
            ?: (errorState?.recoverableState as? TelegramClientAuthState.WaitingForCode)

        OtpEntryUiState(
            authState = authState,
            connectionLabel = describeConnectionState(connState),
            maskedPhone = waitCode?.maskedPhone.orEmpty(),
            deliveryDescription = waitCode?.deliveryDescription ?: "Sent by Telegram",
            tdlibExpectedLength = (waitCode?.codeLength ?: OTP_DISPLAY_DIGIT_COUNT)
                .coerceIn(4, OTP_DISPLAY_DIGIT_COUNT),
            resendTimeoutSeconds = waitCode?.timeoutSeconds ?: 0,
            isSubmitting = submitting,
            errorMessage = errorState?.friendlyMessage,
            infoMessage = info,
            isCodeExpired = errorState?.isExpiredCode ?: false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OtpEntryUiState(),
    )

    fun clearFeedback() {
        infoMessage.value = null
        telegramClient.clearAuthError()
    }

    fun submitVerificationCode(rawCode: String) {
        val cleaned = rawCode.filter { it.isDigit() }.take(OTP_DISPLAY_DIGIT_COUNT)
        if (cleaned.length < 4 || telegramClient.isAuthRequestInFlight.value) return
        viewModelScope.launch {
            infoMessage.value = null
            telegramClient.checkAuthenticationCode(cleaned)
        }
    }

    fun resendVerificationCode() {
        if (telegramClient.isAuthRequestInFlight.value) return
        viewModelScope.launch {
            infoMessage.value = null
            when (telegramClient.resendAuthenticationCode()) {
                is TelegramClientResult.Success -> {
                    infoMessage.value = "A fresh verification code was requested from Telegram."
                }
                is TelegramClientResult.Failure -> Unit
            }
        }
    }

    companion object {
        fun factory(telegramClient: TelegramClient): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    OtpEntryViewModel(telegramClient) as T
            }
    }
}

/**
 * Dedicated OTP verification screen that directly consumes [TelegramClient.authState],
 * renders a 6-digit segmented input field, and invokes TDLib's `checkAuthenticationCode`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpEntryScreen(
    telegramClient: TelegramClient,
    onChangePhoneNumber: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OtpEntryViewModel = viewModel(factory = OtpEntryViewModel.factory(telegramClient)),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalNexagramColors.current

    var otpInput by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    var remainingSeconds by remember(uiState.resendTimeoutSeconds, uiState.maskedPhone) {
        mutableIntStateOf(uiState.resendTimeoutSeconds)
    }

    // Clear OTP input from memory when TelegramClient.authState leaves WaitingForCode
    LaunchedEffect(uiState.authState) {
        val stillOnOtp = uiState.authState is TelegramClientAuthState.WaitingForCode ||
            (uiState.authState as? TelegramClientAuthState.Error)?.recoverableState is TelegramClientAuthState.WaitingForCode
        if (!stillOnOtp) {
            otpInput = ""
        }
    }

    // Request keyboard focus and tick down resend cooldown
    LaunchedEffect(uiState.resendTimeoutSeconds, uiState.maskedPhone) {
        runCatching { focusRequester.requestFocus() }
        while (remainingSeconds > 0) {
            delay(1_000L)
            remainingSeconds -= 1
        }
    }

    val minSubmitDigits = uiState.tdlibExpectedLength.coerceIn(5, OTP_DISPLAY_DIGIT_COUNT)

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
                            .testTag("otp_entry_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_otp_navigate_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.otp_screen_title),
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
                // Branded Royal Blue Header with subtle geometric light arc
                OtpBrandBanner(
                    maskedPhone = uiState.maskedPhone,
                    deliveryDescription = uiState.deliveryDescription,
                    gradientStart = ext.royalGradientStart,
                    gradientEnd = ext.royalGradientEnd,
                )

                // Step progress pill bar highlighting Step 2 (OTP Code)
                OtpStepBar()

                // Error feedback banner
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
                                .testTag("otp_entry_error_banner"),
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

                // Info feedback banner
                AnimatedVisibility(
                    visible = uiState.infoMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    uiState.infoMessage?.let { info ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_entry_info_banner"),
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

                // Main 6-Digit OTP Card
                NexagramCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(icon = Icons.Filled.Sms, contentDescription = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.otp_card_heading),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = if (uiState.maskedPhone.isNotBlank()) {
                                        stringResource(R.string.otp_card_subtitle_phone, uiState.maskedPhone)
                                    } else {
                                        stringResource(R.string.otp_card_subtitle_generic)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        val isAwaitingCode = uiState.authState is TelegramClientAuthState.WaitingForCode ||
                            (uiState.authState as? TelegramClientAuthState.Error)?.recoverableState is TelegramClientAuthState.WaitingForCode
                        if (!isAwaitingCode) {
                            StatusPill(
                                label = stringResource(R.string.otp_waiting_for_tdlib_state),
                                dotColor = MaterialTheme.colorScheme.tertiary,
                            )
                        }

                        // 6-Digit Segmented OTP Input Field
                        SixDigitOtpField(
                            value = otpInput,
                            enabled = !uiState.isSubmitting,
                            hasError = uiState.errorMessage != null,
                            focusRequester = focusRequester,
                            onValueChange = { digits ->
                                otpInput = digits
                                viewModel.clearFeedback()
                                if (digits.length == OTP_DISPLAY_DIGIT_COUNT && !uiState.isSubmitting) {
                                    viewModel.submitVerificationCode(digits)
                                }
                            },
                            onDone = {
                                if (!uiState.isSubmitting && otpInput.length >= minSubmitDigits) {
                                    viewModel.submitVerificationCode(otpInput)
                                }
                            },
                        )

                        if (uiState.tdlibExpectedLength < OTP_DISPLAY_DIGIT_COUNT) {
                            Text(
                                text = stringResource(
                                    R.string.otp_short_code_hint,
                                    uiState.tdlibExpectedLength,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Button(
                            onClick = { viewModel.submitVerificationCode(otpInput) },
                            enabled = !uiState.isSubmitting && otpInput.length >= minSubmitDigits,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("otp_entry_verify_button"),
                        ) {
                            if (uiState.isSubmitting) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.otp_verify_button))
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
                                    onChangePhoneNumber()
                                },
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("otp_entry_change_phone_button"),
                            ) {
                                Text(stringResource(R.string.otp_change_number_button))
                            }

                            TextButton(
                                onClick = {
                                    otpInput = ""
                                    viewModel.resendVerificationCode()
                                },
                                enabled = !uiState.isSubmitting && (remainingSeconds == 0 || uiState.isCodeExpired),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("otp_entry_resend_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (remainingSeconds > 0 && !uiState.isCodeExpired) {
                                        stringResource(R.string.otp_resend_countdown, remainingSeconds)
                                    } else {
                                        stringResource(R.string.otp_resend_button)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtpBrandBanner(
    maskedPhone: String,
    deliveryDescription: String,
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
                    text = deliveryDescription,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (maskedPhone.isNotBlank()) {
                        "Confirming $maskedPhone via official Telegram MTProto."
                    } else {
                        "Verified directly with Telegram servers via TDLib."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFDCE6FA),
                )
            }
        }
    }
}

@Composable
private fun OtpStepBar() {
    val steps = listOf("Phone", "OTP Code", "Security")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.forEachIndexed { index, label ->
            val isCompleted = index == 0
            val isActive = index == 1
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
private fun SixDigitOtpField(
    value: String,
    enabled: Boolean,
    hasError: Boolean,
    focusRequester: FocusRequester,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "otp_cursor_blink")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "otp_cursor_alpha",
    )
    val fieldDescription = stringResource(R.string.cd_otp_six_digit_input)

    BasicTextField(
        value = value,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(OTP_DISPLAY_DIGIT_COUNT)
            onValueChange(digits)
        },
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .semantics { contentDescription = fieldDescription }
            .testTag("otp_entry_input"),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                repeat(OTP_DISPLAY_DIGIT_COUNT) { index ->
                    val digit = value.getOrNull(index)?.toString().orEmpty()
                    val isActiveCell = enabled &&
                        index == value.length.coerceAtMost(OTP_DISPLAY_DIGIT_COUNT - 1) &&
                        value.length < OTP_DISPLAY_DIGIT_COUNT

                    val targetBorderColor = when {
                        hasError -> MaterialTheme.colorScheme.error
                        isActiveCell -> MaterialTheme.colorScheme.primary
                        digit.isNotEmpty() -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        else -> LocalNexagramColors.current.silverHairline
                    }
                    val animatedBorderColor by animateColorAsState(
                        targetValue = targetBorderColor,
                        animationSpec = tween(durationMillis = 160),
                        label = "otp_cell_border_$index",
                    )

                    val cellBackground = when {
                        hasError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        digit.isNotEmpty() -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cellBackground)
                            .border(
                                width = if (isActiveCell || hasError) 2.dp else 1.dp,
                                color = animatedBorderColor,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .testTag("otp_entry_cell_$index"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (digit.isNotEmpty()) {
                            Text(
                                text = digit,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                        } else if (isActiveCell) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(24.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = cursorAlpha)),
                            )
                        } else {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        },
    )
}

private fun describeConnectionState(state: ConnectionState?): String = when (state) {
    is ConnectionStateWaitingForNetwork -> "Waiting for network"
    is ConnectionStateConnectingToProxy -> "Connecting via proxy…"
    is ConnectionStateConnecting -> "Connecting…"
    is ConnectionStateUpdating -> "Updating…"
    is ConnectionStateReady -> "Connected"
    null -> "Initializing…"
}

private fun mapOtpError(code: Int, message: String): Pair<String, Boolean> {
    val upper = message.uppercase(Locale.US)
    val expired = upper.contains("PHONE_CODE_EXPIRED")
    val friendly = when {
        upper.contains("CLIENT_NOT_READY") ->
            "Telegram client is still connecting. Wait a moment and try again."
        upper.contains("EMPTY_CODE") ->
            "Enter the verification code sent by Telegram."
        upper.contains("PHONE_CODE_INVALID") ->
            "Incorrect verification code. Check the digits and try again."
        upper.contains("PHONE_CODE_EXPIRED") ->
            "Verification code expired. Tap Resend Code or change your phone number."
        upper.contains("FLOOD_WAIT") ->
            "Too many attempts. Please wait before requesting or submitting another code ($message)."
        else -> message.ifBlank { "Telegram returned error code $code." }
    }
    return friendly to expired
}
