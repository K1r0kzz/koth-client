package dev.koth.combatengine.client.gui.dashboard;

public final class DashboardColors {
   private DashboardColors() {
   }

   public static float brightness(int color) {
      return Math.max(color >> 16 & 0xFF, Math.max(color >> 8 & 0xFF, color & 0xFF)) / 255.0F;
   }

   public static int interpolate(int from, int to, float progress) {
      float amount = Math.clamp(progress, 0.0F, 1.0F);
      int alpha = Math.round((from >>> 24 & 0xFF) + ((to >>> 24 & 0xFF) - (from >>> 24 & 0xFF)) * amount);
      int red = Math.round((from >>> 16 & 0xFF) + ((to >>> 16 & 0xFF) - (from >>> 16 & 0xFF)) * amount);
      int green = Math.round((from >>> 8 & 0xFF) + ((to >>> 8 & 0xFF) - (from >>> 8 & 0xFF)) * amount);
      int blue = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * amount);
      return alpha << 24 | red << 16 | green << 8 | blue;
   }

   public static int multiplyAlpha(int color, float opacity) {
      int alpha = Math.round((color >>> 24 & 0xFF) * opacity);
      return color & 16777215 | alpha << 24;
   }
}
