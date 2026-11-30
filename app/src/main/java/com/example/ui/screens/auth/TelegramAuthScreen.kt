package com.example.ui.screens.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Backward-compatible alias delegating to [LoginScreen].
 */
@Composable
fun TelegramAuthScreen(
    viewModel: TelegramAuthViewModel,
    onAuthenticated: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LoginScreen(
        viewModel = viewModel,
        onAuthenticated = onAuthenticated,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}
