package dev.koth.combatengine.client.modules.impl.render;

public final class TrailMath {
   private TrailMath() {
   }

   public static double squaredDistance(double x1, double y1, double z1, double x2, double y2, double z2) {
      double dx = x2 - x1;
      double dy = y2 - y1;
      double dz = z2 - z1;
      return dx * dx + dy * dy + dz * dz;
   }

   public static int packArgb(int red, int green, int blue, int alpha) {
      return (alpha & 0xFF) << 24 | (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
   }

   public static int fadeAlpha(int alpha, long nowMillis, long sampleMillis, long lifetimeMillis) {
      float remaining = 1.0F - (float)(nowMillis - sampleMillis) / (float)lifetimeMillis;
      return Math.round(alpha * Math.clamp(remaining, 0.0F, 1.0F));
   }
}
