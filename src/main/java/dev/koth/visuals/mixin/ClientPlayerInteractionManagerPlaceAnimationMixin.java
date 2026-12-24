package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientPlayerInteractionManager.class})
public abstract class ClientPlayerInteractionManagerPlaceAnimationMixin {
   @Inject(
      method = {"breakBlock(Lnet/minecraft/util/math/BlockPos;)Z"},
      at = {@At("HEAD")}
   )
   private void kothv$placeDestroyStarted(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
      PlaceAnimationRenderer.destroyStarted(pos);
   }

   @Inject(
      method = {"breakBlock(Lnet/minecraft/util/math/BlockPos;)Z"},
      at = {@At("RETURN")}
   )
   private void kothv$placeDestroyEnded(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
      PlaceAnimationRenderer.destroyEnded(cir.getReturnValueZ());
   }
}
