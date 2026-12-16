package dev.koth.engine.utils;

public final class BloodhoundHiddenTerrain {
   private BloodhoundHiddenTerrain() {
   }

   public static boolean biomeExpectsLife(String path) {
      if (path != null && !path.isEmpty()) {
         String[] excluded = new String[]{
            "desert", "badlands", "peaks", "snowy_slopes", "frozen", "ice", "stony", "deep_dark", "dripstone", "lush", "mushroom", "the_void"
         };

         for (String word : excluded) {
            if (path.contains(word)) {
               return false;
            }
         }

         String[] included = new String[]{
            "forest",
            "jungle",
            "taiga",
            "plains",
            "meadow",
            "savanna",
            "swamp",
            "grove",
            "cherry",
            "birch",
            "ocean",
            "river",
            "beach",
            "windswept",
            "pale_garden",
            "bamboo"
         };

         for (String wordx : included) {
            if (path.contains(wordx)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static int classify(BloodhoundHiddenTerrain.Band surface, boolean biomeExpectsLife, BloodhoundHiddenTerrain.Band belowZero) {
      int flags = 0;
      if (surface != null
         && biomeExpectsLife
         && surface.total() - surface.air() - surface.fluid() >= 1024
         && surface.vegetation() == 0
         && surface.fluid() == 0
         && surface.distinctBlocks() <= 5) {
         flags |= 1;
      }

      if (belowZero != null && belowZero.total() >= 12288 && belowZero.air() == 0 && belowZero.fluid() == 0 && belowZero.distinctBlocks() <= 2) {
         flags |= 2;
      }

      return flags;
   }

   public static double hiddenRatio(int[] chunkFlags) {
      int known = 0;
      int hidden = 0;

      for (int flags : chunkFlags) {
         if (flags >= 0) {
            known++;
            if ((flags & 2) != 0) {
               hidden++;
            }
         }
      }

      return known == 0 ? 0.0 : (double)hidden / known;
   }

   public static boolean majority(int[] flags, int bit) {
      int known = 0;
      int matching = 0;

      for (int flag : flags) {
         if (flag >= 0) {
            known++;
            if ((flag & bit) != 0) {
               matching++;
            }
         }
      }

      return known != 0 && matching >= Math.min(5, known) && matching * 2 > known;
   }

   public record Band(int total, int air, int fluid, int vegetation, int distinctBlocks) {
   }
}
