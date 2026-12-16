package dev.koth.engine.utils.visualfx;

import java.awt.Color;

public final class Colors {
   public static int alpha(int color, double a) {
      return (int)(Math.max(0.0, Math.min(1.0, a)) * 255.0) << 24 | color & 16777215;
   }

   public static int mix(int a, int b, double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return 0xFF000000
         | (int)((a >> 16 & 0xFF) * (1.0 - t) + (b >> 16 & 0xFF) * t) << 16
         | (int)((a >> 8 & 0xFF) * (1.0 - t) + (b >> 8 & 0xFF) * t) << 8
         | (int)((a & 0xFF) * (1.0 - t) + (b & 0xFF) * t);
   }

   public static int parse(String hex) {
      try {
         return 0xFF000000 | Integer.parseInt(hex.replace("#", ""), 16);
      } catch (Exception var2) {
         return -4682497;
      }
   }

   public static int rainbow(double t) {
      return Color.HSBtoRGB((float)(t - Math.floor(t)), 0.5F, 1.0F) | 0xFF000000;
   }

   private Colors() {
   }
}
