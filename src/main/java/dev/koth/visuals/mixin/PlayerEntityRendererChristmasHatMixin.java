package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.christmas.christmas.HatFeatureRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory.Context;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerEntityRenderer.class})
public abstract class PlayerEntityRendererChristmasHatMixin {
   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")}
   )
   private void kothv$christmasHatLayer(Context context, boolean slim, CallbackInfo info) {
      PlayerEntityRenderer playerEntityRenderer = (PlayerEntityRenderer)(Object)this;
      ((LivingEntityRendererAddLayerInvoker)playerEntityRenderer).kothv$addLayer(new HatFeatureRenderer(playerEntityRenderer));
   }
}
