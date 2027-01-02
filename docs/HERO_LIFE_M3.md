# Hero Life Simulation (M3)

## Personality

Arlen starts as `BRAVE` and `DISCIPLINED`. Traits are stored in `hero_traits`; a save without
them receives them once and stored traits are never overwritten.

| Trait | Gameplay | Ambient behaviour |
| --- | --- | --- |
| BRAVE | half the stress from expeditions | walks more, drawn to the yard |
| CAUTIOUS | 25% more expedition stress, +10 stress relief when resting, -3 training fatigue | lingers, looks around |
| DISCIPLINED | +15% training EXP, -3 training fatigue | drawn to facilities and training |
| IMPULSIVE | +5 training fatigue, +10 fatigue relief when resting | short stays |
| LOYAL | half the loyalty loss, more trust between Heroes | seeks company |
| AMBITIOUS | +25% training EXP, +3 fatigue, harsher defeats, rivalry | drawn to training |

## Condition

| Event | Fatigue | Stress | Loyalty |
| --- | --- | --- | --- |
| Expedition won | +20 | +5, +1 per 10% HP lost | +2 |
| Expedition lost | +25 | +25 | -5 |
| Retreat | +10 | +10 | -2 |
| Drill finished | +15 | 0 | +1 |
| Sparring finished | +35 | +5 | +1 |
| Training stopped early | share of the time spent | 0 | 0 |
| Rest finished | -60 | -30 | 0 |

Values stay inside 0..100. Traits adjust them as listed above.

| State | Effect |
| --- | --- |
| Fatigue 50+ | fights at 90%, walks slowly |
| Fatigue 70+ | fights at 75%, stops wandering |
| Fatigue 90+ | sent to rest automatically; no expedition, no training |
| Stress 70+ | fights at -10%, seeks quiet, 25% less training EXP |
| Stress 90+ | refuses to train |

Loyalty has no penalty yet. A Hero never leaves.

HP is unchanged from M1: a Hero who wins, or retreats above half HP, comes home at full HP; otherwise
they are injured and need a rest.

## Training

Started from the dummies in the Training Room.

| Program | Duration | EXP | Fatigue |
| --- | --- | --- | --- |
| Drill | 1 min | 12 | 15 |
| Sparring | 5 min | 45 | 35 |

EXP is granted once, when the full duration has passed. Stopping early gives none. Sessions are
stored with wall-clock times, so they also run while the app is closed.

## Timers

`ConditionCoordinator` runs once per process. While the app is in front it sleeps until the next
stored rest or training deadline; on return to the front it resolves at once. No screen is
involved. Timers follow the device clock.

## Relationships

Friendship, trust, respect and rivalry (0..100) per pair. Triggers: being in the same place of
the base (once per 10 minutes), overlapping training (30 s or more), and expedition victory,
defeat or retreat with a party. With one Hero nothing is created or shown.

## Simulation

`AmbientEngine` ticks at a fixed 30 Hz on one lane of `Dispatchers.Default`, drops time lost in
a stall instead of replaying it, stops when the base is not visible, and saves positions every
5 s and on pause.
