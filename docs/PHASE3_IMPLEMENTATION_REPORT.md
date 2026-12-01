# GOLDEN IPTV 0.4.0 — Phase 3 implementation report

Date: 2026-11-26
Baseline: `GOLDEN_IPTV_PHASE2_IMPLEMENTED.tar.gz` (0.3.0)
Scope: close the largest visual gaps against the approved Arabic GOLDEN IPTV reference and replace placeholder player/settings controls with working local behavior.

## Implemented in source

### Login
- Rebalanced the responsive breakpoint so common landscape phone dimensions can use the split brand/form composition.
- Added a dedicated gold crown vector in the brand panel.
- Replaced generic content pills with 4K UHD, FHD 1080p, HD and surround-audio quality badges.
- Changed the primary action label to “Sign in / تسجيل الدخول” and styled connection testing as a gold-outlined secondary action.
- Preserved Xtream, M3U, optional XMLTV, saved sources, remember-account, connection testing and the no-scroll layout.

### Home and live TV
- Added the GOLDEN-branded header, live clock/date, search, notifications state and parental-lock shortcut.
- Added an auto-advancing featured carousel with manual previous/next controls, page indicators and a provider-date-based NEW label.
- Added a combined Latest Additions shelf using provider-added/last-modified timestamps; undated entries are not assigned invented dates.
- Replaced the generic live-TV poster grid with channel rows containing a sequence number, channel logo/fallback, title, current EPG programme when available, favourite action and play action.
- Kept provider category order, category identity and category filtering unchanged.

### Player
- Replaced the default PlayerView controller with a GOLDEN Compose control overlay.
- Added play/pause, ±10-second seek, progress/time display, control lock, Fit/Fill/Zoom/Original menu, full-screen toggle and PiP action.
- Added audio/subtitle track-selection dialogs through Media3.
- Added persistent default resize mode, preferred audio language, preferred subtitle language and subtitle-enabled preferences.
- Kept Media3 local playback, CastPlayer route button and the Android system Cast-settings shortcut. Screen mirroring remains OS/device controlled; it is not represented as Chromecast media casting.

### Settings
- Replaced the placeholder settings list with an eight-section settings hub: Sources, Player, Subtitles, Audio, Parental Control, Backup, Interface and General.
- Player, subtitle and audio preferences are persisted locally and applied when playback starts.
- Added passphrase-encrypted export/import of saved Xtream/M3U sources and local profile names using PBKDF2 and AES-GCM.
- Backup scope is deliberately explicit: it does not include favourites, watch history or the parental PIN.
- Restored backup contents are re-encrypted into the device's Android Keystore-backed vault. The app returns to the login screen so the user can reconnect to a restored source.

## Files changed

- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/goldeniptv/player/core/backup/EncryptedBackup.kt` (new)
- `app/src/main/java/com/goldeniptv/player/core/security/CredentialVault.kt`
- `app/src/main/java/com/goldeniptv/player/core/settings/PlayerPreferences.kt` (new)
- `app/src/main/java/com/goldeniptv/player/ui/screens/AdvancedSettingsScreen.kt` (new)
- `app/src/main/java/com/goldeniptv/player/ui/screens/GoldenApp.kt`
- `app/src/main/java/com/goldeniptv/player/ui/screens/HomeScreen.kt`
- `app/src/main/java/com/goldeniptv/player/ui/screens/LibraryToolsScreens.kt`
- `app/src/main/java/com/goldeniptv/player/ui/screens/LoginScreen.kt`
- `app/src/main/java/com/goldeniptv/player/ui/screens/PlayerScreen.kt`
- `app/src/main/java/com/goldeniptv/player/ui/viewmodel/GoldenViewModel.kt`
- `app/src/main/res/drawable/ic_golden_crown.xml` (new)
- `app/src/main/res/drawable/ic_golden_logo.xml`
- `app/src/main/res/xml/locales_config.xml` (new)
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-ar/strings.xml`
- `docs/IMPLEMENTATION_STATUS.md`
- `README.md`

## Verification boundary

- Android XML resource parsing passed in the current workspace, including the app locale configuration.
- Source-level checks for string resource references, duplicate resource keys, and patch whitespace are run as part of packaging.
- Pure Kotlin catalogue/parser checks passed: recency ordering, provider category order/counts, M3U metadata parsing and media classification (8 assertions).
- `./gradlew --no-daemon testDebugUnitTest` was attempted, but the Gradle wrapper could not resolve `services.gradle.org` (DNS error); no Android SDK is installed in this workspace. Do not treat the source patch as release-verified until GitHub Actions completes `testDebugUnitTest` and `assembleDebug`.
- Real-device checks are still required for Cast receiver discovery, audio/subtitle track dialogs, PiP, the 4 display modes, Android TV D-pad focus and landscape layout sizing.

## Known limitations

- “Original” preserves the stream's aspect ratio using Media3 FIT behavior; Android still scales the image to the available player surface.
- Android full-screen screen mirroring remains a system/device feature. The in-app Mirror shortcut only opens the system Cast settings page when the device exposes it.
- Backup export/import covers saved source credentials and local profiles only; favourites, watch history and parental PIN are intentionally excluded.
- Notifications currently show an honest empty-state message; there is no push-notification backend in this player.
