package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntityRenderer.class})
public abstract class LivingEntityRendererNameTagMixin {
   @Inject(
      method = {"hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$ownTag(LivingEntity living, double squaredDistance, CallbackInfoReturnable<Boolean> cir) {
      if (!cir.getReturnValueZ() && ClientBridge.nameTagsShowOwn(living)) {
         cir.setReturnValue(true);
      }
   }
}
