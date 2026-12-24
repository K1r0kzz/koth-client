package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.render.sky.SkyRenderer;
import net.minecraft.client.render.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({CloudRenderer.class})
public abstract class CloudRendererCleanSkyMixin {
   @Inject(
      method = {"renderClouds(ILnet/minecraft/client/option/CloudRenderMode;FLnet/minecraft/util/math/Vec3d;JF)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$cleanSky(CallbackInfo info) {
      if (!false && (SkyRenderer.hideVanillaClouds() || ClientBridge.weatherAtmosphereHideVanillaClouds())) {
         info.cancel();
      }
   }

   @ModifyVariable(
      method = {"renderClouds(ILnet/minecraft/client/option/CloudRenderMode;FLnet/minecraft/util/math/Vec3d;JF)V"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private int kothv$tint(int color) {
      return ClientBridge.cuteWorldNature(SkyRenderer.cloudColor(color), "cloud");
   }
}
