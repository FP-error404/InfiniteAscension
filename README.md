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

Requires JDK 17 and Android SDK 36.

The Gradle Wrapper is not committed yet. Get it from the `gradle-wrapper-8.13` CI artifact, or run `gradle wrapper --gradle-version 8.13`, then commit it. After that:

```
./gradlew :app:assembleDebug
./gradlew :core:common:test :core:domain:test :core:application:test :core:data:testDebugUnitTest :app:testDebugUnitTest
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.
