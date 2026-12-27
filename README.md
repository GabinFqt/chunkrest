# Chunk Rest

NeoForge 1.21.1, server side rule. Each chunk loader works while its owner plays or while somebody is near, then `hours` more (8 by default), then rests until one of them is back. Nothing is broken, the count goes on through a restart.

- Settings: `config/chunkrest-server.toml` (`hours`, `afkMinutes`, `distance`).
- Commands: `/chunkrest` (your loaders), `/chunkrest all` (operators).
- How: a mixin on `ForcedChunkManager.forceChunk`, the only door used by the mods of the pack. State in `data/chunkrest.dat` of the Overworld.
- Build: `./gradlew assemble`. The `-e2e` jar adds simulated players (`bot join|leave|look|tp|charge|ticks`) for tests. It must never go in a pack.
- The pack takes the jar from `design/chunkload/mods/` of the modpack project: copy it there after a build.
