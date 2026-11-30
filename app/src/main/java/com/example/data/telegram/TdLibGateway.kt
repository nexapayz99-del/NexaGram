package com.example.data.telegram

import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ReadinessCheck(
    val title: String,
    val detail: String,
    val isReady: Boolean,
)

data class TdLibReadinessSnapshot(
    val phaseLabel: String,
    val connectionSummary: String,
    val tdLibBinaryPresent: Boolean,
    val credentialsConfigured: Boolean,
    val applicationId: String,
    val androidApiLevel: Int,
    val checks: List<ReadinessCheck>,
)

interface TdLibGateway {
    val readiness: StateFlow<TdLibReadinessSnapshot>
    fun refreshDiagnostics()
}

/**
 * Phase 1 honest TDLib gateway.
 * Does NOT invent TDLib API calls or simulate Telegram connectivity before native libtdjni
 * binaries and Telegram API credentials are integrated in Phase 2.
 */
class Phase1TdLibGateway : TdLibGateway {

    private val _readiness = MutableStateFlow(inspectEnvironment())
    override val readiness: StateFlow<TdLibReadinessSnapshot> = _readiness.asStateFlow()

    override fun refreshDiagnostics() {
        _readiness.value = inspectEnvironment()
    }

    private fun inspectEnvironment(): TdLibReadinessSnapshot {
        val tdLibClassPresent = runCatching {
            Class.forName("org.drinkless.tdlib.Client")
            true
        }.getOrDefault(false)

        return TdLibReadinessSnapshot(
            phaseLabel = "Phase 1 · Foundation Active",
            connectionSummary = if (tdLibClassPresent) {
                "TDLib classes detected · Ready for Phase 2 auth wiring"
            } else {
                "Offline · TDLib JNI artifact scheduled for Phase 2"
            },
            tdLibBinaryPresent = tdLibClassPresent,
            credentialsConfigured = false,
            applicationId = BuildConfig.APPLICATION_ID,
            androidApiLevel = Build.VERSION.SDK_INT,
            checks = listOf(
                ReadinessCheck(
                    title = "Local Room SQLite Engine",
                    detail = "Active for Message Vault & Chat Folders (KSP generated)",
                    isReady = true,
                ),
                ReadinessCheck(
                    title = "Jetpack DataStore Preferences",
                    detail = "Active for Theme, Typography, Privacy Suite & Storage rules",
                    isReady = true,
                ),
                ReadinessCheck(
                    title = "TDLib Native Library (libtdjni.so)",
                    detail = "Pending Phase 2 · Requires Android TDLib AAR / NDK binaries",
                    isReady = tdLibClassPresent,
                ),
                ReadinessCheck(
                    title = "Telegram API Credentials",
                    detail = "Pending Phase 2 · Supply API_ID & API_HASH via AI Studio Secrets",
                    isReady = false,
                ),
            ),
        )
    }
}
