# D01 · Wildlife

## S01 · Animal Decisions
> 2026-12-23 · #216

Animals now score every option and finish what they start, and a hungry hunter hunts by day. The test server and a test world without Minecraft agree, apart from the last fixes (see D03); nobody has seen it in the game.

![Before and after in the test world](pictures/animal_decisions_sandbox.png)

### Details

| Test world: 36 plant eaters, 4 hunters, 3 days, 3 runs | Before | After | Target |
|---|---|---|---|
| Median length of a state | 7.5 – 9.5 s | 19.5 s | at least 8 s |
| States under 3 s (urgent reactions apart) | 9 – 29 % | 2.5 – 3.6 % | under 5 % |
| Changes undone within 10 s (urgent reactions apart) | 3 – 24 % | 1.1 – 1.7 % | under 2 % |
| Hunters idle while awake | 77 – 80 % | 27 – 33 % | under 40 % |
| Plant eaters feeding, share of daylight | 62 – 63 % | 43 – 47 % | 40 – 65 % |
| Days on which an animal missed a drink or a sleep | 7 – 11 | 0 | 0 |
| Hungry hunter watching prey at noon starts to hunt | never | after 2.5 s | within 60 s |

| Rule now | Value |
|---|---|
| Shortest time an option is kept | graze and drink 8 s, rest 30 s, sleep 60 s, hunt and go home 10 s, watch 4 s, flee and investigate 5 s |
| What cuts it short | a blow, a threat close by or coming, danger, prey gone, thirst at its limit; starting home from past its range; prey found by a starving hunter on its search; a player beside a sleeper |
| When a hunter hunts | hunger × hour from 0.36 (hunger 0.36 at night, 0.6 by day); from 0.8 at any hour; a player from 0.25 |
| A kill | a wild one is eaten from its carcass (S02); anything else for 20 s |
| Belly while grazing | fills three times more slowly |
| Each animal | boldness, appetite and sociability within 15 % |

In the recorded game sessions of October 2026 the old rules left 30 – 58 % of states under 3 s. The test world is kinder than the game, so compare its two columns with each other, not with the recordings.

### Open

- Not tried in the game.
- For you to decide: a hunter takes nothing much wider than itself (1.3 times), so a Velociraptor never hunts a Parasaur.

## S02 · Herds & Hunts
> 2026-12-23 · #223

Herds now move together, and hungry hunters hunt by day or night, eat what they kill and lie down nearby. The test server confirms the hunt, the shared water, the meal and sleeping in the open; nobody has seen it in the game.

### Details

| Rule | Value |
|---|---|
| Herd or pack plan | one per group, renewed every 2 s; the highest level leads; sentinels keep watch while the others graze |
| Together | a new grazing place every 2 minutes, one shared water, one shared target |
| Sprint | a spent body moves at 65 % speed |
| Meal | 30 – 60 s at the carcass, pack mates on the same body; a small one is finished sooner |
| Fill | meat equal to the hunter's base health takes it from starving to full |
| After a meal | lies up nearby for 60 s |
| Carcass found | within 48 blocks, eaten before anything new is hunted |
| Cover to sleep under | searched within 48 blocks for 10 s, then it lies down where it stands |
| Directed hunts | hungry land pack, prey within 48 blocks of it, up to 128 blocks from a player, at most 2 per player, as often as the register's kill odds give; checked every 30 s |

| Distance to the nearest player | What an animal does |
|---|---|
| 0 – 64 blocks, or in a hunt or a meal | senses, needs, hunting, fleeing |
| 64 – 128 blocks | needs move at half rate; a herd walks to water and grass together |
| beyond 128 blocks | stands still; the sleeping pose follows the clock |

### Open

- Not tried in the game, and the recorder's `raptor_hunt_day` trial has not been run.
- How often the directed hunts happen is unmeasured; with low kill odds they may be rare.
- Swimmers and flyers get no directed hunts, and flyers have none of the new behaviour.

## S03 · Carcasses
> 2026-12-23 · #225

An animal killed by another wild animal now lies where it fell, as food for hunters and as leftovers a player can take. The test server confirms it; nobody has seen it in the game. Kills by players and tames work as before.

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

Checked: the unit tests of the food, loot and rot rules and the four server tests (`carcass_kill`, `carcass_eating`, `carcass_loot`, `carcass_player_kill`) pass.

### Open

- Nobody has seen a carcass in the game: the pose (flyers and swimmers too), the eating, the size of the click box and how the loot reaches the player are unjudged.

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
