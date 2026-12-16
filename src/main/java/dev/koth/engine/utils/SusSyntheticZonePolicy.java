package dev.koth.engine.utils;

public final class SusSyntheticZonePolicy {
   public static final int SURFACE_FLAG = 1;
   public static final int DEEP_FLAG = 2;

   private SusSyntheticZonePolicy() {
   }

   public static boolean isSyntheticSurface(SusSyntheticZonePolicy.BandStats band, boolean biomeExpectsLife) {
      return band != null
         && biomeExpectsLife
         && band.totalSamples() - band.airSamples() - band.fluidSamples() >= 1024
         && band.naturalSamples() == 0
         && band.fluidSamples() == 0
         && band.distinctBlockTypes() <= 5;
   }

   public static boolean biomeExpectsLife(String biomePath) {
      if (biomePath != null && !biomePath.isEmpty()) {
         return containsAny(
               biomePath, "desert", "badlands", "peaks", "snowy_slopes", "frozen", "ice", "stony", "deep_dark", "dripstone", "lush", "mushroom", "the_void"
            )
            ? false
            : containsAny(
               biomePath,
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
            );
      } else {
         return false;
      }
   }

   private static boolean containsAny(String value, String... needles) {
      for (String needle : needles) {
         if (value.contains(needle)) {
            return true;
         }
      }

      return false;
   }

   public static boolean isSyntheticDeep(SusSyntheticZonePolicy.BandStats band, boolean hasDeepBand) {
      return band != null
         && hasDeepBand
         && band.totalSamples() >= 12288
         && band.airSamples() == 0
         && band.fluidSamples() == 0
         && band.distinctBlockTypes() <= 2;
   }

   public static boolean hasNeighborhoodMajority(int[] neighborhoodFlags, int bit) {
      if (neighborhoodFlags != null && neighborhoodFlags.length == 9 && bit > 0) {
         int valid = 0;
         int matching = 0;

         for (int flags : neighborhoodFlags) {
            if (flags != -1) {
               valid++;
               if ((flags & bit) != 0) {
                  matching++;
               }
            }
         }

         return valid > 0 && matching >= Math.min(5, valid) && matching * 2 > valid;
      } else {
         return false;
      }
   }

   public static SusSyntheticZonePolicy.ScanDecision scanDecision(int chunkFlags, boolean surfaceMajority, boolean deepMajority) {
      if (chunkFlags == -1) {
         return SusSyntheticZonePolicy.ScanDecision.DEFERRED;
      } else {
         return !surfaceMajority && !deepMajority ? SusSyntheticZonePolicy.ScanDecision.SCAN : SusSyntheticZonePolicy.ScanDecision.FILTERED;
      }
   }

   public record BandStats(int totalSamples, int airSamples, int fluidSamples, int naturalSamples, int distinctBlockTypes) {
   }

   public static enum ScanDecision {
      SCAN,
      FILTERED,
      DEFERRED;
   }
}
