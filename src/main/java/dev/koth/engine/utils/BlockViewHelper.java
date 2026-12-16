package dev.koth.engine.utils;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

public final class BlockViewHelper implements BlockStateUtilsNodes.MutableWorld {
   private final Map<Long, BlockState> overrideStateMap;
   private final BlockView world;
   private final Map<Long, BlockState> fluidOverrideMap = new HashMap<>();

   public BlockEntity getBlockEntity(BlockPos pos) {
      return this.fluidOverrideMap.containsKey(pos.asLong()) ? null : this.world.getBlockEntity(pos);
   }

   public int getHeight() {
      return this.world.getHeight();
   }

   public BlockViewHelper(BlockView world) {
      this.overrideStateMap = new HashMap<>();
      this.world = world;
   }

   public FluidState getFluidState(BlockPos pos) {
      if (!this.fluidOverrideMap.isEmpty()) {
         BlockState blockState = this.fluidOverrideMap.get(pos.asLong());
         if (blockState != null) {
            return blockState.getFluidState();
         }
      }

      return this.world.getFluidState(pos);
   }

   public void clearOverrides() {
      this.fluidOverrideMap.clear();
      this.overrideStateMap.clear();
   }

   public BlockState getBlockState(BlockPos pos) {
      if (!this.fluidOverrideMap.isEmpty()) {
         BlockState blockState = this.fluidOverrideMap.get(pos.asLong());
         if (blockState != null) {
            return blockState;
         }
      }

      return this.world.getBlockState(pos);
   }

   @Override
   public void setOverrideState(long blockViewValue, BlockState blockState) {
      if (blockState != null) {
         BlockState put = this.fluidOverrideMap.put(blockViewValue, blockState);
         if (put != null) {
            this.overrideStateMap.put(blockViewValue, put);
         } else {
            this.overrideStateMap.remove(blockViewValue);
         }
      }
   }

   @Override
   public void clearOverrideState(long blockViewValue) {
      BlockState blockState = this.overrideStateMap.remove(blockViewValue);
      if (blockState != null) {
         this.fluidOverrideMap.put(blockViewValue, blockState);
      } else {
         this.fluidOverrideMap.remove(blockViewValue);
      }
   }

   public int getBottomY() {
      return this.world.getBottomY();
   }
}
