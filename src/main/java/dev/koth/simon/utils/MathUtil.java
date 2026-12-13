package dev.koth.simon.utils;

import java.util.Random;

/** chat-v4 gg.simon.utils.MathUtil (the methods SilentAura, AutoMace and the rotation system use). */
public final class MathUtil {
   private MathUtil() {
   }

   public static int clamp(int n, int n2, int n3) {
      return n < n2 ? n2 : (n > n3 ? n3 : n);
   }

   public static float clamp(float f, float f2, float f3) {
      return f < f2 ? f2 : (f > f3 ? f3 : f);
   }

   public static double clamp(double d, double d2, double d3) {
      return d < d2 ? d2 : (d > d3 ? d3 : d);
   }

   public static int randomExclusiveUpper(Random random, int n, int n2) {
      return random.nextInt(n2 - n) + n;
   }

   public static double randomRange(Random random, double d, double d2) {
      return d + (d2 - d) * random.nextDouble();
   }

   public static float wrapAngleTo180(float f) {
      if ((f = f % 360.0F) >= 180.0F) {
         f -= 360.0F;
      }

      if (f < -180.0F) {
         f += 360.0F;
      }

      return f;
   }

   public static double wrapAngleTo180(double d) {
      if ((d = d % 360.0) >= 180.0) {
         d -= 360.0;
      }

      if (d < -180.0) {
         d += 360.0;
      }

      return d;
   }

   public static double sqrt(double d) {
      return Math.sqrt(d);
   }
}
