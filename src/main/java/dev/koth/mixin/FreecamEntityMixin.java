package dev.koth.mixin;

import dev.koth.module.misc.KothFreecam;
import dev.koth.module.misc.KothFreelook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Freelook (Camera mode) takes the mouse look away from the player; Freecam keeps your own body visible. */
@Mixin(Entity.class)
abstract class FreecamEntityMixin {
    @Inject(method = "changeLookDirection(DD)V", at = @At("HEAD"), cancellable = true)
    private void koth$freelookTurn(double dx, double dy, CallbackInfo ci) {
        if ((Object) this != MinecraftClient.getInstance().player || !KothFreelook.mouseMovesCamera()) return;
        KothFreelook.look(dx, dy);
        ci.cancel();
    }

    @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
    private void koth$freecamOwnBody(PlayerEntity viewer, CallbackInfoReturnable<Boolean> cir) {
        var player = MinecraftClient.getInstance().player;
        if (player == null || (Object) this != player || viewer != player) return;
        KothFreecam freecam = KothFreecam.get();
        if (freecam != null && freecam.isActive() && freecam.showOwnBody()) cir.setReturnValue(false);
    }
}
