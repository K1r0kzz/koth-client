package dev.koth.visuals.mixin;

import dev.koth.visuals.render.freelook.FreelookCut;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"net/caffeinemc/mods/sodium/client/gl/shader/ShaderLoader"},
   remap = false
)
public abstract class ShaderLoaderFreelookMixin {
   @Inject(
      method = {"getShaderSource"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private static void kothv$freelookCutSource(CallbackInfoReturnable<String> cir) {
      String patch = FreelookCut.patch(cir.getReturnValue());
      if (patch != null) {
         cir.setReturnValue(patch);
      }
   }
}
