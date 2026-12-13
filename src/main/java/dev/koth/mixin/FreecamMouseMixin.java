package dev.koth.mixin;

import dev.koth.module.misc.KothFreecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freecam: the mouse turns the flying camera, the body keeps its real aim. */
@Mixin(Mouse.class)
abstract class FreecamMouseMixin {
    @Shadow private double cursorDeltaX;
    @Shadow private double cursorDeltaY;

    @Inject(method = "updateMouse", at = @At("HEAD"), cancellable = true)
    private void koth$freecamMouse(double timeDelta, CallbackInfo ci) {
        KothFreecam freecam = KothFreecam.get();
        if (freecam == null || !freecam.isActive()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen != null || !client.isWindowFocused()) return;
        double sensitivity = client.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
        double factor = sensitivity * sensitivity * sensitivity * 8.0 * freecam.lookSensitivity();
        double dy = cursorDeltaY * factor * (client.options.getInvertMouseY().getValue() ? -1 : 1);
        freecam.turn(cursorDeltaX * factor, dy);
        cursorDeltaX = 0;
        cursorDeltaY = 0;
        ci.cancel();
    }
}
