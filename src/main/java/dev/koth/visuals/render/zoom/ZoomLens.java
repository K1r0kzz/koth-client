package dev.koth.visuals.render.zoom;

public final class ZoomLens {
   public static final double MIN = 1.25;
   public static final double MAX = 32.0;
   private boolean down;
   private boolean active;
   private double targetFactor = 4.0;
   private double position;
   private double velocity;

   public boolean active() {
      return this.active;
   }

   public double factor() {
      return Math.exp(this.position);
   }

   public double targetFactor() {
      return this.targetFactor;
   }

   public void press(boolean toggle, double targetFactor) {
      if (!this.down) {
         this.down = true;
         this.active = !toggle || !this.active;
         if (this.active) {
            this.targetFactor = clamp(targetFactor);
         }
      }
   }

   public void release(boolean toggle) {
      this.down = false;
      if (!toggle) {
         this.active = false;
      }
   }

   public void cancel() {
      this.active = this.down = false;
   }

   public void reset() {
      this.cancel();
      this.position = this.velocity = 0.0;
   }

   public void scroll(double steps, double step) {
      if (this.active && Double.isFinite(steps) && Double.isFinite(step)) {
         this.targetFactor = clamp(this.targetFactor * Math.exp(Math.max(-32.0, Math.min(32.0, steps * Math.log1p(step)))));
      }
   }

   public void advance(double deltaLastFrame, double duration) {
      double position = this.active ? Math.log(this.targetFactor) : 0.0;
      if (duration <= 0.0) {
         this.position = position;
         this.velocity = 0.0;
      } else if (Double.isFinite(deltaLastFrame) && !(deltaLastFrame <= 0.0)) {
         double omega = 6.64 / duration;
         double deltaPosition = this.position - position;
         double velocity = this.velocity + omega * deltaPosition;
         double decay = Math.exp(-omega * deltaLastFrame);
         this.position = position + (deltaPosition + velocity * deltaLastFrame) * decay;
         this.velocity = (this.velocity - omega * velocity * deltaLastFrame) * decay;
         if (this.position < 0.0 || this.position > Math.log(32.0)) {
            this.position = Math.max(0.0, Math.min(Math.log(32.0), this.position));
            this.velocity = 0.0;
         }

         if (Math.abs(this.position - position) < 1.0E-5 && Math.abs(this.velocity) < 1.0E-4) {
            this.position = position;
            this.velocity = 0.0;
         }
      }
   }

   public static float zoomFov(float mountFovFov, double magnification) {
      return magnification <= 1.0 ? mountFovFov : (float)Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(mountFovFov) / 2.0) / magnification));
   }

   private static double clamp(double targetFactor) {
      return Double.isFinite(targetFactor) ? Math.max(1.25, Math.min(32.0, targetFactor)) : 4.0;
   }
}
