package dev.koth.engine.utils.visualfx;

public final class PollenDriftMath {
   public static boolean supported(String biome) {
      return biome.equals("minecraft:flower_forest") || biome.equals("minecraft:meadow");
   }

   public static double sunlight(int sky, long time, double rain) {
      double daylight = Math.clamp(Math.cos((Math.floorMod(time, 24000) - 6000) / 24000.0 * Math.PI * 2.0) * 2.0, 0.0, 1.0);
      return 0.15 + 0.85 * Math.clamp(sky / 15.0, 0.0, 1.0) * daylight * (1.0 - Math.clamp(rain, 0.0, 1.0) * 0.6);
   }

   public static int tint(int rgb, double white) {
      double w = Math.clamp(white, 0.0, 1.0);
      return (int)((rgb >> 16 & 0xFF) * (1.0 - w) + 255.0 * w) << 16
         | (int)((rgb >> 8 & 0xFF) * (1.0 - w) + 255.0 * w) << 8
         | (int)((rgb & 0xFF) * (1.0 - w) + 255.0 * w);
   }

   private PollenDriftMath() {
   }
}
