package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({BlockColors.class})
public abstract class BlockColorsCuteMixin {
   @Inject(
      method = {"getColor(Lnet/minecraft/block/BlockState;Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/util/math/BlockPos;I)I"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$leaves(BlockState state, BlockRenderView blockRenderView, BlockPos pos, int tintIndex, CallbackInfoReturnable<Integer> cir) {
      if (state.isOf(Blocks.BIRCH_LEAVES) || state.isOf(Blocks.SPRUCE_LEAVES)) {
         cir.setReturnValue(ClientBridge.cuteWorldNature(cir.getReturnValueI(), "leaves"));
      }
   }
}
