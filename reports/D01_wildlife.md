# D01 · Wildlife

## S01 · Animal Decisions
> 2026-12-23

Audit: animals change their mind too often, and hunters do nothing by day. Each animal climbs a ladder of 19 fixed rules twice a second, with nothing that makes it finish what it started.

### Details

| Measured in the recorded sessions (October 2026) | Value |
|---|---|
| States that last under 3 s | 49 – 58 % in the long daytime sessions, 30 – 46 % after the October 4 rewrite |
| States that last under 1 s | up to 35 % |
| Hunters near the player by day | idle or asleep 80 – 100 % of the time |
| Grazers near the player | moving 11 % of the time |
| Commonest flip-flops | Roam ↔ Rest, Roam ↔ Forage, back within 10 s |

| Cause | Where |
|---|---|
| Hunting is allowed at night only, however hungry the animal | `WildlifeMind.step`, `canHunt` |
| A hunter sleeps only under trees; on open plains it stands all day | `TreeShelter.required` |
| No commitment: the first rule that fits wins, every half second | `WildlifeMind.step` |

### Open

- The recordings are older than the November changes (faster, hungrier hunters that never stop mid-chase), which nobody has recorded yet.
- `NighttimeMindTest.hungerDoublesOnlyForNightLandPredators…` fails since C10: it expects the appetite hunters had before it was doubled. The number in the test is old, not the code.

## S02 · Herds & Hunts
> 2026-12-23

Audit: each animal decides alone, and nothing hunts unless a player stands within 64 blocks at night.

### Details

| Distance to the nearest player | What an animal does today |
|---|---|
| 0 – 64 blocks | senses, needs, hunting and fleeing |
| 64 – 128 blocks | short walks and pauses; no senses, hunger frozen |
| beyond 128 blocks | stands still; the sleeping pose follows the clock |

The leader of a herd is whoever has the lowest entity number, and the herd has no shared plan: it does not walk to water or to new grass together.

## S03 · Carcasses
> 2026-12-23 · #217

An animal killed by another wild animal now lies where it fell, as food and as leftovers a player can take; this is compiled but has not been seen in the game. Hunters do not eat from it yet. Kills by players and tames work as before.

### Details

| Rule | Value |
|---|---|
| Leaves a body | a wild animal killed by a wild animal (the Guardian never) |
| Food | the species' base health |
| Loot | nothing at death; right-click or hit the body to take it, and it is gone |
| With a knife or axe in hand | the share of food still on it, rounded |
| With anything else | half of that |
| Rots after | 10 minutes (`carcass.lifetimeMinutes` in the server config), unload and reload included |
| Pose | the knock-out loop, else the lying or standing sleep; eyes shut, silent, not pushed, not targeted, no health bar |
| For other code | `Carcasses.is`, `food`, `eat`, `nearest` |

Checked: the mod compiles and the three tests of the food, loot and rot rules pass. The four GameTests (`carcass_kill`, `carcass_eating`, `carcass_loot`, `carcass_player_kill`) are written and registered, not run.

### Open

- Hunters still eat beside nothing: the behaviour code has to walk to `Carcasses.nearest` and call `Carcasses.eat`.
- Dead flyers and swimmers sink but keep their flying, perching or swimming animation: the `movement` controller in `FlyingCreatureEntity` and `AquaticCreatureEntity` has to hold `carcassClip()` first when `isCarcass()`.
- Nobody has seen a carcass in the game: pose, size of the click box and how the loot reaches the player are unjudged.

## S04 · Population
> 2026-12-23 · #218

New groups favour species that are scarce locally and in adjoining regions. All 14 simulated regions supported more species on average, and the populations settled from empty, populated and crowded starts.

### Details

Zone two, 256 chunks per region, 24 runs of 730 days per start. The table compares the old and current simulators from a settled start, averaging daily counts over the final third. Each pair gives predators / prey in animals. The comparison includes the changes to food, density and hunger as well as the draw.

| Region | Species before | Species now | Predators / prey before | Predators / prey now |
|---|---:|---:|---:|---:|
| Plains | 6.7 | 8.9 | 4.9 / 26.0 | 7.3 / 35.5 |
| Savanna | 6.5 | 10.5 | 4.8 / 25.5 | 6.2 / 33.4 |
| Forest | 6.7 | 9.5 | 6.2 / 37.9 | 8.2 / 50.6 |
| Jungle | 6.1 | 8.7 | 7.4 / 51.5 | 8.2 / 76.8 |
| Swamp | 4.7 | 7.4 | 6.5 / 32.4 | 6.4 / 50.0 |
| Taiga | 6.0 | 8.5 | 4.1 / 31.0 | 6.1 / 41.9 |
| Desert | 1.6 | 2.6 | 0.4 / 12.9 | 0.9 / 18.8 |
| Badlands | 1.9 | 3.1 | 0.5 / 12.3 | 1.1 / 16.7 |
| Hills | 4.1 | 6.5 | 2.2 / 21.5 | 3.3 / 23.3 |
| Snowy plains | 2.9 | 4.2 | 2.5 / 13.7 | 4.0 / 18.3 |
| Snowy taiga | 2.8 | 3.9 | 2.0 / 10.5 | 3.6 / 15.0 |
| Peaks | 1.1 | 1.4 | 0.1 / 4.0 | 0.5 / 6.5 |
| Beach | 4.2 | 5.2 | 2.1 / 25.7 | 3.3 / 37.8 |
| Ocean | 3.6 | 5.9 | 15.5 / 1.4 | 19.0 / 4.4 |

Zone three admitted only hunters in four 730-day runs per region. The ocean supplies food directly to predators. The sample regions run in isolation, so adjoining groups affect the game draw but contributed zero to this table.

### Open

- Check the draw and visible hunts in a played world. The next wave can use `HuntOdds.perDay` for each loaded pack.
- The 30% limit applies when adding groups to classes with at least four eligible species. Small whole groups can make that share impossible, and deaths or movement can leave a larger share. Existing groups stay.
