package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.render.sky.SkyRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.AtmosphericFogModifier;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({AtmosphericFogModifier.class})
public abstract class FogRendererSkyFogMixin {
   @Inject(
      method = {"getFogColor(Lnet/minecraft/client/world/ClientWorld;Lnet/minecraft/client/render/Camera;IF)I"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$skyFog(ClientWorld world, Camera camera, int viewDistance, float skyDarkness, CallbackInfoReturnable<Integer> cir) {
      cir.setReturnValue(ClientBridge.cuteWorldNature(SkyRenderer.fogColor(world, cir.getReturnValueI()), "fog"));
   }
}
