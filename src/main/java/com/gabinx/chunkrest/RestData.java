package com.gabinx.chunkrest;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Saved with the Overworld, in data/chunkrest.dat. */
final class RestData extends SavedData {
    final Map<Loader.Key, Loader> loaders = new LinkedHashMap<>();
    /** Last time each player did something, in real time. */
    final Map<UUID, Long> players = new HashMap<>();

    static RestData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(RestData::new, RestData::load), "chunkrest");
    }

    private static RestData load(CompoundTag tag, HolderLookup.Provider registries) {
        RestData data = new RestData();
        for (Tag t : tag.getList("loaders", Tag.TAG_COMPOUND)) {
            Loader l = Loader.load((CompoundTag) t);
            data.loaders.put(l.key, l);
        }
        CompoundTag players = tag.getCompound("players");
        for (String id : players.getAllKeys()) data.players.put(UUID.fromString(id), players.getLong(id));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        loaders.values().forEach(l -> list.add(l.save()));
        tag.put("loaders", list);
        CompoundTag times = new CompoundTag();
        players.forEach((id, time) -> times.putLong(id.toString(), time));
        tag.put("players", times);
        return tag;
    }
}
