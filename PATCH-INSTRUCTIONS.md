# Infinite Ascension — M01-C + Immersive Landscape Patch

This is an incremental patch for the repository after the M01-A.1 + M01-B patch has been merged.

## What this patch changes

1. Makes the game immersive fullscreen in landscape:
   - hides status and navigation bars;
   - uses transient system bars when the player swipes from an edge;
   - re-applies immersive mode after resume/focus changes;
   - allows drawing into landscape display-cutout edges while retaining cutout padding for interactive content.
2. Adds `:core:application` repository ports.
3. Adds `:core:data` using Room 2.8.5 and KSP 2.3.15.
4. Persists Hero aggregates, base rooms, and resource wallet snapshots.
5. Seeds the existing dashboard resource values and six room states only when the database is empty.
6. Adds Robolectric Room database tests.
7. Expands GitHub Actions to test all modules and upload the generated Room schema.

## Apply to GitHub

Extract this ZIP and upload/merge its contents into the repository root. Allow replacement only for these existing paths:

- `.github/workflows/android.yml`
- `settings.gradle.kts`
- `build.gradle.kts`
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/infiniteascension/game/MainActivity.kt`

Add the remaining new files and directories exactly as shown in the ZIP. Keep `README.md`, `.gitignore`, `gradle.properties`, the Gradle wrapper files, existing style resources, and the existing `core:common` / `core:domain` source files unchanged.

## Important notes

- Room starts at schema version 1. There is no previous Room database in this app, so there is no historical migration to run yet. Do not add `fallbackToDestructiveMigration()`.
- The first successful CI build generates `core/data/schemas/`. The workflow uploads this folder as `infinite-ascension-room-schema-v1`; download and commit the generated schema JSON back to `core/data/schemas/` after CI succeeds.
- This patch creates the stable debug signing key cache for future builds. Since the APK already installed from the earlier M01-B workflow may have a different ephemeral debug key, uninstall that older APK once if Android rejects the update with a signature mismatch. After the first successful M01-C workflow, later APK updates should keep the cached key as long as the GitHub Actions cache remains available.
- Gold 12,500, Crystal 250, and Ticket 3 are development starter values carried over from the existing dashboard. They are not final game economy balance decisions.
- The six room capacities are initialized to 0 as placeholders. Capacity values remain unbalanced and must be decided before room assignment gameplay is implemented.
- Android may temporarily reveal system bars when the player swipes from a screen edge. This is expected immersive-mode behavior; the bars auto-hide again.
- Do not delete or recreate app data during the smoke test. Persistence must be verified by closing/reopening the app and checking the same balances and room statuses.

## Validation expected

GitHub Actions should:

1. Build `:app:assembleDebug`.
2. Run unit tests in `core:common`, `core:domain`, `core:application`, `core:data`, and `app`.
3. Upload `infinite-ascension-debug-apk`.
4. Upload `infinite-ascension-room-schema-v1`.
