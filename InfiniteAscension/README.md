# Infinite Ascension

Native Android 2D base-management, gacha RPG, and dungeon-survival game.

## M01 — Project Foundation

This milestone establishes a buildable Android application before gameplay systems are added.

- Package: `com.infiniteascension.game`
- Language: Kotlin
- UI: Jetpack Compose
- Minimum Android: 11 (API 30)
- Build: Gradle 8.13 + GitHub Actions

## Build

With Gradle 8.13 and Android SDK 36 installed:

```bash
gradle :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.
