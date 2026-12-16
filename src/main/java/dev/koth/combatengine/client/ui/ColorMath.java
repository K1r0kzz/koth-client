package dev.koth.combatengine.client.ui;

public final class ColorMath {
   private ColorMath() {
   }

   public static int multiplyAlpha(int argb, float opacity) {
      int alpha = Math.round((argb >>> 24 & 0xFF) * Math.clamp(opacity, 0.0F, 1.0F));
      return alpha << 24 | argb & 16777215;
   }

   public static int interpolate(int from, int to, float amount) {
      int alpha = interpolateChannel(from >>> 24, to >>> 24, amount);
      int red = interpolateChannel(from >> 16 & 0xFF, to >> 16 & 0xFF, amount);
      int green = interpolateChannel(from >> 8 & 0xFF, to >> 8 & 0xFF, amount);
      int blue = interpolateChannel(from & 0xFF, to & 0xFF, amount);
      return alpha << 24 | red << 16 | green << 8 | blue;
   }

   private static int interpolateChannel(int from, int to, float amount) {
      return Math.clamp((long)Math.round(from + (to - from) * amount), 0, 255);
   }
}
