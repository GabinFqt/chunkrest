package com.gabinx.chunkrest;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** The owner that a mod already knows: machines of Mekanism, drones of PneumaticCraft, trains of Create. By name, so no mod is required. */
final class Owners {
    @Nullable
    static UUID of(ServerLevel level, Comparable<?> source) {
        if (source instanceof BlockPos pos) return level.hasChunkAt(pos) ? ask(level.getBlockEntity(pos)) : null;
        UUID id = (UUID) source;
        UUID owner = ask(level.getEntity(id));
        return owner != null ? owner : train(id);
    }

    @Nullable
    private static UUID ask(@Nullable Object thing) {
        if (thing == null) return null;
        try {
            return thing.getClass().getMethod("getOwnerUUID").invoke(thing) instanceof UUID id ? id : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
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

    private Owners() {}
}
