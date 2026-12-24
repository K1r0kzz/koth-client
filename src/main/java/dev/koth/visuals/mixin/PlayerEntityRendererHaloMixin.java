package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.halo.HaloFeatureRenderer;
import dev.koth.visuals.module.impl.cosmetics.halo.HaloRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory.Context;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerEntityRenderer.class})
public abstract class PlayerEntityRendererHaloMixin {
   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")}
   )
   private void kothv$haloLayer(Context context, boolean slim, CallbackInfo info) {
      PlayerEntityRenderer playerEntityRenderer = (PlayerEntityRenderer)(Object)this;
      ((LivingEntityRendererAddLayerInvoker)playerEntityRenderer).kothv$addLayer(new HaloFeatureRenderer(playerEntityRenderer));
   }

   @Inject(
      method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void kothv$haloName(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState state, float tickDelta, CallbackInfo info) {
      HaloRenderer.liftName(playerLikeEntity, state);
   }
}
