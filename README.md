# Infinite Ascension

Native Android 2D base-management, gacha RPG and dungeon-survival game.
Current milestone: [Playable Base World v1.0](docs/PLAYABLE_BASE_WORLD_V1.md) (app version 0.5.0).

- Package: `com.infiniteascension.game`
- Kotlin, Jetpack Compose for HUD and screens, Android `Canvas` for the world and interiors
- Room for local-first persistence
- Android 11 (API 30) or newer, landscape, immersive fullscreen

## Build

Requires JDK 17 and Android SDK 36. The Gradle Wrapper (Gradle 8.13) is in the repository.

```
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease      # unsigned
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Test

```
./gradlew :core:common:test :core:domain:test :core:application:test \
          :core:data:testDebugUnitTest :app:testDebugUnitTest
```

Room and migration tests run on Robolectric. GitHub Actions (`.github/workflows/android.yml`)
runs the debug build, all tests and the release build.

## Architecture

| Module | Contains |
| --- | --- |
| `core:common` | ids and shared types |
| `core:domain` | pure Kotlin rules: Hero, Room, resources, player position, directions, collision |
| `core:application` | repository interfaces and use cases, movement controller, player session, building interaction |
| `core:data` | Room entities, DAOs, migrations, repositories |
| `app` | Activity, Compose HUD and interiors, native world renderer, assets |

Input flows one way:

```
joystick → PlayerSession → PlayerMovementController → CollisionWorld
                        └→ PlayerStateSaver → PlayerBaseRepository → Room
```

Rendering only reads presentation state. `WorldRenderer` never touches a DAO or changes a
domain object.

## Controls

- **Joystick (bottom left):** walk in eight directions. Release to stop.
- **Tap a building:** enter it when it is open, otherwise see why it is closed.
- **Tap a Hero:** open that Hero's details.
- A second finger can tap buildings and buttons while the first one is walking.
- **Back (button or system gesture):** close details, then leave the interior.

## Player character

The player character is not a Hero. It is never picked from the roster and moving it never
changes any `HeroActivityState`.

- State: world X, world Y, facing (`UP`, `DOWN`, `LEFT`, `RIGHT`) and movement (`IDLE`, `WALKING`).
- Speed is 84 world units per second on a fixed 60 Hz step, so it does not depend on frame rate.
  Diagonals are normalized.
- A diagonal keeps the current facing when it is one of its two parts, otherwise it faces sideways.
- The position is saved when a walk ends, when a building is entered, when the app is paused,
  and every two seconds of a long walk. It is restored as `IDLE`.
- The frame loop runs only while the character is walking.

## Collision

Three shapes are kept apart in `app/src/main/assets/game/manifest.json`:

- **visual:** the sprite itself
- **tap:** `buildings[].hitArea`
- **collision:** `buildings[].collision` and `propCollision`, the ground footprint only

`walkable` limits the area the player can reach and `playerBody` is the footprint around the
feet. `CollisionWorld` sweeps each axis separately, so the player slides along walls and cannot
tunnel through them. A saved position that ends up inside an object is moved to the nearest free
spot.

A character behind a tall building is drawn behind it, with a faint copy of the player on top
so it stays findable.

## Buildings and interiors

| Room status | Tap result |
| --- | --- |
| `ACTIVE`, `UPGRADING` | opens the interior |
| `LOCKED` | "This building is locked." |
| `BUILDING` | "Construction is in progress." |
| `DISABLED` | "This building is disabled." |

`UPGRADING` rooms stay open because the domain lets them keep occupants.

| Interior | Shows |
| --- | --- |
| Lobby | the whole roster and Hero details; available Heroes in the hall |
| Training | Heroes currently `TRAINING` |
| Synthesis | the synthesis table; no crafting yet |
| Blacksmith | the forge and empty, inactive equipment slots |
| Recreation | Heroes currently `RESTING` |
| Summoning | the summoning circle and the real Summon Ticket balance; no gacha yet |

The world view stays alive underneath an interior, so leaving returns to the same place.

A fresh install has only the Lobby `ACTIVE` (the other five are `LOCKED`). No unlock rule or
cost exists yet, so the other interiors cannot be reached in normal play in this milestone.

## Assets

All art is original pixel art under `app/src/main/assets/game/`; `manifest.json` describes
sizes, anchors, placement and collision.

| Path | Contents |
| --- | --- |
| `characters/mc.png` | player sheet, 24×32 frames, rows down/left/right/up, 4 idle + 6 walk columns |
| `characters/hero_idle.png` | Hero idle animation |
| `interiors/*.png` | six 800×450 room backgrounds with their furniture |
| `ui/joystick_base.png`, `ui/joystick_knob.png` | virtual joystick |
| `terrain/`, `buildings/`, `decorations/`, `fx/` | the approved Base World v1.0 art |

The new art is generated deterministically (Python 3 with Pillow):

```
python3 tools/art/generate_mc.py
python3 tools/art/generate_interiors.py
```

## Database migration

Schema version 2 adds one table, `player_base_state`, through `MIGRATION_1_2`. The migration
only creates that table; existing Heroes, rooms, resources and triggers are untouched. There is
no destructive fallback. `MigrationTest` builds a version 1 database, upgrades it with the
production factory and checks that the data is still there.

Room writes the schema JSON to `core/data/schemas/` during a build. Commit it after the first
successful build.
