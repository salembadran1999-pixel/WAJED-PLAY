# GOLDEN IPTV — Android project

**Project type:** Native Android IPTV/media player
**Package:** `com.goldeniptv.player`
**Version:** `0.6.0` (development build; Phase 3 visual and player refinement)
**Targets:** Android phones, tablets, Android TV and Android TV boxes

GOLDEN IPTV is a player shell. It does not include channels, movies, subscriptions, credentials, or any content. Connect only to media sources and streams you are authorized to access.

## Included in this delivery

- Native Kotlin + Jetpack Compose application.
- Cinematic dark interface with gold accent.
- Xtream Codes login using the standard `player_api.php` account API (not the XUI Admin API).
- Xtream live TV, VOD and series catalogue retrieval; series episode lookup.
- M3U URL loading and playlist parsing, including `tvg-id`, `tvg-logo`, and `group-title`.
- XMLTV feed download and programme parsing for optional EPG data; matching by `tvg-id` and a now-playing label in the channel grid.
- Media3 playback with HLS and DASH modules, a custom GOLDEN control overlay, 10-second seeking, video sizing, full screen, PiP, audio/subtitle track selection and hardware decoder selection handled by Android MediaCodec.
- Room storage for favourites and watch progress, including resume-position retrieval.
- custom GOLDEN black-and-gold landscape interface with dedicated Live TV, Movies, Series and Favorites navigation.
- Dynamic category sidebar with category counts, provider-order preservation, distinct category IDs and an in-panel category search.
- Premium split-panel login on wide screens, compact login on phones, Xtream/M3U modes, secure remembered sources, connection test and optional XMLTV.
- Encrypted multi-source management, multiple local profiles with profile-scoped favourites/history, PIN-based parental category filtering and passphrase-encrypted source/profile backup export/import.
- EPG channel guide with current/next programmes and watch history with resume positions.
- GOLDEN Home dashboard with an auto-advancing featured carousel, Latest Additions, Continue Watching and movie/series shelves sorted by provider added or last-modified timestamp when supplied.
- Player sizing controls (Fit / Fill / Zoom / Original), lockable custom controls, immersive full screen and Picture-in-Picture.
- Chromecast-compatible media casting through Media3 Cast; compatible streams transfer to the selected receiver. A separate Mirror shortcut opens Android Cast settings when the device exposes them.
- Back navigation that returns through player/series/sections before showing an exit confirmation.
- AES-256-GCM credential and saved-stream URL encryption using Android Keystore.
- Android TV launcher category and touch-screen optional feature declaration.
- Arabic and English string resources, with Android 13+ per-app language configuration.
- Eight-section settings hub for sources, player, subtitles, audio, parental control, backup, interface and general app information.
- Unit tests for the pure M3U parser.

## Toolchain

- JDK 17
- Android SDK Platform 36
- Android Gradle Plugin 8.13.0
- Gradle 8.13
- Kotlin 2.2.10
- Jetpack Compose BOM 2026.06.01
- AndroidX Media3 1.11.1 (stable)

The versions are pinned. Do not replace them with dynamic `+` versions.

## Open and build

1. Install Android Studio and JDK 17.
2. Install Android SDK Platform 36 and Build Tools from SDK Manager.
3. Open the `GOLDEN_IPTV` folder in Android Studio.
4. Allow Gradle to sync and download the pinned dependencies.
5. Select the `app` run configuration and deploy to an Android device or emulator.
6. To create an APK, use **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

The included `gradlew` bootstrap script downloads Gradle 8.13 on first use if Gradle is not installed. A network connection is required for the first build because Android/Gradle dependencies are not bundled in this source archive.

## Connection

### Xtream Codes

Enter:

- Server URL (scheme and host, optionally port; do not append `/player_api.php`)
- Username
- Password

The app calls the standard account API actions:

- `get_live_categories` / `get_live_streams`
- `get_vod_categories` / `get_vod_streams`
- `get_series_categories` / `get_series`
- `get_series_info`

No XUI One Admin API key or administrative endpoint is used.

### M3U

Paste an M3U or M3U8 playlist URL. The optional XMLTV field is collected and encrypted with the connection settings. XMLTV is downloaded and parsed; programme matching uses M3U `tvg-id`. The EPG screen shows matched channels, current programme progress and upcoming programmes. A full time-axis grid remains a later enhancement.

## Security notes

- Credentials are encrypted at rest using an AES-256-GCM key held in Android Keystore.
- Favourite stream URLs and source identifiers are encrypted before being stored in Room.
- This first development build allows HTTP because some legacy Xtream endpoints still use it. HTTP does **not** encrypt credentials or media in transit. Use HTTPS endpoints whenever the provider supports them.
- No VPN, proxy rotation, geoblock bypass, domain hopping, or traffic obfuscation is included. The player cannot guarantee that an app, server, or content source will be available in every country.
- Do not embed a permanent username/password in source code or distribute an APK containing someone else's credentials.

## Casting boundary

The Cast button transfers the current media stream to a Chromecast-compatible receiver. This is **media casting**, not full-phone screen mirroring. The receiver must be able to reach the stream URL and support its format; some provider-specific TS streams, HTTP-only endpoints, or streams requiring custom request headers may not work on a Cast receiver. The Mirror shortcut only opens Android Cast settings; the operating system/device must provide and start full-screen mirroring. The player does not implement its own screen-capture/encoding transport.

## Current implementation boundary

This archive is a development source build, not a signed production APK. XML resources and pure Kotlin catalogue/parser checks passed in this workspace. The Gradle wrapper could not download Gradle 8.13 because DNS resolution for services.gradle.org is unavailable here, and no Android SDK is installed, so full Android compilation and physical-device validation have not been completed here. The GitHub Actions workflow is configured to run unit tests before assembling the debug APK after the changes are pushed. See `docs/IMPLEMENTATION_STATUS.md` and `docs/PHASE3_IMPLEMENTATION_REPORT.md` for the exact checklist and Phase 3 limitations.

## Build an APK without a computer (GitHub Actions)

This repository includes `.github/workflows/android-apk.yml`. After the source is pushed to a private GitHub repository on the `main` branch, GitHub Actions builds an installable **debug APK** in the cloud. No Android Studio or Android SDK is required on the phone.

1. Push the project to a private GitHub repository with the default branch named `main`.
2. Open the repository on GitHub and select **Actions**.
3. Open **Build GOLDEN IPTV APK** and wait for the workflow to finish successfully.
4. Open the completed run and download the `GOLDEN-IPTV-debug-APK` artifact.
5. Extract the ZIP artifact and install the APK on the Android device.

The debug APK is for installation and testing. It is not a production-signed release for Play Store distribution. The workflow does not contain IPTV credentials or media URLs.
