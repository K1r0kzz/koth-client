package dev.koth.engine.utils.visualfx;

public final class LavafallMistMath {
   public static boolean aboveLava(double relativeY, double fluidHeight) {
      return relativeY >= fluidHeight + 0.01;
   }

   public static int cap(String quality) {
      return quality.equals("Low") ? 64 : (quality.equals("High") ? 192 : 128);
   }

   public static double strength(boolean impact, int fallHeight, int neighbours) {
      return Math.min(3.0, 0.35 + Math.clamp((long)neighbours, 0, 4) * 0.13 + (impact ? 0.65 + Math.log1p(Math.max(0, fallHeight)) * 0.4 : 0.0));
   }

   public static double fade(double age, double life) {
      return Math.clamp(age / 10.0, 0.0, 1.0) * Math.clamp((life - age) / Math.max(10.0, life * 0.3), 0.0, 1.0);
   }

   public static int ember(double age) {
      double t = Math.clamp(age, 0.0, 1.0);
      return 0xFF0000 | (int)(190.0 * (1.0 - t) + 35.0 * t) << 8 | (int)(65.0 * (1.0 - t));
   }

   public static int haze(boolean heat, boolean mist) {
      return heat ? 1 : (mist ? 2 : 0);
   }

   private LavafallMistMath() {
   }
}
