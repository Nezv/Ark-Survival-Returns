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
> 2026-12-23

Audit: a kill leaves nothing. The body vanishes after one second and the hunter "eats" for five seconds beside empty ground.

## S04 · Population
> 2026-12-23

Audit: the idea is sound and worth keeping: animals live on as cheap records where nobody is, and as bodies near players. But the world it makes is mostly Parasaurs, and its predators and prey almost never meet in front of a player.

### Details

| The world played on 2026-11-14 (43 minutes, two game days) | Value |
|---|---|
| Animals on the register | 95, in 38 groups |
| Parasaurs | 54 animals (57 %), 17 groups (45 %) |
| Hunters of the land | 7 animals |
| Animals killed by another animal | 1 |
| Rounds of the predator-prey rules | one per game day, only for animals beyond the loaded land |

| Cause | Where |
|---|---|
| Each group draws its species by weight alone, blind to what already lives there | `BoundedLife.pick`, `NaturalPopulations` |
| The simulator outside the game may not know the November rules (no starving hunters, half again as much food, a third zone of hunters only) | `tools/existence_model.js` |
