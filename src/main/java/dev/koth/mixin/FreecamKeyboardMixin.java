package dev.koth.mixin;

import dev.koth.module.misc.KothFreecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While Freecam flies the camera, the body keeps the movement it had (WASD belong to the camera). */
@Mixin(KeyboardInput.class)
abstract class FreecamKeyboardMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void koth$freecamBodyInput(CallbackInfo ci) {
        var player = MinecraftClient.getInstance().player;
        if (player != null && player.input == (Object) this) KothFreecam.reapply();
    }
}
