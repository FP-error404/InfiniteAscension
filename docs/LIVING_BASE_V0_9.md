# Milestone 2: Living Base World

Database schema 6.

## Acceptance criteria

1. An idle Hero idles, looks around, walks and uses facilities in the yard and in rooms.
2. An idle Hero now and then leaves through a door and appears in the next place. The change is
   written through `MoveHeroUseCase`; the simulation itself writes nothing.
3. Only open rooms are visited. Expedition and dead Heroes are never simulated.
4. A Hero never walks through walls, buildings or furniture.
5. Two Heroes never choose the same standing place. They may pass each other while walking.
6. A resting, injured or exhausted Hero rests; a training Hero trains. Neither wanders off.
7. Personality traits change pauses, choices and destinations.
8. A Hero moved by the player stays in the chosen place for at least three minutes.
9. Positions survive closing the app. A stored position is used only if it matches the Hero's
   current location and is still free floor.
10. Same input and seed give the same behaviour. The simulation stops while not visible.

## Design

- `core:domain/life`: `AmbientSimulation` (fixed 1/30 s tick), `PathFinder`, `Scene`.
- `core:application`: `HeroPositionRepository`, `SaveHeroPositionsUseCase`.
- `core:data`: table `hero_positions` (`MIGRATION_5_6`), one row per Hero.
- `app`: `HeroScenes` builds floors from the manifest; `HeroLifeViewModel` runs the clock and
  publishes actors; the Canvas views only draw them.

## Device checklist

- [ ] New game: Arlen starts in the Lobby, then walks around it.
- [ ] Wait a few minutes: Arlen leaves by the door and shows up in the yard, and comes back.
- [ ] Arlen never crosses furniture or a building.
- [ ] Close and reopen: Arlen is where you left him.
- [ ] After losing Floor 01, Arlen stays put with a resting mark.
- [ ] MOVE TO works, and Arlen stays there for a while.
