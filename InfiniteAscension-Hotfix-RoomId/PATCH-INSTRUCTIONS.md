# Infinite Ascension — Hotfix RoomId import

## Root cause
`RoomId` is declared in `core:common` with package:
`com.infiniteascension.core.common`

`MainActivity.kt` imported it from the wrong package (`core.domain.base`). This caused the unresolved reference at both the import declaration and the `RoomId(...)` construction site.

## Apply
Replace exactly this file in the repository:

`app/src/main/java/com/infiniteascension/game/MainActivity.kt`

No other file needs to change. Do not create a second `RoomId` class and do not modify Domain or Common modules.

## One-line correction
```kotlin
import com.infiniteascension.core.common.RoomId
```

Then commit and rerun GitHub Actions.
