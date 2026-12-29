package com.gabinx.chunkrest;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** The owner that a mod already knows: machines of Mekanism and of Custom Machinery, drones of PneumaticCraft, trains and stations of Create. By name, so no mod is required. */
final class Owners {
    @Nullable
    static UUID of(ServerLevel level, Comparable<?> source) {
        if (source instanceof BlockPos pos) return level.hasChunkAt(pos) ? ask(level.getBlockEntity(pos)) : null;
        UUID id = (UUID) source;
        UUID owner = ask(level.getEntity(id));
        if (owner != null) return owner;
        owner = train(id);
        return owner != null ? owner : station(id);
    }

    @Nullable
    private static UUID ask(@Nullable Object thing) {
        if (thing == null) return null;
        for (String name : new String[] {"getOwnerUUID", "getOwnerId"}) {
            try {
                if (thing.getClass().getMethod(name).invoke(thing) instanceof UUID id) return id;
            } catch (ReflectiveOperationException | RuntimeException e) {
                // the next name
            }
        }
        return null;
    }

    @Nullable
    private static UUID train(UUID id) {
        try {
            Object railways = Class.forName("com.simibubi.create.Create").getField("RAILWAYS").get(null);
            Object train = ((Map<?, ?>) railways.getClass().getField("trains").get(railways)).get(id);
            return train == null ? null : (UUID) train.getClass().getField("owner").get(train);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    /** A loader on a station only works while a train waits there, often with nobody around: it belongs to the owner of that train. */
    @Nullable
    private static UUID station(UUID id) {
        try {
            Object railways = Class.forName("com.simibubi.create.Create").getField("RAILWAYS").get(null);
            Class<?> type = Class.forName("com.simibubi.create.content.trains.graph.EdgePointType");
            Object stations = type.getField("STATION").get(null);
            for (Object graph : ((Map<?, ?>) railways.getClass().getField("trackNetworks").get(railways)).values()) {
                Object station = graph.getClass().getMethod("getPoint", type, UUID.class).invoke(graph, stations, id);
                Object train = station == null ? null : station.getClass().getMethod("getPresentTrain").invoke(station);
                if (train != null) return (UUID) train.getClass().getField("owner").get(train);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
        return null;
    }

    private Owners() {}
}
