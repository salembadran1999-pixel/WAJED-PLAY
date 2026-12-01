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

The Android application ID is `com.wajedplay.player`. The existing API integration still points to the current GOLDEN Host Manager endpoints configured in `app/build.gradle.kts`; keep these endpoints unchanged unless the WAJED PLAY backend has been migrated and verified.
