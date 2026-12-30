# Infinite Ascension — M01 Landscape + Domain Foundation

This ZIP contains only the files added or replaced for the approved M01 scope.
It deliberately does not include or replace `README.md` or `.gitignore`.

## Apply to the existing repository

1. Extract this ZIP.
2. Upload/copy its contents into the repository root, preserving the directory structure.
3. Allow replacement only for the listed existing files:
   - `settings.gradle.kts`
   - `build.gradle.kts`
   - `app/build.gradle.kts`
   - `app/src/main/AndroidManifest.xml`
   - `app/src/main/java/com/infiniteascension/game/MainActivity.kt`
   - `.github/workflows/android.yml`
4. Add the new `core/` module files and their tests.
5. Do not replace `README.md`, `.gitignore`, `styles.xml`, `proguard-rules.pro`, or Gradle wrapper files.
6. Commit to `main` and check the Android CI workflow.

## What this patch adds

- Landscape-only activity orientation.
- Horizontal Compose base-dashboard shell with a Canvas background.
- `:core:common` typed identifiers.
- `:core:domain` Hero state model, immutable resource wallet, and room capacity model.
- JVM unit tests for identifiers, Hero transitions, resource rules, and room capacity.
- CI steps that execute all current unit-test tasks.

## Build expectations

- Android APK: `gradle :app:assembleDebug`
- Tests: `gradle :app:testDebugUnitTest :core:common:test :core:domain:test`

The patch has not been built in this environment. GitHub Actions is the verification step after it is applied.
