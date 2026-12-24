# D02 · Recipes & Progression

## S01 · First Hour
> 2026-12-23 · #219

A Rock Pickaxe costs four rocks, three twigs and ten fiber in the inventory. The four field recipes also stay on their original benches at the same cost.

### Details

| Level 0 inventory craft | Rocks | Twigs | Fiber |
|---|---:|---:|---:|
| Rock Pickaxe | 4 | 3 | 10 |
| Wooden Spear | 0 | 6 | 8 |
| Stone Fire | 8 | 6 | 4 |
| Mattress | 0 | 4 | 24 |

| Source | Hand | Tool |
|---|---|---|
| Grass, ferns and bushes | 1 fiber | Flint Knife gives 2–4. Shears and Silk Touch give none. Tall plants pay only on the lower half. |
| Leaves | 35% extra twig | 60% with an axe. No bonus with shears or when recovering the leaves. |
| Loose rocks | 1–2 per pickup | Breaking gives 1–2. New surface generation tries 4–8 placements per chunk. |

### Open

- Time both players to their first pickaxe in fresh chunks. Existing chunks retain their rocks and saved server settings can override the new defaults.
- The final test pass should update the old grass check in ArkGameTests.java to expect fiber on all 2,000 rolls.

## S02 · Benches & Levels
> 2026-12-23 · #219

Bench work offers 69 small recipes in the inventory and 100 larger recipes at the Working Station. Logs fuel a Primitive Forge holding a different input and still smelt into charcoal when the input is empty.

### Details

| Recipe or group | Previous level | Current level |
|---|---:|---:|
| Rock Pickaxe in the inventory | Armoury only at 1 | 0 |
| Wooden Spear, Stone Fire and Mattress | Bench only at 0 | 0 in either place |
| Paper and books, including maps, name tags and patterns | 12 | 2 |
| Pressed farm blocks, honey and ice, including unpacking | 12 | 2 |
| Metal and gem storage blocks and unpacking | 12 | 5 |
| Hearty Stew and Trail Mix on the planned fire screen | 4 | 3 |
| Tranquilizer Arrows | 8 | 4 |
| Forge ores, gold recycling and nugget conversions | 8 | 4 |
| Forge alloys including Bronze Blend | 10 | 5 |
| Bronze tools and shears | 12 | 5 |
| Bronze helmet and boots | 13 | 6 |
| Bronze longsword and leggings | 14 | 7 |
| Bronze hammer and chestplate | 15 | 8 |
| Diamond tools, sword and spear via Gold | 35 | 22 |
| Diamond helmet and boots | 36 | 23 |
| Diamond leggings | 38 | 25 |
| Diamond chestplate | 40 | 26 |

Bread, paper, glass panes and hay bales all open at level 2. The stonecutter, Stone Fire and Primitive Forge keep their cutting, cooking and smelting recipes.

| Milestone | Cumulative XP | Example at default rates |
|---|---:|---|
| Level 2 | 100 | Ten distinct level-zero crafts |
| Level 4 | 600 | Two level-30 herbivores with 50 base health |
| Level 5 | 1,100 | A level-30 tame with 50 base health gives 1,200 |
| Level 8 | 4,080 | Two level-30 carnivores with 50 base health |
| Level 22 | 75,900 | 11–26 level-70 to level-30 carnivores with 50 base health |
| Level 26 | 124,020 | 18–42 of the same carnivores |

### Open

- Check earned XP at each milestone in the two-player playthrough. The examples assume solo awards and do not predict encounter frequency.
- Test the graphs and forge clicks in game. Book cloning and decorated pots need component-aware crafting outside these ordinary recipes.
- Revisit the Diamond path when steel ships.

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
