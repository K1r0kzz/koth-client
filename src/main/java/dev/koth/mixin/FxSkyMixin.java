package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.SkyColorEvent;
import java.awt.Color;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals SkyRenderingMixin: SkyColorEvent (Ambience sky colour). */
@Mixin(SkyRendering.class)
public class FxSkyMixin {
    @Inject(method = "updateRenderState", at = @At("TAIL"))
    private void kothFx$sky(ClientWorld world, float tickDelta, Camera camera, SkyRenderState state, CallbackInfo ci) {
        if (!KothVisuals.eventBus.hasListeners(SkyColorEvent.class)) return;
        int sky = state.skyColor, horizon = state.sunriseAndSunsetColor;
        SkyColorEvent event = new SkyColorEvent(new Color(sky >> 16 & 255, sky >> 8 & 255, sky & 255), new Color(horizon >> 16 & 255, horizon >> 8 & 255, horizon & 255));
        if (!event.post()) return;
        Color skyColor = event.getSkyColor();
        if (skyColor != null) state.skyColor = 0xFF000000 | skyColor.getRed() << 16 | skyColor.getGreen() << 8 | skyColor.getBlue();
        Color horizonColor = event.getHorizonColor();
        if (horizonColor != null) state.sunriseAndSunsetColor = (horizon >>> 24) << 24 | horizonColor.getRed() << 16 | horizonColor.getGreen() << 8 | horizonColor.getBlue();
    }
}
