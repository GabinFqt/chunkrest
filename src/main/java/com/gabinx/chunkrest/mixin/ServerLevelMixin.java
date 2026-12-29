package com.gabinx.chunkrest.mixin;

import com.gabinx.chunkrest.Doors;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "setChunkForced", at = @At("HEAD"), cancellable = true)
    private void chunkrest$forced(int x, int z, boolean add, CallbackInfoReturnable<Boolean> cir) {
        Boolean answer = Doors.onForced((ServerLevel) (Object) this, x, z, add);
        if (answer != null) cir.setReturnValue(answer);
    }
}
