package dev.koth.visuals.packages.client.shockwave;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

final class GroundHeightCache {
   private static final int ABOVE = 2;
   private static final int BELOW = 3;
   private static final long KEEP_NANOS = 400000000L;
   private static final float NONE = Float.NaN;
   private final Long2FloatOpenHashMap known = new Long2FloatOpenHashMap();
   private final Mutable pos = new Mutable();
   private long since;

   GroundHeightCache() {
      this.known.defaultReturnValue(-Float.MAX_VALUE);
   }

   void clear() {
      this.known.clear();
   }

   void tick(long since) {
      if (since - this.since > 400000000L) {
         this.since = since;
         this.known.clear();
      }
   }

   float top(BlockView blockView, int originX, int originZ, double floor) {
      int topFloor = MathHelper.floor(floor);
      long time = (long)(originX & 4194303) << 42 | (long)(originZ & 4194303) << 20 | topFloor & 1048575;
      float top = this.known.get(time);
      if (top != -Float.MAX_VALUE) {
         return top;
      } else {
         float scan = this.scan(blockView, originX, originZ, topFloor);
         this.known.put(time, scan);
         return scan;
      }
   }

   private float scan(BlockView blockView, int originX, int originZ, int floor) {
      boolean shouldGetMax = false;

      for (int i = floor + 2; i >= floor - 3; i--) {
         BlockState blockState = blockView.getBlockState(this.pos.set(originX, i, originZ));
         if (blockState.isAir()) {
            shouldGetMax = true;
         } else {
            if (!blockState.getFluidState().isEmpty()) {
               return Float.NaN;
            }

            VoxelShape outlineShape = blockState.getOutlineShape(blockView, this.pos);
            boolean isEmpty = !outlineShape.isEmpty() && blockState.isOpaque() && Block.isFaceFullSquare(outlineShape.getFace(Direction.UP), Direction.UP);
            if (isEmpty) {
               return shouldGetMax ? (float)(i + outlineShape.getMax(Axis.Y)) : Float.NaN;
            }

            if (!blockState.getCollisionShape(blockView, this.pos).isEmpty()) {
               return Float.NaN;
            }

            shouldGetMax = true;
         }
      }

      return Float.NaN;
   }
}
