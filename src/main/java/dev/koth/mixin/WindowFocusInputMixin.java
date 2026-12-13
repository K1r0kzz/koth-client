package dev.koth.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla drops to 30 FPS after a minute without input (10 FPS after ten) and only goes back up on the next
 * mouse move or key press. Coming back to the window with alt-tab is not counted as input, so the menu stayed
 * slow until the mouse moved. Getting focus back now counts as input, so full speed returns at once.
 */
@Mixin(MinecraftClient.class)
abstract class WindowFocusInputMixin {
    @Inject(method = "onWindowFocusChanged(Z)V", at = @At("TAIL"))
    private void koth$focusIsInput(boolean focused, CallbackInfo ci) {
        // The window gets focus while the client is still being built, before the limiter exists.
        var limiter = focused ? ((MinecraftClient)(Object)this).getInactivityFpsLimiter() : null;
        if (limiter != null) limiter.onInput();
    }
}
