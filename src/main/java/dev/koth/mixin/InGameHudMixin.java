package dev.koth.mixin;

import dev.koth.combat.Port;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD render hook (Pvp TickEvent25). */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void kothPort$hud(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        Port.renderHud(context, counter.getTickProgress(true));
    }
}
