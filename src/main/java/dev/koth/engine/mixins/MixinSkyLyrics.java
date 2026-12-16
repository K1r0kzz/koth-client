package dev.koth.engine.mixins;

import dev.koth.engine.skylyrics.SkyLyrics;
import dev.koth.engine.utils.visualfx.VolumetricLight;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({SkyRendering.class})
public abstract class MixinSkyLyrics {
   @Inject(
      method = {"renderCelestialBodies"},
      at = {@At("HEAD")}
   )
   private void koth$captureLight(
      MatrixStack matrices, float sunAngle, float moonAngle, float starAngle, MoonPhase phase, float rainBrightness, float starBrightness, CallbackInfo ci
   ) {
      VolumetricLight.capture(sunAngle, moonAngle, rainBrightness);
   }

   @Inject(
      method = {"renderCelestialBodies"},
      at = {@At("TAIL")}
   )
   private void koth$renderSkyLyrics(
      MatrixStack matrices, float sunAngle, float moonAngle, float starAngle, MoonPhase moonPhase, float rainBrightness, float starBrightness, CallbackInfo ci
   ) {
      SkyLyrics.render();
   }
}
