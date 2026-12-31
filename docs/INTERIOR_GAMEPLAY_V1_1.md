# Milestone: Interior Gameplay v1.1

App version 0.6.0 (version code 6). Database schema 3.

## Fixed

| Problem | Cause | Fix |
| --- | --- | --- |
| Player could not move indoors | `RoomInteriorView` had no controller or stick input | joystick, frame loop and a `PlayerSession` per room |
| Roster panel always covered the room | fixed 196 dp full-height panel | closed by default, overlay with its own button |
| Rooms were only pictures | no floor, collision or objects in the manifest | walkable area, collision, hotspots and depth cut-outs per room |

## How it fits together

```
joystick → RoomInteriorView → PlayerSession → PlayerMovementController → CollisionWorld
                    │                └→ InteriorPositionStore → InteriorPositionRepository → Room
                    └→ nearestHotspot → INTERACT → InteriorUiState → panel
```

The base world movement classes are reused unchanged.

## Decisions

- **Only the room on screen has a session.** Leaving stops and saves it.
- **A panel owns the input.** Roster, object dialog and Hero detail stop the walk.
- **Depth:** furniture pixels are redrawn over characters standing behind them; a faint copy of
  the player keeps it findable.
- **The floor behind the reception desk is closed** because the desk is taller than the player.
- **Heroes are not obstacles**, as in the base world.
- **Debug-only room switch** (MASTER panel): in memory only, for testing locked rooms.
- **No new rules** for economy, gacha, crafting, equipment or Hero state.

## Device checklist

Nothing below has been run on a device yet.

- [ ] Upgrade over an installed 0.5.0 keeps Heroes, rooms, resources and the base position.
- [ ] In each of the six rooms: walk eight directions, walk around the furniture.
- [ ] Each object shows its brackets and INTERACT, and opens the right panel.
- [ ] Hold the joystick and press INTERACT or ROSTER with a second finger.
- [ ] With a panel open, the player does not move.
- [ ] Back closes Hero detail, then the panel, then leaves the room.
- [ ] Leave a room and return: same position. Close the app and reopen: still the same.
- [ ] Send the app to the background while walking; on return the player is standing still.
- [ ] Check 1366x768 and a small phone in landscape; check a display cutout.
- [ ] Frame rate stays smooth on a low-end device.

## Verification status at hand-over

Run: a Python mirror of the collision rules over the six rooms (free spawn, no cut-off floor,
every hotspot reachable, hero spots free), a heuristic import/bracket check, a whitespace check
and a ZIP extraction check.

Not run: Kotlin compilation, unit tests, migration tests, lint, debug/release builds, CI, any
device or emulator. `3.json` has not been generated.

## Files

```
changed  .github/workflows/android.yml
changed  PATCH-INSTRUCTIONS.md
changed  README.md
changed  app/build.gradle.kts
new      app/src/main/assets/game/interiors/blacksmith_front.png
new      app/src/main/assets/game/interiors/lobby_front.png
new      app/src/main/assets/game/interiors/recreation_front.png
new      app/src/main/assets/game/interiors/summoning_front.png
new      app/src/main/assets/game/interiors/synthesis_front.png
new      app/src/main/assets/game/interiors/training_front.png
changed  app/src/main/assets/game/manifest.json
changed  app/src/main/java/com/infiniteascension/game/InfiniteAscensionApplication.kt
changed  app/src/main/java/com/infiniteascension/game/MainActivity.kt
new      app/src/main/java/com/infiniteascension/game/interior/HotspotKind.kt
new      app/src/main/java/com/infiniteascension/game/interior/InteriorPanels.kt
new      app/src/main/java/com/infiniteascension/game/interior/InteriorUiState.kt
new      app/src/main/java/com/infiniteascension/game/interior/InteriorWorld.kt
changed  app/src/main/java/com/infiniteascension/game/interior/RoomInteriorScreen.kt
changed  app/src/main/java/com/infiniteascension/game/interior/RoomInteriorView.kt
changed  app/src/main/java/com/infiniteascension/game/ui/BaseHud.kt
changed  app/src/main/java/com/infiniteascension/game/ui/BaseWorldViewModel.kt
new      app/src/main/java/com/infiniteascension/game/world/JoystickWidget.kt
changed  app/src/main/java/com/infiniteascension/game/world/WorldManifest.kt
changed  app/src/test/java/com/infiniteascension/game/interior/InteriorContentTest.kt
new      app/src/test/java/com/infiniteascension/game/interior/InteriorLayoutTest.kt
new      app/src/test/java/com/infiniteascension/game/interior/InteriorUiStateTest.kt
new      core/application/src/main/kotlin/com/infiniteascension/core/application/player/InteriorPositionStore.kt
new      core/application/src/main/kotlin/com/infiniteascension/core/application/repository/InteriorPositionRepository.kt
new      core/application/src/test/kotlin/com/infiniteascension/core/application/player/InteriorPositionStoreTest.kt
changed  core/data/src/main/kotlin/com/infiniteascension/core/data/local/GameDatabase.kt
changed  core/data/src/main/kotlin/com/infiniteascension/core/data/local/Migrations.kt
new      core/data/src/main/kotlin/com/infiniteascension/core/data/local/dao/InteriorPositionDao.kt
new      core/data/src/main/kotlin/com/infiniteascension/core/data/local/entity/InteriorPositionEntity.kt
new      core/data/src/main/kotlin/com/infiniteascension/core/data/repository/RoomInteriorPositionRepository.kt
new      core/data/src/test/kotlin/com/infiniteascension/core/data/InteriorPositionPersistenceTest.kt
changed  core/data/src/test/kotlin/com/infiniteascension/core/data/MigrationTest.kt
new      core/domain/src/main/kotlin/com/infiniteascension/core/domain/world/Interaction.kt
new      core/domain/src/test/kotlin/com/infiniteascension/core/domain/world/InteractionTest.kt
new      docs/INTERIOR_GAMEPLAY_V1_1.md
new      tools/art/generate_interior_layout.py
```
