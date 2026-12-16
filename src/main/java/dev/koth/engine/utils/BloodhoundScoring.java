package dev.koth.engine.utils;

public final class BloodhoundScoring {
   private BloodhoundScoring() {
   }

   public static int sensitivity(int configured) {
      return Math.max(1, Math.min(8, configured));
   }

   public static int minimumSenseStrength(int configured) {
      int value = sensitivity(configured);
      return value >= 7 ? 2 : (value >= 4 ? 3 : 4);
   }

   public static int minimumCombinedStrength(int configured) {
      return 15 - sensitivity(configured);
   }

   public static int structuralBonus(int strength) {
      return strength >= 55 ? 10 : (strength >= 40 ? 5 : 0);
   }

   public static int combinedConfidence(int totalStrength, int contributingSenses) {
      return Math.max(55, Math.min(75, 40 + 3 * totalStrength + 5 * (contributingSenses - 2)));
   }
}
