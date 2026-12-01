# Implementation status — 0.6.0

This is a development build. The checkboxes below distinguish source implementation from device validation; a feature is not considered release-verified until it passes the phone and Android TV test matrix.

## Implemented in source

- [x] Phase 3 GOLDEN login refinement: responsive split brand/form, crown vector, quality badges and distinct primary/secondary actions.
- [x] Home header with clock/date, search, notification empty state and parental-lock shortcut.
- [x] Featured content carousel with manual navigation, indicators and timed rotation.
- [x] Latest Additions shelf based only on provider-supplied added/modified timestamps.
- [x] Dedicated live-channel rows with logo fallback, current EPG title, favourite action and play action.
- [x] Compose player overlay with play/pause, 10-second seeking, progress, lock, Fit/Fill/Zoom/Original, fullscreen, PiP and Media3 audio/subtitle track dialogs.
- [x] Persistent playback preferences for resize mode, audio language and subtitle language/visibility.
- [x] Eight-section settings hub with source management, player, subtitle, audio, parental, backup, interface and general settings.
- [x] Passphrase-encrypted source/profile backup export and restore; backup excludes favourites, watch history and parental PIN.

- [x] Native Kotlin + Jetpack Compose application structure and pinned Gradle dependencies.
- [x] Responsive login: premium split-panel brand and form layout on wide displays; compact no-scroll layout on phones; Xtream/M3U modes, optional XMLTV, password visibility, saved sources and connection test.
- [x] Xtream standard-account authentication and catalogue API calls.
- [x] Live TV, VOD and series catalogue parsing with custom GOLDEN dark/gold navigation shell and category sidebar.
- [x] M3U parser retains `tvg-id`, `tvg-logo`, `group-title` and classifies Live / Movies / Series from playlist metadata.
- [x] Series episode retrieval through `get_series_info`, grouped by season in the series screen.
- [x] XMLTV download and programme parsing; EPG screen shows channel rows, current programme, progress and upcoming programmes.
- [x] Media3 player with HLS/DASH modules, retry control, Fit/Fill/Zoom sizing, immersive full screen and Picture-in-Picture.
- [x] Media3 CastPlayer integration with Cast route picker and OS output-switcher configuration.
- [x] Mirror shortcut opens Android Cast settings when that system screen is available; actual full-screen mirroring remains OS/device controlled.
- [x] Room favourites and watch-progress storage; profile-scoped favourites and history, encrypted stream URL persistence, resume-position retrieval and database migration from schema v1 to v2.
- [x] Watch History screen with resume, remove-one and clear-history actions.
- [x] Encrypted multi-source storage for Xtream and M3U accounts using AES-256-GCM and Android Keystore; legacy single-source preferences are migrated on read.
- [x] Multiple local profiles; favourites and watch history are isolated by profile.
- [x] PIN-based parental controls using salted PBKDF2 hash verification; restricted categories are hidden until unlocked and re-lock on app background.
- [x] Settings screen for saved-source selection/removal and parental control configuration.
- [x] GOLDEN Home dashboard with featured item, Continue Watching and horizontal Movies / Series / Live shelves; movie and series items are sorted by provider-added/last-modified timestamp when available.
- [x] Category navigation includes a searchable filter while preserving provider category order.
- [x] Back handling: player → series → section → Home → exit confirmation.
- [x] Landscape orientation, Android TV launcher category and touch-screen optional feature declaration.
- [x] Arabic and English resource strings.
- [x] M3U parser unit tests including content-type classification.
- [x] GitHub Actions workflow runs unit tests before building the debug APK and uses current v5 checkout/setup-java/upload-artifact actions.

## Required before release

- [ ] Full Gradle sync, unit test run and APK build in GitHub Actions after the 0.4.0 patch is applied and pushed.
- [ ] Physical Android phone validation: login, saved sources, profiles, parental PIN, category browsing, EPG, history, playback, Back navigation and process recreation.
- [ ] Android TV validation: D-pad focus order, focus visibility, overscan and 720p/1080p/4K layouts.
- [ ] Validate Xtream responses against the actual provider/XUI One account and server configuration.
- [ ] Validate HTTP and HTTPS playback on multiple Android versions.
- [ ] Validate XMLTV timezone offsets, large EPG feeds and matching by `tvg-id` / `epg_channel_id`.
- [ ] Validate Room v1→v2 migration using an installed v0.1.0 database containing favourites and playback progress.
- [ ] Add playlist file import, scheduled refresh and advanced sorting options.
- [ ] Add richer movie/series detail pages, artwork fallbacks and next-episode autoplay.
- [ ] Performance pass: profile memory, startup, image loading, large catalogues, network retry/backoff and player buffering. This remains intentionally scheduled after functional completion.
- [ ] Accessibility review, privacy policy, production signing key and release APK/AAB.

## Phase 2 changes in the current source patch

- [x] Rebuild the login screen as a split brand/form composition on wide screens while retaining a compact phone layout.
- [x] Add searchable category filtering without changing the source-defined category order.
- [x] Preserve Xtream `added` / `last_modified` timestamps and numeric M3U added/date metadata in the media model.
- [x] Add stable newest-first ordering tests; undated entries remain in source order after dated entries.
- [x] Add Media3 CastPlayer with a route picker; casting requires a receiver-compatible URL and stream format.
- [x] Add player Fit / Fill / Zoom modes, immersive full screen and Picture-in-Picture.
- [x] Add an Android Cast settings shortcut for devices that expose the system screen-casting page.

## Phase 1 changes in the current source patch

- [x] Replace the alphabetical category sort with stable source-order category grouping.
- [x] Preserve Xtream category IDs and zero-based response order on each media item.
- [x] Preserve M3U group first-seen order and use a stable playlist group identity.
- [x] Add pure Kotlin category-ordering unit tests for provider order, duplicate display names and fallback order.
- [x] Replace the login screen's vertical scrolling with a responsive fixed layout, optional EPG disclosure and saved-source dropdown.
- [x] Unify the main theme and login accents around the custom GOLDEN black-and-gold palette.

## Test boundary

The current source snapshot has not yet been compiled as an Android app in this workspace because no Android SDK or configured Gradle installation is available. XML resources and source-level checks are being run here; the full Gradle unit-test/build and real phone/TV casting checks remain release gates. GitHub Actions is configured to run `testDebugUnitTest` and then `assembleDebug` after the source is pushed.


## Phase 3 validation notes

- Android XML resources, including `locales_config.xml`, were parsed successfully.
- Pure Kotlin checks passed for recency ordering, provider category order/counts, M3U metadata parsing and content classification (8 assertions).
- `./gradlew --no-daemon testDebugUnitTest` was attempted, but the wrapper could not resolve `services.gradle.org` (DNS error); no Android SDK is installed in this workspace.
- Do not mark 0.4.0 release-ready until GitHub Actions passes and the physical phone/Android TV matrix is completed.
- The exact Phase 3 implementation and limitations are documented in `docs/PHASE3_IMPLEMENTATION_REPORT.md`.


## GOLDEN 0.6.0 login performance update

- [x] Arabic and English GOLDEN login strings and localized activation/API errors.
- [x] Login progress messages for subscription validation, catalogue loading and backup failover.
- [x] Remove the forced landscape lock so phones can use portrait layouts while Android TV remains landscape by device default.
- [x] Avoid duplicate Xtream authentication after the Host Manager `resolve` endpoint has already authenticated the exact credentials and selected host.
- [x] Increase same-host concurrent catalogue request capacity to avoid the sixth request being queued behind OkHttp's default per-host dispatcher limit.
- [x] Tune Xtream HTTP timeouts and connection pooling for concurrent catalogue retrieval.
- [x] Add an optimized Host Manager API endpoint variant that checks assigned hosts in small parallel batches while preserving configured priority when choosing among successful hosts.
- [ ] Deploy the API endpoint patch to the live IIS server after comparing it with the current `api/index.php` and taking a server-side backup.
- [ ] Run GitHub Actions unit tests and assembleDebug.
- [ ] Measure real login duration on primary and backup hosts using representative accounts.

## Favorites performance fix (2026-11-28)
- Favorites tab now renders the saved favorites emitted by Room directly instead of filtering and hashing the entire loaded catalogue on each `visibleItems()` call.
- Favorite mutations still update the UI optimistically and are persisted on `Dispatchers.IO`.
- Added `itemId` to favorite records so saved series retain their provider ID and can reopen their episode list.
- Added Room migration 2→3; existing favorites are retained. Legacy rows created before this update have no stored provider item ID and use the legacy media key as a fallback ID.
- Build verification remains pending because the environment cannot resolve `services.gradle.org` to download the pinned Gradle 8.13 distribution.
