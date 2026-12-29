package com.gabinx.chunkrest.mixin;

import com.gabinx.chunkrest.Doors;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.ForceLoadCommand;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ForceLoadCommand.class)
public abstract class ForceLoadCommandMixin {
    @WrapOperation(method = "changeForceLoad", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setChunkForced(IIZ)Z"))
    private static boolean chunkrest$typed(ServerLevel level, int x, int z, boolean add, Operation<Boolean> original, @Local(argsOnly = true) CommandSourceStack source) {
        Doors.typing(source);
        try {
            return original.call(level, x, z, add);
        } finally {
            Doors.typing(null);
        }
    }

    @Inject(method = "removeAll", at = @At("HEAD"))
    private static void chunkrest$all(CommandSourceStack source, CallbackInfoReturnable<Integer> cir) { Doors.forgetAll(source.getLevel()); }
}
