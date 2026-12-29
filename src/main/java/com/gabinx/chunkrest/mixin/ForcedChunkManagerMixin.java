package com.gabinx.chunkrest.mixin;

import com.gabinx.chunkrest.Rest;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every mod that loads chunks with the tickets of NeoForge asks for them here. */
@SuppressWarnings("rawtypes")
@Mixin(value = ForcedChunkManager.class, remap = false)
public abstract class ForcedChunkManagerMixin {
    @Inject(
            method = "forceChunk(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Ljava/lang/Comparable;IIZZLnet/minecraft/server/level/TicketType;Ljava/util/function/Function;)Z",
            at = @At("HEAD"),
            cancellable = true)
    private static void chunkrest$ask(ServerLevel level, ResourceLocation id, Comparable owner, int x, int z, boolean add, boolean ticking,
            TicketType type, Function getter, CallbackInfoReturnable<Boolean> cir) {
        Boolean answer = Rest.onForce(level, id, owner, x, z, add, ticking);
        if (answer != null) cir.setReturnValue(answer);
    }
}
