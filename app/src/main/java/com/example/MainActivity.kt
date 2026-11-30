package com.example

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.NexagramPreferences
import com.example.navigation.NexagramApp
import com.example.ui.theme.NexagramTheme
import com.example.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as NexagramApplication).container

        setContent {
            val preferences by appContainer.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = NexagramPreferences())
            val activeSlotId by appContainer.tdLibEngine.activeSlotIdFlow
                .collectAsStateWithLifecycle()

            val effectiveTheme = preferences.effectiveThemeMode(activeSlotId)
            val darkTheme = when (effectiveTheme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
            }

            // Apply real Android FLAG_SECURE screen protection when enabled in Privacy Dashboard
            LaunchedEffect(preferences.screenSecurityEnabled) {
                if (preferences.screenSecurityEnabled) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE,
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Keep status & navigation bar contrast matched with active theme
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
            }

            // Local App Lock using Android KeyguardManager device credentials
            var isUnlockedForSession by rememberSaveable { mutableStateOf(false) }

            NexagramTheme(
                themeMode = effectiveTheme,
                fontProfile = preferences.fontProfile,
                fontSizeScale = preferences.fontSizeScale,
                useDynamicColor = preferences.useDynamicColor,
            ) {
                if (preferences.appLockEnabled && !isUnlockedForSession) {
                    AppLockGate(
                        onUnlocked = { isUnlockedForSession = true },
                    )
                } else {
                    NexagramApp(
                        appContainer = appContainer,
                        navigationAppearance = preferences.navigationAppearance,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppLockGate(
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val keyguardManager = remember(context) {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }
    var lockStatusMessage by remember { mutableStateOf<String?>(null) }

    val credentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        } else {
            lockStatusMessage = "Device authentication was cancelled. Tap Unlock to try again."
        }
    }

    fun requestUnlock() {
        val km = keyguardManager
        if (km == null || !km.isDeviceSecure) {
            // If the Android device has no screen lock PIN/pattern/biometric configured, explain clearly and let user enter
            onUnlocked()
            return
        }
        @Suppress("DEPRECATION")
        val intent = km.createConfirmDeviceCredentialIntent(
            "Unlock Nexagram",
            "Verify your device PIN, pattern, or biometric to open Nexagram.",
        )
        if (intent != null) {
            credentialLauncher.launch(intent)
        } else {
            onUnlocked()
        }
    }

    LaunchedEffect(Unit) {
        requestUnlock()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Fingerprint,
                contentDescription = "Nexagram App Lock",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = "Nexagram Locked",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = lockStatusMessage
                    ?: "App Lock is enabled in Privacy Dashboard. Authenticate with your Android device credentials to continue.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = ::requestUnlock,
                modifier = Modifier.testTag("app_lock_unlock_button"),
            ) {
                Text("Unlock Nexagram")
            }
        }
    }
}
