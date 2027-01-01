# Milestone: Gameplay Expansion v0.7

App version 0.7.0 (version code 7). Database schema 4.

## Flow

```
Lobby → reception desk → missions → preparation → battle → victory / defeat / retreat → Lobby
             roster board → Hero roster → Hero detail (equipment, rest)
```

```
BattleScreen → ExpeditionViewModel → PlayRoundUseCase ──(one transaction)──> Room
                      │                    └→ BattleEngine (pure, seeded)
                      └→ BattleTimeline → BattleView (draws only what the engine reported)
```

## Rules

All numbers live in `core:domain` (`HeroStats.kt`, `Leveling.kt`, `Battle.kt`, `Floors.kt`,
`Equipment.kt`, `FacilityUnlocks.kt`).

| | |
| --- | --- |
| Warrior at level 1 | HP 100, ATK 15, DEF 10, SPD 8 |
| Per level | HP +14, ATK +3, DEF +2, SPD +1 |
| EXP to the next level | round(50 × level^1.5): 50, 141, 260 … (cap 30) |
| Damage | max(1, round((ATK × multiplier − DEF × 0.5) × 0.9…1.1 × 1.5 on a 10% critical)) |
| Power Strike | ×1.8, usable every third round |
| Guard | no attack, damage taken ×0.35 |
| Gloomshard Stalker | HP 106, ATK 18, DEF 4, SPD 6; every third round Shard Rend ×2.1, announced one round ahead |
| First clear | 60 EXP, 120 gold, 5 material, Passage Blade (ATK +4) |
| Repeat clear | 30 EXP, 40 gold, 2 material; 25% Shardward Charm (DEF +2, SPD +1) if not owned |
| Defeat | no reward; the Hero is INJURED until it has rested 60 s |
| Retreat | no reward; below half HP the Hero comes home INJURED |

Attacking every round loses the first fight; guarding the announced blow wins it
(`BattleEngineTest.floorOneRewardsReadingTheEnemy`).

## Facility unlocks

| Facility | Requirement | In this version |
| --- | --- | --- |
| Training Room | Clear Floor 01 | opens |
| Summoning Chamber | Defeat the Floor 01 boss | no boss yet |
| Infirmary (`RECREATION`) | Clear Floor 02 | no Floor 02 yet |
| Blacksmith | Complete Chapter 01 (floors 1–5) | 1 of 5 exists |
| Synthesis Lab | not announced | sealed |

Unlocking sets the stored room to `ACTIVE`. Only `LOCKED` rooms are ever changed.

## Saving

- The expedition is stored after every round (`expeditions`, `expedition_members`), so closing
  the app resumes the same fight with the same seed.
- The final round grants EXP, gold, material, equipment, floor progress and unlocks in the same
  transaction that ends the expedition. Reading the result grants nothing.
- Rest timers use the wall clock and also run while the app is closed.
- Existing Heroes get attributes from class and level until their next save.

## Decisions

- One Hero per party for now. Battle state, storage and `FloorDefinition.partySize` already hold
  a list; the battle screen draws the first member only.
- A Hero is fully healed after a victory.
- The starter Hero is now seeded in every build (before: debug only). New games name it Arlen;
  an existing "Dev Starter" is left as it is.
- The Training Room opens, but training drills are not designed yet.

## Device checklist

Nothing below has been run on a device yet.

- [ ] Upgrade over an installed 0.6.0 keeps Heroes, rooms, resources and positions.
- [ ] Reception desk opens missions; Back returns to the room.
- [ ] Win Floor 01: numbers, HP bars, level up, reward screen, Training Room opens.
- [ ] Lose once: Hero injured, rest 60 s, Hero idle again.
- [ ] Kill the app mid-fight and on the result screen; resume; no double reward.
- [ ] Roster and detail: equip and remove the Passage Blade.
- [ ] Small landscape phone and a tablet: battle buttons and panels do not cover the fighters.
- [ ] Frame rate and memory on a low-end device.
