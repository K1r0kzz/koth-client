package dev.koth.engine.utils;

final class SusNetherTransition {
   private SusNetherTransition() {
   }

   static int classify(int kind, boolean nether, boolean backed, String beforeBlock, String afterBlock) {
      if (!nether || backed) {
         return kind;
      } else if (kind == 11 && isNaturalNetherBlock(afterBlock)) {
         return 14;
      } else {
         return kind == 12 && isNaturalNetherBlock(beforeBlock) ? 14 : kind;
      }
   }

   static boolean isNaturalNetherBlock(String id) {
      return switch (id) {
         case "netherrack", "crimson_nylium", "warped_nylium", "basalt", "blackstone", "soul_sand", "soul_soil", "magma_block", "nether_quartz_ore", "nether_gold_ore", "ancient_debris", "gravel", "glowstone" -> true;
         default -> false;
      };
   }
}
