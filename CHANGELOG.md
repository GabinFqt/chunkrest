# Chunk Rest 1.2

First public version. For NeoForge 1.21.1, on the server only.

- **Claims and teams**: the chunks forced with FTB Chunks belong to the team, and those of Open Parties and Claims to the party. One member who plays keeps them awake. With `teammates`, the same goes for every loader of a teammate in FTB Teams.
- **Custom Machinery**: machines that load chunks follow the rule.
- **`/forceload`**: with the setting `forceload`, the chunks that a player forces follow the rule too. Those of the console, functions and scripts never rest.
- **Exceptions**: `ignoredMods`, `ignoredDimensions`, and the commands `/chunkrest keep` and `/chunkrest unkeep`.
- **Mods that put all loaders under one name**, like Chunk Loaders: `sharedMods`.
- **Fixed**: a loader that only asks for its chunks when it is placed lost them after its first rest.
- **Fixed**: the chunks of an FTB team of one player could be given back when that player was idle at the time of the rest.
