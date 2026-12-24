package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({LivingEntityRenderer.class})
public abstract class LivingEntityRendererCuteMixin {
   @Shadow
   protected EntityModel<?> model;

   @ModifyExpressionValue(
      method = {"getRenderLayer(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/render/RenderLayer;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/entity/LivingEntityRenderer;getTexture(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;)Lnet/minecraft/util/Identifier;"
      )}
   )
   private Identifier kothv$cute(Identifier id, @Local(argsOnly = true) LivingEntityRenderState livingEntityRenderState) {
      return ClientBridge.cuteSkinCacheTexture(id, livingEntityRenderState, this.model);
   }
}
