package dev.koth.visuals.render.placeanim;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.MovingBlockRenderState;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.World;
import net.minecraft.world.biome.ColorResolver;
import dev.koth.visuals.annotations.Nullable;

final class PlaceAnimationBlockView extends MovingBlockRenderState {
   PlaceAnimationBlockView(BlockPos entityBlockPos, BlockState newState, BlockRenderView blockRenderView) {
      this.entityBlockPos = entityBlockPos;
      this.fallingBlockPos = entityBlockPos;
      this.blockState = newState;
      this.world = blockRenderView;
      if (blockRenderView instanceof World otherWorld) {
         this.biome = otherWorld.getBiome(entityBlockPos);
      }
   }

   public BlockState getBlockState(BlockPos pos) {
      return pos.equals(this.entityBlockPos) ? this.blockState : this.world.getBlockState(pos);
   }

   public FluidState getFluidState(BlockPos pos) {
      return this.getBlockState(pos).getFluidState();
   }

   public int getColor(BlockPos pos, ColorResolver colorResolver) {
      return this.world.getColor(pos, colorResolver);
   }

   @Nullable
   public BlockEntity getBlockEntity(BlockPos pos) {
      return this.world.getBlockEntity(pos);
   }
}
