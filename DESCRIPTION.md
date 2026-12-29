# Chunk Rest: store pages

What goes on the Modrinth and CurseForge pages. The CurseForge text has no tables, no fenced code and no backticks.

## Name and summary

- **Name:** Chunk Rest
- **Summary:** Your chunk loaders rest when you are away, and wake up when you are back. One server-side rule for the loaders of Mekanism, Create: Power Loader, AE2, FTB Chunks and many more. NeoForge 1.21.1.

## Modrinth

**Your chunk loaders rest when you are away, and wake up when you are back.**

One forgotten chunk loader keeps a base running for weeks, for a player who no longer comes. Chunk Rest gives every loader the same rule:

1. It works while its owner plays, wherever they are, or while somebody is near.
2. When they leave, it works **8 more hours**. A night of sleep still pays.
3. Then it rests. Its chunks unload, nothing breaks.
4. The owner comes back, or somebody visits: **it starts again by itself.**

No new block, no new item, nothing to craft. Install it on the server only.

### Good to know

- **Each loader has a real owner**: the player its mod knows, or the one who placed it.
- **Teams count.** The chunks of FTB Chunks belong to the team, those of Open Parties and Claims to the party. One member who plays is enough.
- **Idle players do not.** Ten minutes without doing anything counts as away.
- **The count goes on through a restart.**
- **Big bases do not freeze the server**: the chunks come back one per tick.

### Commands

| Command | Who | What |
| --- | --- | --- |
| `/chunkrest` | everybody | Your loaders and the time left |
| `/chunkrest all` | operators | All loaders |
| `/chunkrest keep <pos>` | operators | This loader never rests |
| `/chunkrest unkeep <pos>` | operators | It follows the rule again |

### Settings

In `config/chunkrest-server.toml`:

| Setting | Default | What it does |
| --- | --- | --- |
| `hours` | 8 | Hours of work without the owner and without a visit |
| `afkMinutes` | 10 | Idle time after which a player counts as away |
| `distance` | 4 | How near a visitor must come, in chunks |
| `teammates` | false | FTB Teams: a teammate counts as the owner, for every loader |
| `forceload` | false | The chunks a player forces with `/forceload` follow the rule too |
| `sharedMods` | `chunkloaders` | Mods that put all loaders under one name: any player counts as the owner |
| `ignoredMods` | `ars_nouveau` | Mods whose loaders never rest |
| `ignoredDimensions` | none | Dimensions where loaders never rest |

### Which mods

Every mod that loads chunks with the ticket system of NeoForge, which is most of them. Tried with Mekanism, Create: Power Loader, Immersive Engineering, Applied Energistics 2, PneumaticCraft and FTB Chunks. Open Parties and Claims and Custom Machinery load chunks their own way, and are supported too.

Open Parties and Claims unloads the claims of offline players by itself, unless its option `offlineForceload` is on. Chunk Rest is useful with that option.

Not covered: a mod that invents its own way to load chunks. Tell me on GitHub and I will look at it.

You can use it in any modpack. Open source, MIT.

## CurseForge

**Your chunk loaders rest when you are away, and wake up when you are back.**

One forgotten chunk loader keeps a base running for weeks, for a player who no longer comes. Chunk Rest gives every loader the same rule:

1. It works while its owner plays, wherever they are, or while somebody is near.
2. When they leave, it works **8 more hours**. A night of sleep still pays.
3. Then it rests. Its chunks unload, nothing breaks.
4. The owner comes back, or somebody visits: **it starts again by itself.**

No new block, no new item, nothing to craft. Install it on the server only.

### Good to know

- **Each loader has a real owner**: the player its mod knows, or the one who placed it.
- **Teams count.** The chunks of FTB Chunks belong to the team, those of Open Parties and Claims to the party. One member who plays is enough.
- **Idle players do not.** Ten minutes without doing anything counts as away.
- **The count goes on through a restart.**
- **Big bases do not freeze the server**: the chunks come back one per tick.

### Commands

- **/chunkrest**: your loaders and the time left.
- **/chunkrest all** (operators): all loaders.
- **/chunkrest keep** and **/chunkrest unkeep**, with a position (operators): this loader never rests, or follows the rule again.

### Settings

In config/chunkrest-server.toml: the hours, the idle time, the distance of a visit, teammates, /forceload, and the mods and dimensions to leave alone.

### Which mods

Every mod that loads chunks with the ticket system of NeoForge, which is most of them. Tried with Mekanism, Create: Power Loader, Immersive Engineering, Applied Energistics 2, PneumaticCraft and FTB Chunks. Open Parties and Claims and Custom Machinery load chunks their own way, and are supported too.

Open Parties and Claims unloads the claims of offline players by itself, unless its option offlineForceload is on. Chunk Rest is useful with that option.

Not covered: a mod that invents its own way to load chunks. Tell me on GitHub and I will look at it.

You can use it in any modpack. Open source, MIT.

## Page settings

| Setting | Modrinth | CurseForge |
| --- | --- | --- |
| Categories | Management, Optimization, Utility | Server Utility, Utility & QoL |
| Environment | Server only | Server |
| Game version, loader | 1.21.1, NeoForge | Same |
| License | MIT | MIT |
| Source and issues | https://github.com/GabinFqt/chunkrest and its `/issues` | Same |
| Optional dependencies | FTB Chunks, FTB Teams, Open Parties and Claims, Custom Machinery | Same |
| Icon | `art/logo-512.png` | Same |

## First release

1. Create both pages with the texts above, without a file.
2. Write their ids in `gradle.properties` (`modrinth_project_id`, `curseforge_project_id`).
3. Add the secrets `MODRINTH_TOKEN` and `CURSEFORGE_TOKEN` to the GitHub repository.
4. Push the tag `v1.2`: `release.yml` builds the jar and sends it to both sites and to GitHub.

Later versions: change `mod_version`, write the new part at the top of `CHANGELOG.md` with a line `---` under it, push the tag.
