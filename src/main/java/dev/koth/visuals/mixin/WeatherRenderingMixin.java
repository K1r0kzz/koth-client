package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.client.render.state.WeatherRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WeatherRendering.class})
public abstract class WeatherRenderingMixin {
   @Inject(
      method = {"buildPrecipitationPieces(Lnet/minecraft/world/World;IFLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/state/WeatherRenderState;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$precipitation(World world, int ticks, float tickProgress, Vec3d position, WeatherRenderState weatherRenderState, CallbackInfo info) {
      if (ModuleManager.WEATHER.enabled() && !false) {
         weatherRenderState.intensity = 0.0F;
         weatherRenderState.rainPieces.clear();
         weatherRenderState.snowPieces.clear();
         info.cancel();
      }
   }

   @Inject(
      method = {"addParticlesAndSound(Lnet/minecraft/client/world/ClientWorld;Lnet/minecraft/client/render/Camera;ILnet/minecraft/particle/ParticlesMode;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$rainSound(ClientWorld world, Camera camera, int ticks, ParticlesMode particlesMode, int rainRadius, CallbackInfo info) {
      if (ModuleManager.WEATHER.enabled()) {
         info.cancel();
      }
   }
}
