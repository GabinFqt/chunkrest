package com.gabinx.chunkrest.mixin;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ForcedChunkManager.class, remap = false)
public interface ControllersAccessor {
    @Accessor("controllers")
    static Map<ResourceLocation, TicketController> chunkrest$controllers() { throw new AssertionError(); }
}
