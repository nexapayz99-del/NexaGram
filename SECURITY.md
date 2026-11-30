# Security Policy — NEXAGRAM

## Core Security Architecture

1. **Per-Account Encrypted TDLib Databases**: Each account slot uses a cryptographically random 32-byte key wrapped with **Android Keystore AES-256-GCM** (`TdLibKeyStore.kt`) and isolated inside canonicalized app-private directories (`filesDir/tdlib/slot_<id>`).
2. **Zero Credential or Secret Logging**:
   - TDLib native logging is forced to verbosity `0` (fatal errors only) immediately upon client creation.
   - Phone numbers, OTP codes, two-step verification passwords, `TELEGRAM_API_HASH`, and database keys are never printed to Logcat.
   - Sensitive authentication fields (OTP, 2FA password) are cleared from memory on state transition and are excluded from `rememberSaveable` saved instance state.
3. **Strict Telegram Policy & Protected Content Enforcement**:
   - Messages marked `canBeSaved == false`, self-destructing messages, or conversations with `hasProtectedContent == true` are strictly blocked from Message Vault archival, forwarding, copying, and local media export.
4. **Least-Privilege Android Permissions**:
   - Uses Android Photo Picker (`PickVisualMedia`) and Storage Access Framework (`OpenDocument` / `CreateDocument`) with zero broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` are never declared or requested).
   - `RECORD_AUDIO` is requested at runtime only when the user explicitly initiates a voice note recording.
5. **On-Device Hardening**:
   - Real `WindowManager.LayoutParams.FLAG_SECURE` screen protection toggle in Privacy Dashboard.
   - Local App Lock backed by Android `KeyguardManager` device credentials (PIN, pattern, biometric).
   - Path canonicalization check in `MediaHelper.deleteLocalMediaFile` prevents path traversal outside `filesDir/tdlib/`.
   - Local SHA-256 integrity hashing on every Message Vault evidence record.

## API Key Handling Notice

`TELEGRAM_API_ID` and `TELEGRAM_API_HASH` are injected into `BuildConfig` at build time from `.env` (managed via the AI Studio Secrets panel or CI secrets) and are never committed to source control. Note that any API credentials bundled into a client APK via `BuildConfig` can be extracted from a distributed APK via reverse engineering; always protect your Telegram application registration and revoke/rotate credentials if compromised.
