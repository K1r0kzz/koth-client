package dev.koth.engine.utils.visualfx;

public final class FocusMath {
   public static double approach(double current, double target, double speed, double dt, boolean smooth) {
      target = Math.clamp(target, 0.1, 512.0);
      return smooth ? current + (target - current) * (1.0 - Math.exp(-Math.clamp(speed, 0.5, 15.0) * Math.clamp(dt, 0.0, 0.1))) : target;
   }

   public static double coc(double depth, double focus, double range, boolean foreground, boolean background) {
      double delta = depth - focus;
      if ((!(delta < 0.0) || foreground) && (!(delta >= 0.0) || background)) {
         double t = Math.clamp((Math.abs(delta) - range * 0.5) / Math.max(0.01, range * 2.0), 0.0, 1.0);
         return t * t * (3.0 - 2.0 * t);
      } else {
         return 0.0;
      }
   }

   public static int samples(String quality) {
      return quality.equals("Low") ? 8 : (quality.equals("High") ? 24 : 16);
   }

   private FocusMath() {
   }
}
