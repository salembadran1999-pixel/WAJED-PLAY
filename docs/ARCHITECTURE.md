# Architecture

## Layers

- **UI:** Jetpack Compose screens; responsive dark/gold layouts; focusable controls for TV remotes; fixed non-vertically-scrolling cinematic login.
- **ViewModel:** connection state, active library, current selection, and navigation state.
- **Repository:** source selection, Xtream/M3U data access, favourites and progress persistence.
- **Data sources:** Xtream `player_api.php` (retaining category IDs and response order), M3U parser/client (retaining first-seen group order), XMLTV parser.
- **Playback:** AndroidX Media3 ExoPlayer with HLS and DASH modules.
- **Local persistence:** Room for favourites/progress; Android Keystore AES-GCM for saved connection and URL secrets.

## Xtream flow

1. User enters server, username and password.
2. App calls `player_api.php` without an `action` to validate the standard account.
3. App loads live/VOD/series categories and stream catalogues in parallel.
4. A live or movie item creates a stream URL using the corresponding standard path (`live`, `movie`).
5. Selecting a series calls `get_series_info`; episodes are played through the `series` path.

## M3U flow

1. App fetches the user-provided playlist URL.
2. `M3uParser` reads `#EXTINF` metadata and its following stream URL.
3. `tvg-id`, `tvg-logo` and `group-title` are retained in each entry.
4. Entries are presented as live items or VOD items when the group label clearly indicates Movies/VOD/Films.

## Reliability principles

- Network calls use bounded connect/read/call timeouts and OkHttp retry-on-connection-failure.
- The UI reports API/network errors without silently substituting a different source.
- Media3 handles supported adaptive formats and device MediaCodec decoding.
- Future failover must use user-configured, authorized alternate endpoints and should never silently route around legal/geographic restrictions.

## Profiles, sources and local state (0.2.0)

- Saved Xtream and M3U sources are serialized into an encrypted vault payload. A legacy single `active_source` entry is migrated into the saved-source list on first read.
- Local profiles are stored in the encrypted vault. Favourite keys and watch-progress keys are scoped by profile; the `default` profile deliberately retains the v0.1.0 key format so existing favourites and resume positions remain available.
- Room schema v2 adds profile identifiers and the metadata required to render Watch History. `MIGRATION_1_2` preserves the original v1 tables and rows.
- Watch History reconstructs media items from metadata stored with progress. Stream URLs and source identifiers remain encrypted at rest.
- XMLTV data is presented in a channel-oriented EPG view with current programme progress and upcoming programmes. Xtream users may supply an XMLTV URL in the login form; M3U users may supply it alongside the playlist URL.
- The Home dashboard is a presentation layer over the current catalogue, profile-scoped watch history and favourites. It does not introduce a separate content backend.

## Category ordering (Phase 1)

- Xtream category IDs are retained on media items, and the zero-based position in each `get_*_categories` response is retained as `categoryOrder`.
- M3U group titles receive a stable playlist-local category identity and their first-seen order.
- The UI groups categories by identity rather than display name, so two provider categories with the same name are not silently merged.
- The sidebar sorts by source order and uses first-seen order only as a stable fallback; it does not alphabetize provider categories.

## Playback preferences and portable backup (0.4.0)

- Default video resize mode, subtitle visibility/language and preferred audio language are stored in a local non-secret preference file and applied to Media3 when playback starts.
- Player controls are rendered by Compose over a `PlayerView` surface. Media3 remains responsible for decoding, adaptive playback, tracks and CastPlayer routing.
- Portable backups contain saved Xtream/M3U sources and local profile names. The export is encrypted with a user passphrase using PBKDF2-derived AES-GCM before it is written to a document URI.
- On restore, the payload is decrypted in memory and written back through `CredentialVault`, which re-encrypts it with the Android Keystore key. The backup deliberately excludes Room favourites/watch progress and the device-local parental PIN.
