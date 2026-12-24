package dev.koth.visuals.module.impl.cosmetics.skins3d;

final class MaskDrop {
   static final double HALF_X = 0.205;
   static final double HALF_Z = 0.27;
   static final double HEIGHT = 0.075;
   double x;
   double y;
   double z;
   double vx;
   double vy;
   double vz;
   float yaw;
   float pitch;
   float roll;
   boolean resting;
   int bounces;
   transient double oldX;
   transient double oldY;
   transient double oldZ;
   transient float oldYaw;
   transient float oldPitch;
   transient float oldRoll;

   MaskDrop(double positionX, double positionY, double positionZ, double vx, double vy, double vz, float bodyYaw) {
      this.x = positionX;
      this.y = positionY;
      this.z = positionZ;
      this.vx = vx;
      this.vy = vy;
      this.vz = vz;
      this.yaw = bodyYaw;
      this.pitch = -0.6F;
      this.snapshot();
   }

   void snapshot() {
      this.oldX = this.x;
      this.oldY = this.y;
      this.oldZ = this.z;
      this.oldYaw = this.yaw;
      this.oldPitch = this.pitch;
      this.oldRoll = this.roll;
   }

   void tick(MaskDrop.MoveStep moveStep) {
      this.snapshot();
      if (this.resting) {
         if (moveStep.move(this.x, this.y, this.z, 0.0, -0.025, 0.0).y() > -0.024) {
            return;
         }

         this.resting = false;
         this.bounces = 1;
      }

      this.vy -= 0.035;
      MaskDrop.DropPoint dropPoint = moveStep.move(this.x, this.y, this.z, this.vx, this.vy, this.vz);
      this.x = this.x + dropPoint.x();
      this.y = this.y + dropPoint.y();
      this.z = this.z + dropPoint.z();
      boolean negativeVy = this.vy < 0.0 && Math.abs(dropPoint.y() - this.vy) > 1.0E-7;
      if (Math.abs(dropPoint.x() - this.vx) > 1.0E-7) {
         this.vx *= -0.14;
      }

      if (Math.abs(dropPoint.z() - this.vz) > 1.0E-7) {
         this.vz *= -0.14;
      }

      if (Math.abs(dropPoint.y() - this.vy) > 1.0E-7) {
         this.vy = negativeVy && this.bounces++ == 0 ? Math.min(0.075, -this.vy * 0.15) : 0.0;
      }

      this.vx *= negativeVy ? 0.5 : 0.98;
      this.vy *= 0.98;
      this.vz *= negativeVy ? 0.5 : 0.98;
      if (negativeVy) {
         this.pitch *= 0.35F;
         this.roll *= 0.35F;
         if (this.vy == 0.0 && this.vx * this.vx + this.vz * this.vz < 1.0E-4) {
            this.resting = true;
            this.vx = this.vy = this.vz = 0.0;
            this.pitch = this.roll = 0.0F;
         }
      } else {
         this.yaw += 0.12F;
         this.pitch += 0.18F;
         this.roll += 0.11F;
      }
   }

   boolean valid() {
      return finite(this.x, 3.0E7)
         && finite(this.y, 3.0E7)
         && finite(this.z, 3.0E7)
         && finite(this.vx, 4.0)
         && finite(this.vy, 8.0)
         && finite(this.vz, 4.0)
         && Float.isFinite(this.yaw)
         && Float.isFinite(this.pitch)
         && Float.isFinite(this.roll)
         && this.bounces >= 0;
   }

   private static boolean finite(double coordinate, double limit) {
      return Double.isFinite(coordinate) && Math.abs(coordinate) <= limit;
   }

   record DropPoint(double x, double y, double z) {
   }

   @FunctionalInterface
   interface MoveStep {
      MaskDrop.DropPoint move(double x, double y, double z, double vx, double vy, double vz);
   }
}
