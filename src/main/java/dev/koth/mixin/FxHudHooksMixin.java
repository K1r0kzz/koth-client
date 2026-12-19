package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.OverlayMessageEvent;
import dev.koth.event.RenderScoreboardEvent;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals InGameHudMixin: scoreboard and action-bar events (Render Optimizer). */
@Mixin(InGameHud.class)
public class FxHudHooksMixin {
    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"), cancellable = true)
    private void kothFx$scoreboard(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        if (KothVisuals.eventBus.hasListeners(RenderScoreboardEvent.class) && new RenderScoreboardEvent().post()) ci.cancel();
    }

    @Inject(method = "renderOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void kothFx$overlayMessage(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        if (KothVisuals.eventBus.hasListeners(OverlayMessageEvent.class) && new OverlayMessageEvent().post()) ci.cancel();
    }
}
