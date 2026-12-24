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
> 2026-12-23 · #220

All eleven solo milestones fit their budgets on the current tree. The Rock Pickaxe takes an estimated 2.84 minutes with no bench, while the played tree needs two benches and 12.49 minutes.

### Details

| Milestone | Solo min | Pair min | Solo limit | Prior benches | Level needed / held | Raw materials spent since previous step | Slowest solo task |
|---|---:|---:|---:|---:|---:|---|---|
| Stone Hatchet | 1.46 | 0.76 | 3 | 0 | 0 / 2 | 2 rocks, 3 sticks, 8 fiber | Leaves |
| Rock Pickaxe | 2.84 | 1.66 | 5 | 0 | 0 / 2 | 4 rocks, 3 sticks, 10 fiber | Grass |
| Lit Stone Fire and cooked meat | 7.65 | 5.52 | 10 | 0 | 0 / 4 | 10 rocks, 12 sticks, 14 fiber, 1 meat, 1 log | Leaves |
| Working Station | 9.69 | 7.56 | 10 | 0 | 0 / 4 | 10 fiber, 7 logs | Logs |
| Mattress | 11.86 | 9.42 | 12 | 1 | 0 / 4 | 2 rocks, 7 sticks, 32 fiber | Leaves |
| Armoury | 15.10 | 12.45 | 18 | 1 | 0 / 4 | 6 rocks, 12 fiber, 10 logs | Logs |
| Bow and 8 arrows | 17.78 | 15.03 | 25 | 2 | 3 / 4 | 4 rocks, 12 sticks, 28 fiber | Leaves |
| Mortar and Pestle with narcotics | 21.09 | 17.84 | 40 | 3 | 0 / 5 | 2 rocks, 20 cobblestone, 2 leather, 5 narcoberries | Hunt |
| Knockout tame of a Triceratops | 24.57 | 20.82 | 60 | 3 | 4 / 8 | 8 amarberries | Feeding |
| Primitive Forge | 33.06 | 27.30 | 70 | 3 | 0 / 8 | 14 rocks, 12 sticks, 22 fiber, 40 cobblestone, 3 leather, 16 clay balls | Hunt |
| Bronze Ingot | 36.67 | 30.90 | 85 | 4 | 5 / 8 | 4 logs, 3 raw copper, 1 raw tin | Tin |

Times accumulate in table order. The first four goals allow zero prior benches. The player crafts a flint knife after the pickaxe, replaces broken tools and spends stored arrows and narcotics on the tame. The pair shares supplies and splits searches and hand gathering while one player handles tools, crafting and kills.

| Command after `python Ark/tools/progression_audit.py` | Exit | Seconds | Result |
|---|---:|---:|---|
| No arguments | 0 | 9.73 | No gate exceeded earned levels on arrival |
| `--ref 0df09f86` | 1 | 9.79 | Pickaxe exceeds both limits |
| `--self-test` | 0 | 7.71 | Detected missing pickaxe, fiber and rocks, raised gate, forge cycle and axe cycle |

### Open

- Check the Working Station and Mattress in a fresh session. Their margins are about 19 and 8 seconds. Walking and gathering use both recorded sessions, but local terrain, bad luck, deaths and failed hunts can erase those margins.
- Treat unreachable items as gaps in the modeled sources. The audit covers the opening route, a subset of natural drops and machine recipes, and successful hunts. It does not search every biome, chest, animal or alternate recipe.
- The orchestrator repeated all three commands on Python 3.12 with the same results. The game was not started.

## S04 · Bench Screen
> 2026-12-23 · #221

The bench screen and the inventory's crafting graph now work out how many you can make only when what you carry changes, not on every frame. In the calculation alone that is about 35 ms a frame before and under 0.01 ms now; nobody has yet seen it in the game.

### Details

| Time per frame, 60 recipes on full bags | |
|---|---|
| Before | 35.5 ms |
| Now, in a frame where the bags changed | 0.04 ms |
| Now, in any other frame | under 0.01 ms |

Measured in a unit test on made-up recipes, without the stack copies and tag tests (both also gone from each frame), so the old screen cost more than shown.

| What | Now |
|---|---|
| Bags | looked at once a game tick; answers are kept until an item, a count or a water bottle differs |
| Costs that share no stack | carried divided by cost; the slow search stays for costs that compete for a stack |
| Items and tags named by costs | looked up once; icons, names, colours and shortened labels are kept |
| Checks | same answer as the old search on 10,000 random inventories; 600 frames with unchanged bags give one calculation per recipe |
| Server | checks and pays as before |

| One click on Craft, as a guest on a LAN world (read from the code) | Sent |
|---|---|
| To the host | 1 small message |
| Back | 1 result, then 1 message for each slot that changed, then the inventory's own slots a second time |
| Extra, only the first time a recipe is made | experience update |
| Wait before the screen changes | one round trip plus up to about one server tick; the screen predicts nothing |

### Open

- Play it as host and as guest: is it instant with full bags?
- The click waits for the host. Proposal: flash the recipe and its ingredients on the click, keep the count and the "Crafted" note for the host's answer.
- Each changed inventory slot is sent twice. Proposal: drop `player.inventoryMenu.broadcastChanges()` at the end of `WorkstationCrafting.craft`, after checking in game that closing the bench still leaves the inventory right. It is a few bytes, not the cause of the lag.
- Links and the well pattern are still drawn one pixel at a time. If the screen is still slow, draw them in strips.
