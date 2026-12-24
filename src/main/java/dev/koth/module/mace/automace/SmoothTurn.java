package dev.koth.module.mace.automace;

/**
 * A turn the way a hand makes it: the minimum-jerk path (Flash and Hogan) to a point that may move, planned again at every
 * step from the angle, speed and acceleration it has now. It starts from rest, is fastest halfway and comes to rest exactly
 * when the time is up. Limits on speed and acceleration scale both axes alike, so the path stays straight.
 */
public final class SmoothTurn {
   /** Degrees per tick, and degrees per tick gained each tick. */
   private double yawSpeed, pitchSpeed, yawGain, pitchGain;

   public double yawSpeed() {
      return this.yawSpeed;
   }

   public double pitchSpeed() {
      return this.pitchSpeed;
   }

   public void continueFrom(SmoothTurn other) {
      this.yawSpeed = other.yawSpeed;
      this.pitchSpeed = other.pitchSpeed;
      this.yawGain = other.yawGain;
      this.pitchGain = other.pitchGain;
   }

   /**
    * One step of {@code step} ticks.
    *
    * @param ticks   time left for the turn
    * @param top     fastest turn
    * @param pickUp  most speed gained in a tick
    * @param braking most speed lost in a tick
    */
   public void update(double yawError, double pitchError, double ticks, double top, double pickUp, double braking, double step) {
      this.yawGain += jerk(yawError, this.yawSpeed, this.yawGain, ticks) * step;
      this.pitchGain += jerk(pitchError, this.pitchSpeed, this.pitchGain, ticks) * step;
      double over = Math.max(Math.abs(this.yawGain) / (this.yawGain * this.yawSpeed >= 0.0 ? pickUp : braking),
         Math.abs(this.pitchGain) / (this.pitchGain * this.pitchSpeed >= 0.0 ? pickUp : braking));
      if (over > 1.0) {
         this.yawGain /= over;
         this.pitchGain /= over;
      }

      this.yawSpeed += this.yawGain * step;
      this.pitchSpeed += this.pitchGain * step;
      over = Math.max(Math.abs(this.yawSpeed), Math.abs(this.pitchSpeed)) / top;
      if (over > 1.0) {
         this.yawSpeed /= over;
         this.pitchSpeed /= over;
         // At the top speed: nothing left to gain, only to brake.
         this.yawGain = this.yawGain * this.yawSpeed > 0.0 ? 0.0 : this.yawGain;
         this.pitchGain = this.pitchGain * this.pitchSpeed > 0.0 ? 0.0 : this.pitchGain;
      }
   }

   /**
    * The same, with its own limit on each axis: a wide turn sideways does not hold up the way down to the target.
    *
    * @param steep how many times these limits the yaw may use, for a look steeply up or down
    */
   public void updateEachAxis(double yawError, double pitchError, double ticks, double top, double pickUp, double braking, double step, double steep) {
      this.yawGain += jerk(yawError, this.yawSpeed, this.yawGain, ticks) * step;
      this.pitchGain += jerk(pitchError, this.pitchSpeed, this.pitchGain, ticks) * step;
      double overYaw = Math.abs(this.yawGain) / (this.yawGain * this.yawSpeed >= 0.0 ? pickUp * steep : braking * steep);
      double overPitch = Math.abs(this.pitchGain) / (this.pitchGain * this.pitchSpeed >= 0.0 ? pickUp : braking);
      if (overYaw > 1.0) {
         this.yawGain /= overYaw;
      }

      if (overPitch > 1.0) {
         this.pitchGain /= overPitch;
      }

      this.yawSpeed += this.yawGain * step;
      this.pitchSpeed += this.pitchGain * step;
      overYaw = Math.abs(this.yawSpeed) / (top * steep);
      overPitch = Math.abs(this.pitchSpeed) / top;
      if (overYaw > 1.0) {
         this.yawSpeed /= overYaw;
         this.yawGain = this.yawGain * this.yawSpeed > 0.0 ? 0.0 : this.yawGain;
      }

      if (overPitch > 1.0) {
         this.pitchSpeed /= overPitch;
         this.pitchGain = this.pitchGain * this.pitchSpeed > 0.0 ? 0.0 : this.pitchGain;
      }
   }

   private static double jerk(double error, double speed, double gain, double ticks) {
      return 60.0 * error / (ticks * ticks * ticks) - 36.0 * speed / (ticks * ticks) - 9.0 * gain / ticks;
   }
}
