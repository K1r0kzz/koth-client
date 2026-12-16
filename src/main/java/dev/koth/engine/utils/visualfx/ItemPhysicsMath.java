package dev.koth.engine.utils.visualfx;

public final class ItemPhysicsMath {
   private ItemPhysicsMath() {
   }

   public static double random(int id, int channel) {
      int n = id + -1640531527 * (channel + 1);
      n = (n ^ n >>> 16) * -2048144789;
      n = (n ^ n >>> 13) * -1028477387;
      n ^= n >>> 16;
      return Integer.toUnsignedLong(n) / 4.2949673E9F;
   }

   public static int pattern(int id) {
      return (int)(random(id, 0) * 4.0);
   }

   public static double spin(int id, int axis) {
      double weight = switch (pattern(id)) {
         case 0 -> axis == 0 ? 2.8 : (axis == 1 ? 0.45 : 0.3);
         case 1 -> axis == 0 ? 0.35 : (axis == 1 ? 0.55 : 2.6);
         case 2 -> axis == 0 ? 1.15 : (axis == 1 ? 2.5 : 0.8);
         default -> axis == 0 ? 0.45 : (axis == 1 ? 0.8 : 0.5);
      };
      return weight * (0.7 + random(id, axis + 1) * 0.6) * (random(id, axis + 4) < 0.5 ? -1 : 1);
   }

   public static double flutter(int id, double time) {
      return pattern(id) == 3 ? Math.sin(time * (1.5 + random(id, 8)) + phase(id)) * 0.3 : 0.0;
   }

   public static double bounceRate(int id) {
      return 0.8 + random(id, 9) * 0.5;
   }

   public static double bounceStrength(int id) {
      return 0.75 + random(id, 10) * 0.5;
   }

   public static double bounce(double seconds, double strength) {
      return !(seconds < 0.0) && !(seconds >= 0.8)
         ? Math.abs(Math.sin(seconds * Math.PI * 3.0 / 0.8)) * Math.exp(-seconds * 5.0) * 0.18 * Math.clamp(strength, 0.0, 2.0) * (1.0 - seconds / 0.8)
         : 0.0;
   }

   public static float blend(double seconds) {
      return (float)(1.0 - Math.exp(-Math.max(0.0, seconds) * 12.0));
   }

   public static double phase(int id) {
      long n = Integer.toUnsignedLong(id) * 2654435761L;
      return (n & 65535L) / 65536.0 * Math.PI * 2.0;
   }
}
