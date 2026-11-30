# Changelog

## v1.0.0 — Complete Production Release (Phases 1–5)

### Phase 1 — Core Foundation & Branding
- Royal Blue, Metallic Silver, White Light, and Deep Navy Dark Material 3 theme with custom adaptive launcher icon and bundled Google Fonts (`Outfit`, `Plus Jakarta Sans`, `Inter`, `Space Grotesk`, `JetBrains Mono`).
- Adaptive Navigation Compose (`NavigationBar` on phones, `NavigationRail` on tablets/foldables) with Splash, Chats, Message Vault, Privacy Dashboard, and Settings screens.
- Local Room SQLite database for Message Vault (with SHA-256 fingerprints) and Chat Folders, plus DataStore Preferences and `FLAG_SECURE` screen security.

### Phase 2 — Real Telegram TDLib Integration
- Integrated official TDLib Android bindings (`dev.g000sha256:tdl-coroutines:18.0.0`) with native `libtdjsonjava.so` for all 4 Android ABIs.
- Implemented real Telegram Phone Number, OTP (with resend & expired code handling), Two-Step Verification password, and New User Registration flows.
- Added Android Keystore AES-256-GCM wrapped per-account database keys, multi-account slot switching, and clean session logout.

### Phase 3 — Complete Telegram Messaging & Media
- Full conversation list with profile photos, pinned/muted/unread/draft indicators, folder filtering, private peek preview, and search.
- Full private, group, and channel chat detail experience: text send/receive, reply, edit, delete (for me or everyone), forward, copy, pin, emoji reactions, in-chat search, delivery/read checkmarks, date & unread separators, and scroll-to-bottom FAB.
- Zero-permission Photo Picker & SAF media sending (photos, videos, documents), runtime-permission voice note recording (`RECORD_AUDIO`), inline audio player, full-screen photo viewer, video player, and live TDLib download progress/cancellation.

### Phase 4 & 5 — Advanced Customization, Privacy Suite, Media Manager, Voice Chat & Release Pipeline
- Added AMOLED Black theme, per-account theme overrides, 4 font-size scales, chat background presets, list density, navigation bar style, notification sound profiles, and dedicated `AppearanceSettingsScreen` with live preview.
- Wired Privacy Dashboard official rules to live TDLib `setUserPrivacySettingRules`, added Android `KeyguardManager` Local App Lock, Background Sync toggle, and SAF `.txt` evidence report export in Message Vault.
- Added `MediaManagerScreen` for active TDLib downloads, offline permitted media management, and cache cleanup, plus "Delete All Local Data & Sessions" in Settings.
- Added `VoiceChatSheet` with real TDLib `GroupCall` inspection/participant roster/self-mute/leave controls, Android `AudioManager` speaker & volume controls, custom mic appearance, and non-blinking mic indicator strictly OFF by default.
- Added JVM & Robolectric test suites, GitHub Actions CI/CD release workflow, and full repository documentation.
