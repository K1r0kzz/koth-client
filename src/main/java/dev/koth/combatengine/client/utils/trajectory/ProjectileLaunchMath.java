package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class ProjectileLaunchMath {
   private ProjectileLaunchMath() {
   }

   public static Vec3d bowVelocity(float pitch, float yaw, float speed) {
      float x = -MathHelper.sin(yaw * (float) (Math.PI / 180.0)) * MathHelper.cos(pitch * (float) (Math.PI / 180.0));
      float y = -MathHelper.sin(pitch * (float) (Math.PI / 180.0));
      float z = MathHelper.cos(yaw * (float) (Math.PI / 180.0)) * MathHelper.cos(pitch * (float) (Math.PI / 180.0));
      return new Vec3d(x, y, z).normalize().multiply(speed);
   }
}
