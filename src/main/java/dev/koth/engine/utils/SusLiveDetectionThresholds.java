package dev.koth.engine.utils;

public final class SusLiveDetectionThresholds {
   private SusLiveDetectionThresholds() {
   }

   public static int v1Live(int sensitivity) {
      return Math.max(12, 44 - 4 * sensitivity);
   }

   public static int v2Live(int sensitivity) {
      return 6 + 3 * Math.max(1, sensitivity);
   }
}
