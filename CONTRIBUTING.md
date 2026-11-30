# Contributing to NEXAGRAM

Thank you for your interest in contributing to NEXAGRAM.

## Engineering Principles

1. **Real Integrations Only**: Never introduce mock chats, fake messages, or simulated Telegram login states in production screens.
2. **Respect Telegram Rules**: Never bypass Telegram's `hasProtectedContent`, `canBeSaved == false`, secret chat, or self-destructing media restrictions.
3. **Security & Privacy First**:
   - Never hardcode `TELEGRAM_API_ID`, `TELEGRAM_API_HASH`, signing passwords, or private keys.
   - Never log phone numbers, OTP codes, 2FA passwords, or TDLib database keys.
   - Keep `nonBlinkingMicIndicator` OFF by default and always display accurate microphone transmission/mute state.
4. **Google Play Compliance**:
   - Do not add broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`). Use Android Photo Picker and SAF exclusively.
5. **Testing & Verification**:
   - Run `gradle :app:testDebugUnitTest` and `gradle :app:assembleDebug` before opening a pull request.
   - Add unit or Robolectric tests for new repository, preference, or validation logic.
