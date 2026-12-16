package dev.koth.engine.utils;

import net.minecraft.util.math.BlockPos;

public record DimensionPosData(long pos, String dimension, ChestTrappedType type) {
   public BlockPos getLong() {
      return BlockPos.fromLong(this.pos);
   }

   public static DimensionPosData of(BlockPos pos, String dimension, ChestTrappedType type) {
      return new DimensionPosData(pos.asLong(), dimension, type);
   }
}
