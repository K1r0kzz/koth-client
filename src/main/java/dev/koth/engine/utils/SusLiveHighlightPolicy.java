package dev.koth.engine.utils;

public final class SusLiveHighlightPolicy {
   private static final double HORIZONTAL_RADIUS = 96.0;

   private SusLiveHighlightPolicy() {
   }

   public static boolean withinHorizontalRadius(double dx, double dz) {
      return dx * dx + dz * dz <= 9216.0;
   }

   public static int compareChunkPriority(int leftScore, int rightScore) {
      return Integer.compare(rightScore, leftScore);
   }
}
