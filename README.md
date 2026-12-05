# WAJED PLAY

Android IPTV/media player built with Kotlin, Jetpack Compose and Media3.

## Brand identity

- Brand name: WAJED PLAY / واجد بلاي
- Slogan: مع واجد كل شيء واجد
- Primary: Neon violet `#B52CFF`
- Secondary: Orange `#FF8A00`
- Base: Deep black `#050308`
- Logo: `app/src/main/res/drawable-nodpi/wajed_brand_mark.png`

## Build

```bash
./gradlew testDebugUnitTest assembleDebug
```

The GitHub Actions workflow builds and uploads the debug APK when pushed to `main` or `development`, or when manually dispatched.

## Important integration note

The Android application ID is `com.wajedplay.player`; the internal Kotlin namespace remains `com.goldeniptv.player` for compatibility in this development line. WAJED PLAY intentionally shares the existing GOLDEN Host Manager backend and subscription records. Its app ID, user-facing branding, build identity, and app-specific configuration remain WAJED-specific. The shared backend URLs are intentionally unchanged.
