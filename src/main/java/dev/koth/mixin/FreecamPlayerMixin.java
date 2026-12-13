package dev.koth.mixin;

import dev.koth.module.misc.KothFreecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freecam: the body's own keys are put back right before it moves and before its position is sent. */
@Mixin(ClientPlayerEntity.class)
abstract class FreecamPlayerMixin {
    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void koth$freecamBeforeMove(CallbackInfo ci) {
        if ((Object) this == MinecraftClient.getInstance().player) KothFreecam.reapply();
    }

    @Inject(method = "sendMovementPackets", at = @At("HEAD"))
    private void koth$freecamBeforeSend(CallbackInfo ci) {
        if ((Object) this == MinecraftClient.getInstance().player) KothFreecam.reapply();
    }
}
