package dev.koth.visuals.mixin;

import dev.koth.visuals.render.fullbright.FullbrightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"net/irisshaders/iris/uniforms/CommonUniforms"},
   remap = false
)
public abstract class CommonUniformsFullbrightMixin {
   @Inject(
      method = {"getNightVision"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0,
      remap = false
   )
   private static void kothv$fullbright(CallbackInfoReturnable<Float> cir) {
      float nightVision = FullbrightEngine.nightVision();
      if (nightVision > cir.getReturnValueF()) {
         cir.setReturnValue(nightVision);
      }
   }
}
