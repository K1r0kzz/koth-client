package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientWorld.class})
public abstract class ClientWorldPlaceAnimationMixin {
   @Inject(
      method = {"updateListeners(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;Lnet/minecraft/block/BlockState;I)V"},
      at = {@At("HEAD")}
   )
   private void kothv$placeBlockChanged(BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo info) {
      PlaceAnimationRenderer.blockChanged(pos, oldState, newState);
   }

   @Inject(
      method = {"handleBlockUpdate(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)V"},
      at = {@At("HEAD")}
   )
   private void kothv$placeServerStarted(BlockPos pos, BlockState state, int flags, CallbackInfo info) {
      PlaceAnimationRenderer.serverUpdateStarted(pos);
   }

   @Inject(
      method = {"handleBlockUpdate(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)V"},
      at = {@At("RETURN")}
   )
   private void kothv$placeServerEnded(BlockPos pos, BlockState state, int flags, CallbackInfo info) {
      PlaceAnimationRenderer.serverUpdateEnded(pos);
   }
}
