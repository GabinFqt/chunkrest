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
| `forceload` | false | The chunks that a player forces with `/forceload` follow the rule too. Those forced by the console, a function, a command block or a script never rest |
| `sharedMods` | `chunkloaders` | Mods that put the loaders of all players under one name: any player counts as the owner |
| `ignoredMods` | `ars_nouveau` | Mods whose loaders never rest |
| `ignoredDimensions` | none | Dimensions where loaders never rest |

## Commands

- `/chunkrest`: your loaders and the time left.
- `/chunkrest all` (operators): all of them.
- `/chunkrest keep <pos>` and `/chunkrest unkeep <pos>` (operators): the loader at this position, or else those that keep its chunk awake, never rests, or follows the rule again.

## Which loaders

- **Mods that use the chunk tickets of NeoForge** (`TicketController`): most chunk loaders. Tried with Mekanism, Create: Power Loader, Immersive Engineering, Applied Energistics 2, PneumaticCraft and FTB Chunks.
- **FTB Chunks**: the chunks forced on the map belong to the team. One member who plays is enough.
- **Open Parties and Claims**: the forceloaded claims belong to the player and the party. It only matters when `claims.forceload.offlineForceload` is on: without it, the mod itself unloads them when the player leaves. The claims of the server never rest.
- **Custom Machinery**: a machine with the chunk loading component belongs to the player who placed it.
- **`/forceload`**: only with the setting above. A chunk that the console and a machine both want stays loaded when the machine rests.

Not covered: a mod that gives its own kind of ticket straight to the game.

A loader that gives up its own chunks while it rests, as the chunky turtle of Advanced Peripherals may do, starts again with a visit, not with the return of its owner.

## How

Mixins on the three ways to keep a chunk loaded: `ForcedChunkManager.forceChunk`, `ServerLevel.setChunkForced`, and the region tickets of `ServerChunkCache`, only for the two mods named in `Doors.java`. A loader that rests is never told: its chunks are given back to the game and kept in `data/chunkrest.dat` of the Overworld. A loader that asks for nothing in the 3 minutes after its return is checked as NeoForge does when a world starts: its mod says which chunks it still wants.

## Build

`./gradlew assemble`. The `-e2e` jar adds simulated players and a test loader (`/bot`) for tests. It must never go in a pack.

The logo comes from `art/logo.py`. The texts of the store pages are in `DESCRIPTION.md`.

## License

MIT.
