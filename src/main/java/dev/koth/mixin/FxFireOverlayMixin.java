package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.FireOverlayEvent;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals InGameOverlayRendererMixin: FireOverlayEvent (Render Optimizer). */
@Mixin(InGameOverlayRenderer.class)
public class FxFireOverlayMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void kothFx$fire(CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        if (KothVisuals.eventBus.hasListeners(FireOverlayEvent.class) && new FireOverlayEvent().post()) ci.cancel();
    }
}
