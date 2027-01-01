# Milestone 1: Hero Presence

Database schema 5. App version unchanged (0.7.0).

## Bug

`WorldHeroes.kt` and `InteriorContent.kt` both picked Heroes by `activityState == AVAILABLE`, so
one Hero row was drawn in the base world and in the Lobby at the same time.

## Rules

- `HeroActivityState` says what a Hero does; `HeroLocation` says where the Hero is.
- One column (`heroes.location`), so two places at once cannot be stored.
- DEAD means location NONE. EXPEDITION activity and EXPEDITION location always go together.
- A new Hero and a returning Hero are in the Lobby.
- A beaten Hero rests in the Recreation Room, or in the Lobby while that room is closed.
- Only an AVAILABLE Hero can be moved, only to the yard or an open room.

## Acceptance criteria

| Criterion | Test |
| --- | --- |
| Arlen is drawn once | `InteriorContentTest.aHeroIsDrawnInExactlyTheSceneTheyAreIn` |
| Arlen starts in the Lobby, roster of one | `HeroLocationPersistenceTest.arlenStartsOnceInTheLobby` |
| Master is in the base world and not a Hero | unchanged; player state is separate from `heroes` |
| No Hero in the wrong scene, none on expedition or dead | `WorldHeroPlacementTest.onlyBaseWorldHeroesAreDrawnOutside` |
| A move is saved, reopening adds no copy | `HeroLocationPersistenceTest.aMoveSurvivesReopeningAndSeedingAgainAddsNoCopy` |
| A failed move changes nothing | `HeroLocationPersistenceTest.aFailedTransactionLeavesTheHeroWhereTheyWere` |
| Old saves migrate | `MigrationTest` |

## Device checklist

- [ ] Install over 0.7.0: Heroes, rooms, resources and positions are kept.
- [ ] New game: Arlen is only in the Lobby, the roster shows one Hero.
- [ ] Hero detail, MOVE TO BASE YARD: Arlen leaves the Lobby and stands outside.
- [ ] Close and reopen the app: Arlen is still outside, once.
- [ ] Start Floor 01 and background the app: Arlen is nowhere in the base.

## Notes

- The debug switch `DEV: OPEN ALL ROOMS` is in memory only, so rooms opened that way are not
  move destinations.
