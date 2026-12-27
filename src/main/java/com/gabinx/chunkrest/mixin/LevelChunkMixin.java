package com.gabinx.chunkrest.mixin;

import com.gabinx.chunkrest.Rest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Some loaders give their chunks back when their own chunk unloads. For a resting loader that is not a real stop. */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Inject(method = "clearAllBlockEntities", at = @At("HEAD"))
    private void chunkrest$before(CallbackInfo ci) {
        LevelChunk self = (LevelChunk) (Object) this;
        if (self.getLevel() instanceof ServerLevel level) Rest.beforeUnload(level, self.getPos());
    }

    @Inject(method = "clearAllBlockEntities", at = @At("RETURN"))
    private void chunkrest$after(CallbackInfo ci) {
        if (((LevelChunk) (Object) this).getLevel() instanceof ServerLevel) Rest.afterUnload();
    }
}
