package dev.koth.engine.utils;

public final class SusGrowthHints {
   private static final String[] V1_LABELS = new String[]{
      "", "sideways deepslate", "grown amethyst", "glow berries", "ripe cocoa", "honey-full bee nest", "tall kelp", "tall bamboo", "vines"
   };
   private static final String[] V2_LABELS = new String[]{"", "grown amethyst", "tall kelp", "tall bamboo", "ripe berries", "long vines", "long dripstone"};

   private SusGrowthHints() {
   }

   public static int hintScore(int rawScore, int perPoint) {
      return rawScore <= 0 ? 0 : Math.min(6, Math.max(1, rawScore / Math.max(1, perPoint)));
   }

   public static int v1RawScore(int[] growth, int seedFeatureScore) {
      if (growth != null && growth.length >= 9) {
         int score = seedFeatureScore;

         for (int category = 1; category <= 8; category++) {
            score += growth[category];
         }

         return score;
      } else {
         throw new IllegalArgumentException("V1 growth counts");
      }
   }

   public static int v2RawScore(int[] growth) {
      if (growth != null && growth.length >= 7) {
         return growth[1] * 6 + (growth[2] + growth[3] + growth[4] + growth[5] + growth[6]) * 2;
      } else {
         throw new IllegalArgumentException("V2 growth counts");
      }
   }

   public static String v1Label(int[] growth, int seedFeatureScore) {
      if (growth != null && growth.length >= 9) {
         int strongest = 0;

         for (int category = 1; category <= 8; category++) {
            if (growth[category] > growth[strongest]) {
               strongest = category;
            }
         }

         if (seedFeatureScore > growth[strongest]) {
            strongest = 0;
         }

         return strongest == 0 ? "missing geode (seed)" : V1_LABELS[strongest];
      } else {
         throw new IllegalArgumentException("V1 growth counts");
      }
   }

   public static String v2Label(int[] growth) {
      if (growth != null && growth.length >= 7) {
         for (int category = 1; category <= 6; category++) {
            if (growth[category] > 0) {
               return V2_LABELS[category];
            }
         }

         return "";
      } else {
         throw new IllegalArgumentException("V2 growth counts");
      }
   }

   public static boolean opaque(boolean neighborChunkLoaded, int lightBlock, boolean solidRender) {
      return !neighborChunkLoaded || lightBlock >= 15 && solidRender;
   }

   public static boolean hasNonOpaqueNeighbor(boolean[] opaqueNeighbors) {
      if (opaqueNeighbors != null && opaqueNeighbors.length == 6) {
         for (boolean opaque : opaqueNeighbors) {
            if (!opaque) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }
}
