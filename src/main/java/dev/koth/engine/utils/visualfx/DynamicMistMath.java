package dev.koth.engine.utils.visualfx;

public final class DynamicMistMath {
   public static int cap(String quality) {
      return "Low".equals(quality) ? 48 : ("High".equals(quality) ? 144 : 96);
   }

   public static double placement(boolean ground, boolean valley, boolean forest, boolean isForest, double depression) {
      return Math.min(2.0, (ground ? 0.65 : 0.0) + (valley ? Math.clamp((depression - 0.75) / 4.0, 0.0, 1.0) : 0.0) + (forest && isForest ? 0.7 : 0.0));
   }

   public static double altitude(double height, double limit) {
      double t = Math.clamp(height / Math.max(0.1, limit), 0.0, 1.0);
      return 1.0 - t * t * (3.0 - 2.0 * t);
   }

   public static double approach(double current, double target) {
      return current + (target - current) * 0.035;
   }

   public static double weather(boolean integration, double rain, boolean storm) {
      return integration ? 1.0 + 0.45 * Math.clamp(rain, 0.0, 1.0) + (storm ? 0.3 : 0.0) : 1.0;
   }

   private DynamicMistMath() {
   }
}
