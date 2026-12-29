# Chunk Rest

NeoForge 1.21.1, needed on the server only. Each chunk loader works while its owner plays or while somebody is near, then some hours more (8 by default), then rests until one of them is back. Nothing is broken, and the count goes on through a restart.

## Settings

`config/chunkrest-server.toml`:

| Setting | Default | What it does |
| --- | --- | --- |
| `hours` | 8 | Real hours of work without the owner and without a visit |
| `afkMinutes` | 10 | A player who does nothing for this long counts as away |
| `distance` | 4 | A player this many chunks or less from a loaded chunk is a visit |
| `teammates` | false | With FTB Teams: a teammate who plays anywhere counts as the owner |
| `sharedMods` | `chunkloaders` | Mods that put the loaders of all players under one name: any player counts as the owner |
| `ignoredMods` | `ars_nouveau` | Mods whose loaders never rest |
| `ignoredDimensions` | none | Dimensions where loaders never rest |

## Commands

- `/chunkrest`: your loaders and the time left.
- `/chunkrest all` (operators): all of them.
- `/chunkrest keep <pos>` and `/chunkrest unkeep <pos>` (operators): the loader at this position, or else those that keep its chunk awake, never rests, or follows the rule again.

## Which loaders

Those of the mods that use the chunk tickets of NeoForge (`TicketController`). Chunks forced on the map of FTB Chunks belong to the team: one member who plays is enough.

Not covered, because they load chunks another way: `/forceload`, Open Parties and Claims, the chunk loading of Custom Machinery.

A loader that gives up its own chunks while it rests, as the chunky turtle of Advanced Peripherals may do, starts again with a visit, not with the return of its owner.

## How

A mixin on `ForcedChunkManager.forceChunk`. A loader that rests is never told: its chunks are given back to the game and kept in `data/chunkrest.dat` of the Overworld. A loader that asks for nothing in the 3 minutes after its return is checked as NeoForge does when a world starts: its mod says which chunks it still wants.

## Build

`./gradlew assemble`. The `-e2e` jar adds simulated players and a test loader (`/bot`) for tests. It must never go in a pack.
