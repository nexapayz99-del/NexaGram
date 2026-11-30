package com.example.data.telegram

import com.example.BuildConfig

data class TdLibCredentials(
    val apiId: Int,
    val apiHash: String,
) {
    val isValid: Boolean
        get() = apiId > 0 &&
            apiHash.isNotBlank() &&
            !apiHash.equals("YOUR_TELEGRAM_API_HASH", ignoreCase = true) &&
            apiHash.length >= 16
}

object TdLibCredentialsProvider {
    fun load(): TdLibCredentials {
        val rawId = runCatching { BuildConfig.TELEGRAM_API_ID }.getOrDefault("")
        val rawHash = runCatching { BuildConfig.TELEGRAM_API_HASH }.getOrDefault("")
        val parsedId = rawId.trim().toIntOrNull() ?: 0
        return TdLibCredentials(
            apiId = parsedId,
            apiHash = rawHash.trim(),
        )
    }
}
