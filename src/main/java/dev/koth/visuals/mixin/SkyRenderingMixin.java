package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.render.sky.SkyRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({SkyRendering.class})
public abstract class SkyRenderingMixin {
   @Inject(
      method = {"updateRenderState(Lnet/minecraft/client/world/ClientWorld;FLnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/state/SkyRenderState;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$extract(ClientWorld world, float tickDelta, Camera camera, SkyRenderState skyRenderState, CallbackInfo info) {
      SkyRenderer.extract(world, skyRenderState);
      skyRenderState.skyColor = ClientBridge.cuteWorldNature(skyRenderState.skyColor, "sky");
   }
}
