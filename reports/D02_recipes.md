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
> 2026-12-23 · #224

All eleven milestones fit the simulated budgets with P23 costs unchanged. Two server tests cover the route from empty bags to a bow and eight arrows, but neither has run yet.

### Details

| Check | Target | Result |
|---|---|---|
| Solo simulation | Hatchet by 3 minutes, pickaxe by 5 without a bench | 1.46 and 2.84 minutes |
| Solo simulation | Fire and cooked meat by 10, Working Station by 10, Mattress by 12 | 7.65, 9.69 and 11.86 minutes |
| Solo simulation | Armoury by 18, bow and arrows by 25, Bronze Ingot by 85 | 15.10, 17.78 and 36.67 minutes |
| Audit controls | Reject missing sources, raised gate and recipe cycles | All six caught. The reference tree failed at 12.49 minutes and two benches for the pickaxe. |
| `first_hour` | Level zero, survival, keepInventory off, level gates on | Requires a hatchet within 25 breaks and a bench-free pickaxe within 60, then cobblestone, a Parasaur kill, lit fire, cooked meat, both benches and archery gear |
| `first_hour_catches` | Hide the pickaxe offer or discard grass fiber | Must stop at the pickaxe or the first hatchet craft respectively |

### Open

- Run both tests in the combined server pass and check elapsed time against 60 seconds. Only a shortage of random twig drops allows a fresh start, up to four attempts on separate ground.
- Time the Working Station and Mattress in play. The simulation leaves about 19 and 8 seconds to spare. The server route skips travel and mining delays, uses a stationary animal and advances cooking directly.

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
