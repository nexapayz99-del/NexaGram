# NEXAGRAM

**Your Telegram, Your Rules.**

NEXAGRAM is an original, native Android third-party Telegram client built with Kotlin, Jetpack Compose, Material Design 3, Room, DataStore, and the official Telegram Database Library (**TDLib**).

## Highlights

- **Real TDLib Engine (`dev.g000sha256:tdl-coroutines:18.0.0`)**: Native `libtdjsonjava.so` for `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`. Supports official Telegram phone login, OTP verification, two-step verification (2FA), new-account registration, multi-account switching with isolated Keystore-encrypted databases, and clean logout.
- **Complete Telegram Messaging**: Real-time chat synchronization, profile photos, pinned/muted indicators, drafts, private/group/channel chats, reply, edit, delete (for me or everyone), forward, copy, pin, emoji reactions, in-chat search, delivery/read checkmarks, date & unread separators, zero-permission Photo Picker & SAF media sending, voice note recording (`RECORD_AUDIO`), inline audio player, full-screen photo viewer, and video playback.
- **Message & Evidence Vault**: On-device Room SQLite archive for eligible messages with sender metadata, UTC timestamps, SHA-256 tamper-evident fingerprints, scam/impersonation categorization, clipboard reports, and zero-permission SAF `.txt` file export.
- **Privacy Suite**: Live TDLib sync for official Telegram privacy settings (`setUserPrivacySettingRules`), on-device Android App Lock (`KeyguardManager`), Screen Security (`FLAG_SECURE`), private chat peeks without marking read, notification privacy modes, and strict enforcement of Telegram protected/self-destructing media restrictions.
- **Voice Chat Transparency**: Real TDLib `GroupCall` inspection, participant roster, speaking/mute status, self-mute & leave RPCs, Android `AudioManager` speakerphone & volume controls, custom mic appearance, and a **non-blinking microphone indicator OFF by default**. *(Note: Full bidirectional WebRTC PCM audio streaming requires Telegram's separate native C++ `tgcalls` library, which is not bundled inside `tdl-coroutines`.)*
- **Appearance & Customization**: Royal Blue, Metallic Silver, White Light, Deep Navy Dark, and **AMOLED Black** themes, per-account theme overrides, 4 bundled Google Fonts, 4 font-size scales, chat bubble geometry, chat background presets, list density, and navigation bar style.
- **Local Media & Download Manager**: Active TDLib download progress & cancellation, offline browsing of permitted downloaded media, local file deletion, cache cleanup, and storage breakdown.

## Configuration

NEXAGRAM never hardcodes Telegram API credentials. Obtain your personal `api_id` and `api_hash` at [my.telegram.org](https://my.telegram.org) and configure them via:

- **Google AI Studio**: Open the **Secrets panel** and set `TELEGRAM_API_ID` and `TELEGRAM_API_HASH`.
- **Local / CI builds**: Copy `.env.example` to `.env` (gitignored) and populate `TELEGRAM_API_ID` and `TELEGRAM_API_HASH`.

See [BUILD.md](BUILD.md) and [SECURITY.md](SECURITY.md) for full build, signing, and security details.

## Licenses & Compliance

- Built using **TDLib** (Boost Software License 1.0) via `tdl-coroutines`.
- Independent third-party client; not affiliated with or endorsed by Telegram Messenger Inc.
- Respects Telegram API Terms of Service and never bypasses protected content, secret chat, or self-destructing media restrictions.
