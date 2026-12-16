package dev.koth.engine.utils.visualfx;

public final class LandingImpact {
   private boolean known;
   private boolean grounded;
   private double previousY;
   private double peak;
   private double speed;
   private int air;

   public void reset() {
      this.known = false;
      this.air = 0;
      this.speed = 0.0;
   }

   public double update(double y, boolean ground, boolean excluded, double minimum) {
      if (excluded || !Double.isFinite(y)) {
         this.reset();
         return 0.0;
      } else if (!this.known) {
         this.known = true;
         this.grounded = ground;
         this.previousY = this.peak = y;
         return 0.0;
      } else {
         double dy = y - this.previousY;
         if (Math.abs(dy) > 16.0) {
            this.reset();
            return 0.0;
         } else {
            double result = 0.0;
            if (!ground) {
               if (this.grounded) {
                  this.peak = Math.max(this.previousY, y);
                  this.air = 0;
                  this.speed = 0.0;
               }

               this.peak = Math.max(this.peak, y);
               this.air++;
               this.speed = Math.max(this.speed, -dy);
            } else {
               double distance = this.peak - y;
               if (!this.grounded && this.air >= 2 && distance >= minimum && distance > 0.05) {
                  result = Math.clamp(0.18 + Math.sqrt(distance) * 0.23 + Math.max(this.speed, -dy) * 0.18, 0.0, 1.6);
               }

               this.peak = y;
               this.air = 0;
               this.speed = 0.0;
            }

            this.grounded = ground;
            this.previousY = y;
            return result;
         }
      }
   }
}
