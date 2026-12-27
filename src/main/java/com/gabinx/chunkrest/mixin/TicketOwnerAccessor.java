package com.gabinx.chunkrest.mixin;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.neoforged.neoforge.common.world.chunk.ForcedChunkManager$TicketOwner", remap = false)
public interface TicketOwnerAccessor {
    @Accessor("id")
    ResourceLocation chunkrest$id();

    @SuppressWarnings("rawtypes")
    @Accessor("owner")
    Comparable chunkrest$owner();
}
