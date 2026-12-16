package dev.koth.engine.utils;

import net.minecraft.block.AbstractPlantPartBlock;
import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.block.BambooBlock;
import net.minecraft.block.Block;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.CocoaBlock;
import net.minecraft.block.FireBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.SugarCaneBlock;
import net.minecraft.block.VineBlock;

public final class BloodhoundNaturalBlocks {
   private BloodhoundNaturalBlocks() {
   }

   public static boolean isNatural(Block block) {
      return block instanceof PlantBlock
         || block instanceof AbstractPlantPartBlock
         || block instanceof CactusBlock
         || block instanceof SugarCaneBlock
         || block instanceof BambooBlock
         || block instanceof VineBlock
         || block instanceof CocoaBlock
         || block instanceof LeavesBlock
         || block instanceof FireBlock
         || block instanceof SnowBlock
         || block instanceof AmethystClusterBlock;
   }
}
