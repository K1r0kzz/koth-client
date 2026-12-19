package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.ScreenBackgroundEvent;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals ScreenMixin: ScreenBackgroundEvent (Render Optimizer). */
@Mixin(Screen.class)
public class FxScreenMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void kothFx$background(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        if (KothVisuals.eventBus.hasListeners(ScreenBackgroundEvent.class) && new ScreenBackgroundEvent().post()) ci.cancel();
    }

    @Inject(method = "renderBackgroundTexture", at = @At("HEAD"), cancellable = true)
    private static void kothFx$backgroundTexture(DrawContext context, Identifier texture, int x, int y, float u, float v, int width, int height, CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        if (KothVisuals.eventBus.hasListeners(ScreenBackgroundEvent.class) && new ScreenBackgroundEvent().post()) ci.cancel();
    }
}
