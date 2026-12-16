package dev.koth.engine.utils;

import net.minecraft.util.math.BlockPos;

public interface BlockPosApi {
   float getBlastResistance(BlockPos var1);

   default boolean canStandAt(BlockPos pos) {
      return pos != null
         && this.hasSolidTopFace(pos.down())
         && this.isPassable(pos)
         && this.isPassable(pos.up())
         && !this.hasFluid(pos)
         && !this.hasFluid(pos.up());
   }

   boolean hasFluid(BlockPos var1);

   boolean isPassable(BlockPos var1);

   float getHardnessWorld(BlockPos var1);

   boolean isToolRequired(BlockPos var1);

   int getToolNeeds(BlockPos var1);

   boolean isReplaceable(BlockPos var1);

   boolean isBedrockOrObsidian(BlockPos var1);

   boolean hasSolidTopFace(BlockPos var1);

   default boolean isFreeToPlaceAt(BlockPos pos) {
      return this.isPassable(pos) && this.isReplaceable(pos) && !this.hasFluid(pos);
   }

   default boolean isSolidSupportBlock(BlockPos pos) {
      return !this.isPassable(pos) && this.hasSolidTopFace(pos);
   }
}
