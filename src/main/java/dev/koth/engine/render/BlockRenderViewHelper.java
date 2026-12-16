package dev.koth.engine.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.ColorResolver;
import net.minecraft.world.chunk.light.LightingProvider;

final class BlockRenderViewHelper implements BlockRenderView {
   private final Long2ObjectOpenHashMap<BlockState> long2ObjectOpenHashMap;
   private final OpacityColorData maxData;
   private final BlockRenderView world;

   public int getBottomY() {
      return this.world.getBottomY();
   }

   public int getColor(BlockPos pos, ColorResolver colorResolver) {
      return this.world.getColor(pos, colorResolver);
   }

   BlockRenderViewHelper(BlockRenderView world, Long2ObjectOpenHashMap<BlockState> long2ObjectOpenHashMap, OpacityColorData maxData) {
      this.world = world;
      this.long2ObjectOpenHashMap = long2ObjectOpenHashMap;
      this.maxData = maxData;
   }

   public BlockEntity getBlockEntity(BlockPos pos) {
      return this.world.getBlockEntity(pos);
   }

   public BlockState getBlockState(BlockPos pos) {
      BlockState long2objectopenhashmap = (BlockState)this.long2ObjectOpenHashMap.get(pos.asLong());
      return long2objectopenhashmap != null && this.maxData.canPlayerForInt(pos.getY()) ? long2objectopenhashmap : this.world.getBlockState(pos);
   }

   public LightingProvider getLightingProvider() {
      return this.world.getLightingProvider();
   }

   public int getHeight() {
      return this.world.getHeight();
   }

   public int getLightLevel(LightType type, BlockPos pos) {
      return 15;
   }

   public int getBaseLightLevel(BlockPos pos, int ambientDarkness) {
      return 15;
   }

   public float getBrightness(Direction direction, boolean shaded) {
      return this.world.getBrightness(direction, shaded);
   }

   public FluidState getFluidState(BlockPos pos) {
      return this.getBlockState(pos).getFluidState();
   }
}
