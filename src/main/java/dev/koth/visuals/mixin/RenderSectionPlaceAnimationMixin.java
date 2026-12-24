package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"net/caffeinemc/mods/sodium/client/render/chunk/RenderSection"},
   remap = false
)
public abstract class RenderSectionPlaceAnimationMixin {
   @Shadow
   @Final
   private int chunkX;
   @Shadow
   @Final
   private int chunkY;
   @Shadow
   @Final
   private int chunkZ;

   @Inject(
      method = {"setInfo"},
      at = {@At("RETURN")},
      require = 0
   )
   private void kothv$placeMeshed(CallbackInfoReturnable<Boolean> cir) {
      PlaceAnimationRenderer.sectionMeshed(this.chunkX, this.chunkY, this.chunkZ);
   }
}
