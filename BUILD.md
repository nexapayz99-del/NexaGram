# Building NEXAGRAM

## Prerequisites

- **JDK**: Java 21 (Temurin or equivalent)
- **Android SDK**: `compileSdk 36` (`minSdk 24`, `targetSdk 36`)
- **Gradle**: Pre-installed `gradle` binary (Android Gradle Plugin 9+ with built-in Kotlin support)
- **Telegram API Credentials**: Personal `api_id` and `api_hash` from [https://my.telegram.org](https://my.telegram.org)

## 1. Configure Credentials

### In Google AI Studio
Open the **Secrets panel** in AI Studio and add:
- `TELEGRAM_API_ID` (numeric integer from my.telegram.org)
- `TELEGRAM_API_HASH` (32-character hex string from my.telegram.org)

### Locally or in CI
Copy `.env.example` to `.env` (already excluded via `.gitignore`) and set:

```dotenv
TELEGRAM_API_ID=12345678
TELEGRAM_API_HASH=0123456789abcdef0123456789abcdef
```

## 2. Build Debug APK

```bash
gradle :app:assembleDebug
```

Output path:
```
app/build/outputs/apk/debug/app-debug.apk
```

## 3. Run Unit & Robolectric Tests

```bash
gradle :app:testDebugUnitTest
```

## 4. Signed Release APK

Configure release signing environment variables (or GitHub Actions Secrets in `.github/workflows/android-release.yml`):
- `KEYSTORE_PATH`
- `STORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

Then run:

```bash
gradle :app:assembleRelease
```

Output path:
```
app/build/outputs/apk/release/app-release.apk
```

## Native Libraries Bundled

`dev.g000sha256:tdl-coroutines:18.0.0` automatically packages TDLib's `libtdjsonjava.so` for:
- `arm64-v8a`
- `armeabi-v7a`
- `x86`
- `x86_64`

> **Voice Chat WebRTC Note**: Bidirectional live group-call PCM audio requires Telegram's separate native C++ `tgcalls` WebRTC library, which is not packaged in `tdl-coroutines`. All TDLib signaling, participant state, mute/leave RPCs, and Android `AudioManager` controls are included out of the box.
