# D03 · Build

## S01 · Toolchain & Tests
> 2026-12-23

The Minecraft files were gone since December 17, when Gradle's folder was made anew. They are back, at the same versions, and the mod compiles again.

### Details

| Thing | Current value |
|---|---|
| Versions | Minecraft 26.1.2, NeoForge 26.1.2.109, Gradle 9.2.1, GeckoLib 5.5.2 |
| Java | 25, from `~/.jbang/cache/jdks/25`; `JAVA_HOME` on this PC points to 21, so set it before a build |
| Client assets | downloaded, 451 MB |
| Unit tests | 149 run, 148 pass |
| `NighttimeMindTest`, hunger rate | fails: it still expects the appetite hunters had before C10 doubled it |
| `SessionWriterTest`, normal end | failed; repaired: the recorder now calls back before it reports the end |

### Open

- The game itself and its server tests (GameTests) have not been started since the restore.
- The disk has 24 GB free of 476.
