package dev.koth.combatengine.client.utils;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public record Rotation(float yaw, float pitch) {
   public Rotation(float yaw, float pitch) {
      pitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
      this.yaw = yaw;
      this.pitch = pitch;
   }

   public static Rotation lookingAt(Vec3d origin, Vec3d target) {
      Vec3d direction = target.subtract(origin);
      double horizontalDistance = Math.hypot(direction.x, direction.z);
      return new Rotation(
         MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90.0F),
         MathHelper.wrapDegrees((float)(-Math.toDegrees(Math.atan2(direction.y, horizontalDistance))))
      );
   }

   public Rotation relativeTo(Rotation reference) {
      float referenceYaw = MathHelper.wrapDegrees(reference.yaw);
      return new Rotation(referenceYaw + MathHelper.wrapDegrees(this.yaw - referenceYaw), this.pitch);
   }

   public float yawDifferenceTo(Rotation target) {
      return MathHelper.wrapDegrees(target.yaw - this.yaw);
   }

   public Rotation stepToward(Rotation target, float maxYawStep, float maxPitchStep) {
      float yawDifference = MathHelper.wrapDegrees(target.yaw - this.yaw);
      float nextYaw = this.yaw + MathHelper.clamp(yawDifference, -maxYawStep, maxYawStep);
      float pitchDifference = target.pitch - this.pitch;
      float nextPitch = this.pitch + MathHelper.clamp(pitchDifference, -maxPitchStep, maxPitchStep);
      return new Rotation(nextYaw, nextPitch);
   }
}
