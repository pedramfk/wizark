# Duel balance experiment

Run from the repository root with Java 17.

```sh
./gradlew :lwjgl3:simulateDuels --args="100 80747 0,6,18,36,60,max"
```

The arguments select the number of side-swapped pairs per matchup, the random seed and the upgrade counts. For a quick check, try `--args="5 7319 0,6"`.

## Five-hero check

With Bastion in the roster, `--args="35 7319 0,6,18"` ran 700 duels per row, 70 per distinct matchup with sides swapped. Each hero fought 280 times per row. Draws and timeouts count as half a win. The simulated Bastion commits to a full Ram and places towers automatically. A player can release Ram early and aim towers manually.

| Picks | Wizard | Tempest | Pyre | Druid | Bastion | Mean duration |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 0 | 53.6% | 43.2% | 46.4% | 52.5% | 54.3% | 17.3 s |
| 6 | 46.3% | 45.0% | 51.1% | 53.6% | 54.1% | 16.7 s |
| 18 | 51.1% | 46.8% | 49.3% | 55.0% | 47.9% | 14.2 s |

In duels, towers start at 5 damage with 180 pixels of range and fire every 1.5 seconds. Artillery adds 1 damage per rank. Ram's finishing blast deals the same damage as its pass. Campaign towers start at 13 damage with 215 pixels of range and fire every 0.85 seconds.

## Earlier four-hero results

Each row covers 1,200 duels, with 200 fights per distinct matchup. Scores count a win as one point and a double knockout or 75-second timeout as half a point. Rows with both values show **before → after** using the same seeds. The 36- and 60-pick runs were added to check longer series after tuning.

| Picks | Wizard | Tempest | Pyre | Druid | Mean duration |
| --- | ---: | ---: | ---: | ---: | ---: |
| 0 | 41.8 → 47.8% | 58.7 → 51.6% | 53.1 → 48.5% | 46.5 → 52.2% | 19.3 → 18.7 s |
| 6 | 42.4 → 48.2% | 59.2 → 53.3% | 52.8 → 47.3% | 45.6 → 51.2% | 17.0 → 17.3 s |
| 18 | 42.8 → 51.3% | 59.0 → 49.2% | 55.0 → 51.1% | 43.2 → 48.4% | 13.9 → 14.2 s |
| 36 | 44.8% | 50.3% | 51.8% | 53.1% | 10.5 s |
| 60 | 47.7% | 48.3% | 52.7% | 51.3% | 6.8 s |
| All ranks | 55.6 → 53.7% | 56.4 → 51.8% | 51.7 → 48.6% | 36.3 → 45.9% | 3.2 → 4.3 s |

At 18 picks, fights ending in under five seconds fell from 178 to 78. A second seed (`75 30493 0,6,18,max`) put all four heroes between 47.6% and 52.0% at 18 picks.

The sharpest remaining mismatch was in the all-ranks stress test. Wizard scored 66.5% against Druid on the primary seed and 69.0% on the second. Even after tuning, 927 of the 1,200 primary stress fights finished in under five seconds. This test grants every eligible rank directly, past the usual four-card draft cutoff.

## How to interpret a run

- The simulator runs the game's duel map, movement, collision, spells, potions and pickups at 60 updates per second. It swaps the two heroes between starting positions while keeping the controller seeds with their positions.
- Both controllers act on opponent and threat observations delayed by 11–19 frames (183–317 ms). Decisions occur every 5–9 frames. Pilots vary their preferred distance, prediction and aim error. These are modeling assumptions. No human reaction times were collected.
- The controllers use direct Storm casts and sometimes hold Sunray. Human players can aim Storm manually, coordinate cooldowns and deliberately draft combinations. The playable CPU keeps its own difficulty settings.
- Both sides pick randomly from their legal four-card hands. The higher-rank score line counts only fights where ranks differ. Other cards and hero matchups also influence those scores, so the numbers cannot isolate the effect of one card.

