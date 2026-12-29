package com.gabinx.chunkrest.mixin;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ForcedChunksSavedData;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.common.world.chunk.TicketSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = TicketHelper.class, remap = false)
public interface TicketHelperInvoker {
    @Invoker("<init>")
    static TicketHelper chunkrest$create(ForcedChunksSavedData data, ResourceLocation controller, Map<BlockPos, TicketSet> blocks, Map<UUID, TicketSet> entities) {
        throw new AssertionError();
    }
}
