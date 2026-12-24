package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientPlayerInteractionManager.class})
public abstract class ClientPlayerInteractionManagerInteractMixin {
   @Inject(
      method = {"breakBlock(Lnet/minecraft/util/math/BlockPos;)Z"},
      at = {@At("HEAD")}
   )
   private void kothv$beforeBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
      ClientBridge.blockOutlineRendererBeforeBreak(pos);
   }

   @Inject(
      method = {"breakBlock(Lnet/minecraft/util/math/BlockPos;)Z"},
      at = {@At("RETURN")}
   )
   private void kothv$afterBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
      ClientBridge.blockOutlineRendererAfterBreak(pos, cir.getReturnValueZ());
   }

   @Inject(
      method = {"interactBlock(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;"},
      at = {@At("HEAD")}
   )
   private void kothv$beforeUse(ClientPlayerEntity player, Hand hand, BlockHitResult blockHitResult, CallbackInfoReturnable<ActionResult> cir) {
      ClientBridge.blockOutlineRendererBeforeUse(blockHitResult);
   }

   @Inject(
      method = {"interactBlock(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;"},
      at = {@At("RETURN")}
   )
   private void kothv$afterUse(ClientPlayerEntity player, Hand hand, BlockHitResult blockHitResult, CallbackInfoReturnable<ActionResult> cir) {
      ClientBridge.blockOutlineRendererAfterUse(blockHitResult, cir.getReturnValue());
   }
}
