package com.gabinx.chunkrest.mixin;

import com.gabinx.chunkrest.Doors;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The other two methods, without forceTicks, call these. */
@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {
    @Shadow @Final ServerLevel level;

    @Inject(method = "addRegionTicket(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;Z)V", at = @At("HEAD"), cancellable = true)
    private void chunkrest$add(TicketType<?> type, ChunkPos pos, int distance, Object value, boolean forceTicks, CallbackInfo ci) {
        if (Doors.onTicket(level, type, pos, distance, value, true)) ci.cancel();
    }

    @Inject(method = "removeRegionTicket(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;Z)V", at = @At("HEAD"), cancellable = true)
    private void chunkrest$remove(TicketType<?> type, ChunkPos pos, int distance, Object value, boolean forceTicks, CallbackInfo ci) {
        if (Doors.onTicket(level, type, pos, distance, value, false)) ci.cancel();
    }
}
