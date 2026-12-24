# D02 · Recipes & Progression

## S01 · First Hour
> 2026-12-23

Audit: the first pickaxe sits behind two benches. In the session of 2026-11-14 neither player got one, in 42 and in 31 minutes.

### Details

| To hold a Rock Pickaxe today | Logs | Rocks | Twigs | Fiber |
|---|---|---|---|---|
| Stone Hatchet | | 2 | 3 | 8 |
| Working Station | 7 | | | 10 |
| Armoury | 10 | 6 | | 12 |
| Rock Pickaxe | | 4 | 3 | 10 |
| **Total** | **17** | **12** | **6** | **40** |

| What the world gives | Rate |
|---|---|
| Plant fiber | 45 % of grass tufts, 1 – 2 each: about 59 tufts for the 40 fiber |
| Twigs | 20 % of leaves broken by hand |
| Loose rocks on the surface | 2.2 a chunk in the played world; 22 % of its chunks have none |

**The root cause:** recipe costs were raised to ARK amounts (P23), but gathering still gives Minecraft amounts. The flint knife gives no extra fiber.

## S02 · Benches & Levels
> 2026-12-23

Audit: about 140 items have no bench at all, and the top gates ask for experience nobody can earn yet.

### Details

| Thing | Current value |
|---|---|
| Recipes waiting for benches that are not built | only the small ones (2x2) are offered meanwhile; bread, paper, glass panes and hay bales are not |
| Diamond gear | levels 35 – 40, about 300,000 XP; steel, the step before it, is not in the game |
| Gold and diamond ore | mined by the Bronze Pickaxe: not blocked |
| A log on the Primitive Forge | always goes in to be smelted, never as fuel |

## S03 · Progression Check
> 2026-12-23

Audit: the playthrough test could not see what stopped you. It takes away every obstacle a player meets.

### Details

| What the test does | What it hides |
|---|---|
| Puts each block beside the player and puts it back after every break | how rare rocks are and how far you walk |
| Lifts the player over any level gate (437,286 XP given, 5,514 earned) | gates that are too high |
| Hunts level 1 animals; the first zone has levels 30 – 70 | what a real hunt costs and pays |
| Has no limit on benches or minutes before a tool | the pickaxe behind two benches |
| Moved items in and out of crates 9,824 times in its last run (95 % of its events) | its own time: 50 minutes, unfinished |

It also reported diamond as impossible because its own planner went in a circle.

## S04 · Bench Screen
> 2026-12-23

Audit: the lag is not the network. On every frame, for every recipe on screen, the bench copies the whole inventory and searches for how many you can make.

### Details

| Thing | Where |
|---|---|
| Called per recipe, per frame | `WorkstationView.drawNode` → `max(n)` |
| What each call does | copies 42 stacks, looks up every tag, runs a max-flow search several times |
