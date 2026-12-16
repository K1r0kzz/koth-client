package dev.koth.engine.utils.visualfx;

public final class AngelWingPose {
   public static double advance(double current, double target, double elapsed, double speed) {
      return target + (current - target) * Math.exp(-Math.max(0.0, elapsed) * 8.0 * speed);
   }

   private AngelWingPose() {
   }
}
