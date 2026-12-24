# D03 · Build

## S01 · Toolchain & Tests
> 2026-12-23 · #225

The mod builds and every unit test passes. On the game's test server 167 of 170 tests passed in the last run; the three left have a fix that has not been run there, and nobody has seen any of it in the game.

### Details

| Tests | Run | Passed | Failed |
|---|---:|---:|---:|
| Unit tests, at the end | 166 | 166 | 0 |
| Server run 1 (plus a temporary cost probe) | 170 | 155 | 15 |
| Server run 2 | 170 | 161 | 9 |
| Server run 3 | 170 | 166 | 4 |
| Server run 4 | 170 | 167 | 3 |

| Failed in run 4 | Fix made afterwards | Checked |
|---|---|---|
| `behavior`, `nighttime` | a pack's shared plan no longer lifts searching above what a hunter has just sensed | `behavior`: a new unit test fails without the fix; `nighttime`: the same cause as read from the code, not reproduced |
| `spawn_pipeline` | the test now fixes its danger zone instead of taking the one its floor lands in | compiles only |

| New server tests (runs 2 to 4) | Result |
|---|---|
| `carcass_kill`, `carcass_eating`, `carcass_loot`, `carcass_player_kill` | pass |
| `herd_to_water`, `herd_sleeps_in_the_open`, `herd_eats_carcass`, `herd_hunt_by_day` | pass in run 4 |
| `first_hour`, `first_hour_catches` | pass; `first_hour` runs inside one server tick, so its 60 s limit is not in question |

`companion_blocked_route` comes and goes: it passed runs 1, 3 and 4 and failed run 2, with no companion or behaviour code changed between runs 1 and 2.

| Repaired in the game | Before |
|---|---|
| Stone Fire cooks on its last tick of fuel, so one log cooks one piece of meat | the meat stayed raw |
| A hunter in good shape answers a blow | it kept running from the herd |
| A hunter's search gives way to prey, to a lost trail and, when starving, at once | it kept searching |
| A player beside a sleeping animal is answered before sleep | it slept on until it charged |
| An animal past its range starts home at once | it grazed or idled first |
| A fed hunter pays no attention to prey by day | prey in sight kept it awake |

| Server tests changed | Why |
|---|---|
| `grass_berries` | fiber on every break (C12) |
| `population`, `land_ecology`, `spawn_apex`, `spawn_sight`, `spawn_rules`, `spawn_pipeline` | the third danger zone has no plant eaters (P17) |
| `station_guards` | Narcotics cost 5 berries (P23) |
| `stations`, `tech_real_event_flow` | a full inventory also means full side pockets (F38) |
| `session_recorder` | recording schema 3; its hunter is fed, or it would hunt the player (P00) |
| `nighttime` | by day only a fed hunter sleeps beside prey, and beyond the ambient radius the sleeping pose follows the clock alone (P00, the change "Herds move together"; intended) |
| `herd_*` | run later in the afternoon; the hunt's prey is a Lystrosaurus, because a raptor never takes a Parasaur (see D01) |

| Server cost, this PC, before the behaviour repairs | |
|---|---|
| Empty test ground | 0.2 ms a tick |
| 80 animals, all at full detail (71 alive at the end) | 30 ms a tick on average, 84 ms at the 95th percentile, of 50 ms |
| Counting the register for a directed hunt, 300 / 600 / 1200 records | 0.09 / 0.21 / 0.44 ms (95th percentile 0.27 / 0.77 / 1.8 ms) |

| Other checks | Result |
|---|---|
| `progression_audit.py` and its self-test | pass |
| `verify_assets.py` | 11 failures: egg item files of 5 flyers (10) and the missing text `map.arksurvivalreturns.locked` |
| Local server config | `leafStickChance` set to 0.35; `axeStickChance` and `carcass.lifetimeMinutes` already current |

| Build | |
|---|---|
| Versions | Minecraft 26.1.2, NeoForge 26.1.2.109, Gradle 9.2.1, GeckoLib 5.5.2 |
| Java | 25, from `~/.jbang/cache/jdks/25`; `JAVA_HOME` on this PC points to 21, so set it before a build |

### Open

- Run the server tests once more to confirm the last three fixes.
- The `verify_assets.py` failures are older than the last two waves and are not repaired.
- Your server config has `carnivoreDaySleepFraction = 0.7`; the mod's default is 0.5. Left as it is.
- Server cost with many animals close together is high; it has not been measured with real players.
