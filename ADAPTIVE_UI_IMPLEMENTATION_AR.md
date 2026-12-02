# WAJED PLAY – Adaptive UI 0.8.0

## Changes
- Removed forced landscape orientation from `MainActivity`.
- Removed the manifest landscape lock so Android can use portrait and landscape naturally.
- Added a compact bottom navigation for narrow/portrait displays.
- Kept the side navigation rail for tablets, landscape phones, and Android TV.
- Added a compact “More” dialog so history, EPG, profiles, settings, and subscription details remain reachable on phones.
- Made media grids use adaptive card widths with tighter spacing on compact screens.
- Kept Leanback launcher intent and optional touchscreen feature declarations for Android TV / TV boxes.
- Incremented app version to 0.8.0 (versionCode 12).

## Device behavior
- Phones: bottom navigation in narrow layouts; orientation follows device/user settings.
- Tablets and wide displays: side navigation; adaptive content grid.
- Android TV: Leanback launcher entry, side navigation, focusable Compose cards and visible focus borders already used by the UI.

## Validation note
Source-level changes were reviewed. A Gradle build could not be completed in this environment because the Gradle distribution host was unreachable. Run `./gradlew testDebugUnitTest assembleDebug` in Termux or GitHub Actions to verify compilation and tests. Android TV remote behavior still requires testing on an emulator or physical TV device.


## WAJED PLAY 0.8.1 – Startup and orientation correction

- Kept the manifest-level landscape orientation so the app opens in the requested horizontal presentation. The existing adaptive Compose layout still adjusts navigation and content sizing for wide phones, tablets and Android TV.
- On startup, the active profile is checked for a complete saved GOLDEN username, password, and activation code. If all are present, the app starts the existing `connectGolden` flow automatically; the existing loading screen is shown while host validation and catalogue loading run. If credentials are missing, the normal profile/login flow remains available.
- Bumped version to 0.8.1 (versionCode 13).

Validation: source changes and patch whitespace were reviewed. A successful Android build and real-device login/orientation test still need to be run by GitHub Actions and on the target device.
