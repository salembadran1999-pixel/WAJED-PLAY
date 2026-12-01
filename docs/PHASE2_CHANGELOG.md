# GOLDEN IPTV 0.3.0 — Phase 2 changelog

## Interface
- Wide-screen login is now a two-panel composition: brand/feature panel on the left and the source connection form on the right.
- Phone/compact login retains a compact layout and the existing Xtream/M3U workflows.
- Category sidebar now has a local filter field; the provider's category order and category identity are preserved.

## Home catalogue
- `MediaItem` now carries `catalogueTimestampMs` (epoch milliseconds).
- Xtream VOD/series items read `added`, falling back to `last_modified`.
- M3U entries read numeric `added`, `date`, `tvg-date`, or `last-modified` metadata when present.
- Home movie and series shelves sort known provider timestamps newest-first; items with no date remain stable in source order. The app does not invent dates.

## Playback
- Player can switch between Fit, Fill and Zoom.
- Added immersive full screen and Android Picture-in-Picture.
- Added Media3 CastPlayer and a Cast route picker to transfer compatible media to a Chromecast-compatible receiver.
- Added a Mirror shortcut that opens Android Cast settings when the system exposes that screen. Actual screen mirroring remains controlled by Android and device support.

## Important limitation
- The Cast implementation transfers the current stream; it does not mirror the entire Android phone display. Full-screen mirroring is an Android/device OS feature.
- The receiving TV must be able to access the stream URL and support its format. Certain raw TS, HTTP-only, or custom-header streams may not cast.

## Verification state
- Source files and XML resources were updated.
- Unit tests were added for newest-first ordering.
- Full Gradle build, tests, APK packaging and device validation remain pending because this workspace does not have an Android SDK/Gradle installation.
