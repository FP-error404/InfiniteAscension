# Infinite Ascension

Native Android 2D base-management, gacha RPG and dungeon-survival game.
Current milestone: [Gameplay Expansion v0.7](docs/GAMEPLAY_EXPANSION_V0_7.md) (app version 0.7.0),
built on [Interior Gameplay v1.1](docs/INTERIOR_GAMEPLAY_V1_1.md) and
[Playable Base World v1.0](docs/PLAYABLE_BASE_WORLD_V1.md).
Hero condition, training and relationships are described in [Hero Life M3](docs/HERO_LIFE_M3.md).

Gameplay loop: Lobby → reception desk → mission → preparation → Floor 01 battle → reward →
Lobby. Winning levels the Hero and opens the Training Room.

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
| `core:domain` | pure Kotlin rules: Hero and levelling, combat, floors, unlocks, equipment, Room, resources, player position, collision |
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

## Hero location

Every Hero has exactly one `HeroLocation`, separate from `HeroActivityState`. The base world and
each interior draw only the Heroes at their own location; the roster lists everyone. An idle Hero
is moved from the Hero detail screen (`MoveHeroUseCase`). Details and acceptance criteria:
[Hero Presence v0.8](docs/HERO_PRESENCE_V0_8.md).

## Living base

Heroes walk, look around, use facilities, rest and pass through doors on their own. The
behaviour is a deterministic simulation in `core:domain/life`; the views only draw it. Details:
[Living Base World v0.9](docs/LIVING_BASE_V0_9.md).

## Controls

- **Joystick (bottom left):** walk in eight directions, outside and in every room. Release to stop.
- **INTERACT (inside a room):** appears only next to an object; tapping that object also works.
- **ROSTER (inside a room):** opens the full Hero roster. The player cannot walk while it is open.
- **Reception desk → INTERACT:** mission selection. Back steps out again.
- **In battle:** ATTACK, POWER STRIKE (every third round), GUARD, RETREAT (asks first).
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
| `LOCKED` | the unlock requirement and progress |
| `BUILDING` | "Construction is in progress." |
| `DISABLED` | "This building is disabled." |

`UPGRADING` rooms stay open because the domain lets them keep occupants.

| Interior | Objects and what they show |
| --- | --- |
| Lobby | reception desk (expeditions), roster board (Hero roster and detail) |
| Training | two dummies (room facts), sparring ring (Heroes `TRAINING`) |
| Synthesis | altar (room facts), material table (Material and Essence balances) |
| Blacksmith | forge (room facts), workbench (owned equipment) |
| Recreation | beds (Heroes `RESTING`), lounge (room facts) |
| Summoning | circle (room facts, tickets), altar (entry point for future summoning) |

The world view stays alive underneath an
interior, so leaving returns to the same place. Each room remembers its own player position.

A fresh install has only the Lobby `ACTIVE`. The Training Room opens after Floor 01; the other
unlock rules are listed in the milestone document. **Debug builds
only:** open MASTER and tap `DEV: OPEN ALL ROOMS` to test the other five rooms. The switch is
held in memory and writes nothing to the database.

## Assets

All art is original pixel art under `app/src/main/assets/game/`; `manifest.json` describes
sizes, anchors, placement and collision.

| Path | Contents |
| --- | --- |
| `characters/mc.png` | player sheet, 24×32 frames, rows down/left/right/up, 4 idle + 6 walk columns |
| `characters/hero_idle.png` | Hero idle animation |
| `interiors/*.png` | six 800×450 room backgrounds with their furniture |
| `interiors/*_front.png` | furniture cut-outs drawn over characters standing behind them |
| `battle/` | Floor 01 arena, Hero and monster sprite sheets, mission art |
| `ui/icons.png` | 16×16 icon atlas |
| `ui/joystick_base.png`, `ui/joystick_knob.png` | virtual joystick |
| `terrain/`, `buildings/`, `decorations/`, `fx/` | the approved Base World v1.0 art |

The new art is generated deterministically (Python 3 with Pillow):

```
python3 tools/art/generate_mc.py
python3 tools/art/generate_interiors.py
python3 tools/art/generate_interior_layout.py   # run after the backgrounds
python3 tools/art/generate_battle.py            # battle art and its manifest entries
```

Room collision, hotspots and cut-outs are defined in `generate_interior_layout.py` and written to
the manifest, so edit them there.

## Database migration

| Version | Migration | Adds |
| --- | --- | --- |
| 2 | `MIGRATION_1_2` | `player_base_state` |
| 3 | `MIGRATION_2_3` | `interior_player_positions`, one row per room |
| 4 | `MIGRATION_3_4` | `hero_stats`, `hero_recovery`, `floor_progress`, `equipment_items`, `expeditions`, `expedition_members` |
| 5 | `MIGRATION_4_5` | `heroes.location`, filled from each Hero's activity and life state |
| 6 | `MIGRATION_5_6` | `hero_positions` |
| 7 | `MIGRATION_6_7` | `hero_training`, `hero_relationships` |

All are additive (new tables, indices or a column). There is no destructive fallback. `MigrationTest` upgrades old
databases with the production factory and checks that the data is still there.

Room writes the schema JSON to `core/data/schemas/` during a build (CI uploads it). Commit it
after the first successful build.
