package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({OutlineVertexConsumerProvider.class})
public abstract class OutlineVertexConsumerProviderRadianceMixin {
   @Shadow
   private int OUTLINE_COLOR;

   @Inject(
      method = {"getBuffer(Lnet/minecraft/client/render/RenderLayer;)Lnet/minecraft/client/render/VertexConsumer;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$radianceMask(RenderLayer renderLayer, CallbackInfoReturnable<VertexConsumer> cir) {
      VertexConsumer radianceRendererMaskBuffer = ClientBridge.radianceRendererMaskBuffer(this.OUTLINE_COLOR, renderLayer);
      if (radianceRendererMaskBuffer != null) {
         cir.setReturnValue(radianceRendererMaskBuffer);
      }
   }
}
