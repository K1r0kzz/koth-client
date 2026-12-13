package dev.koth.simon.utils;

import dev.koth.simon.rotation.RotationAngles;
import net.minecraft.util.math.Vec3d;

/** chat-v4 gg.simon.utils.RotationVectorMath (H). */
public final class RotationVectorMath {
   private RotationVectorMath() {
   }

   public static RotationAngles H(Vec3d vec3, Vec3d vec32, float f, boolean bl) {
      double[] dArray = new double[]{vec3.getX() - vec32.getX(), vec3.getY() - vec32.getY(), vec3.getZ() - vec32.getZ()};
      double d = Math.atan2(dArray[0], -dArray[2]);
      double d2 = Math.sqrt(dArray[0] * dArray[0] + dArray[2] * dArray[2]);
      double d3 = Math.atan2(dArray[1], d2);
      double d4 = d * (180.0 / Math.PI);
      double d5 = (int)((d4 - f) % 360.0);
      d5 = Math.abs(MathUtil.wrapAngleTo180(d5));
      if (bl && d5 > 90.0) {
         d3 = 90.0;
      }

      return new RotationAngles((float)(d * (180.0 / Math.PI)), (float)(d3 * (180.0 / Math.PI)));
   }
}
