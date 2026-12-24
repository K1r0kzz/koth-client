package dev.koth.visuals.mixin;

import dev.koth.visuals.render.freelook.FreelookCut;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"net/caffeinemc/mods/sodium/client/render/chunk/ShaderChunkRenderer"},
   remap = false
)
public abstract class ShaderChunkRendererFreelookMixin {
   @Inject(
      method = {"compileProgram"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void kothv$freelookProgram(@Coerce Object program, CallbackInfoReturnable<Object> cir) {
      Object item = FreelookCut.program(this, program);
      if (item != null) {
         cir.setReturnValue(item);
      }
   }

   @Inject(
      method = {"begin"},
      at = {@At("TAIL")},
      require = 0
   )
   private void kothv$freelookCutBegin(CallbackInfo info) {
      FreelookCut.begin();
   }

   @Inject(
      method = {"end"},
      at = {@At("HEAD")},
      require = 0
   )
   private void kothv$freelookCutEnd(CallbackInfo info) {
      FreelookCut.end();
   }
}
