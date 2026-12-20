# WAJED PLAY performance and reliability review

Reviewed the current feature branch's startup, manual and remote login, source/catalogue acquisition, programme guide, navigation, home ads, search and live/VOD playback paths. Changes intentionally preserve the approved UI, panel advertisements, profiles, parental restrictions, subscription authentication, playback buffers and both player engines.

## Addressed
- Network cancellation now extends through response consumption for Xtream, M3U, XMLTV, panel activation, remote enrolment and ads; switching sessions stops old requests.
- Panel-validated Golden login obtains verified account metadata and the catalogue concurrently, retaining validation. Direct login publishes library results without waiting for guide download; guide results are session-bound.
- Remote playlist delivery with an already opened revision is acknowledged again rather than reloaded; connected polling uses its current interval.
- Xtream stream URLs reuse the parsed base and common path, and large stream mapping checks cancellation.
- Guide timestamps reuse parser-local formatters; selected channel EPG and representative package-logo lookup run on workers.
- Search/filter and name/date sorts run on workers with stale-result isolation, short query debounce, stable ordering and capped home search. The index survives visiting settings unless visibility/sort preferences actually change.
- Live zapping keeps the current queue position and only checks candidates until one is permitted. Hidden categories and parental restrictions remain authoritative.
- Ad feed uses a 15-minute successful cache and short failure backoff; panel still controls campaigns and an empty successful response clears them.
- Alternative playback avoids updating an invisible timeline or a live timeline twice per second, saves real current position, and defers initialization until foreground. Existing native decoder release sequencing and buffer settings preserved.
- Stale account favorite delivery and catalogue refresh are guarded/cancelled.

## Validation
- Kotlin source parsing and host unit suite: 83 passing tests (network cancellation with OkHttp fixture, 80,000-item query, stable ordering, provider catalogue failure/partial behavior, channel wrap/hidden-channel selection, etc.).
- Tests verify correctness, not actual device latency or frame times. No bitrate, DRM or stream server availability guarantees.
- Android APK/AAB build requires full GitHub branch and Google Maven dependencies. Test on real phone, Android TV and low-memory box: startup with saved manual/remote profile, login/logout/restart, failed and reordered remote delivery, 100+ categories, large VOD sorting, ad updates, EPG request cancellation, warm preview to fullscreen, rapid channel navigation, audio/video engine fallback, background/resume, history and favorites, parental restrictions, signed AAB native library checks.
- Measure cold/warm startup, memory, jank, first frame, channel change and back latency before and after on identical devices/streams. Do not publish claimed speed percentages without such measurements.
