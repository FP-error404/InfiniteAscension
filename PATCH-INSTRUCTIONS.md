# Infinite Ascension — Robolectric SDK Compatibility Hotfix

## Root cause
`GameDatabaseTest.kt` requests Robolectric SDK 36 while GitHub Actions runs JDK 17. Robolectric's Android SDK 36 runtime requires Java 21, so the test runner throws `UnsupportedOperationException` before executing the database tests.

## Fix
Replace only:
`core/data/src/test/kotlin/com/infiniteascension/core/data/GameDatabaseTest.kt`

The patch changes:
`@Config(sdk = [36])`
to:
`@Config(sdk = [35])`

This keeps CI on JDK 17 and runs the Room tests against Android API 35. The app can continue compiling against SDK 36; this only selects the runtime API used by this Robolectric test class.

## Apply
1. Extract this ZIP at the repository root.
2. Replace only the listed `GameDatabaseTest.kt` file.
3. Commit and push to `main`.
4. Run GitHub Actions.

Do not change other files for this fix.
