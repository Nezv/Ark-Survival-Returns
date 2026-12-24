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
