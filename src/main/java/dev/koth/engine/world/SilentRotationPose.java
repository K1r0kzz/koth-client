package dev.koth.engine.world;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

public final class SilentRotationPose {
   private static Object player;
   private static boolean active;
   private static float yaw;
   private static float pitch;
   private static float previousYaw;
   private static float previousPitch;

   public static void tick() {
      ClientPlayerEntity current = MinecraftClient.getInstance().player;
      if (current == null) {
         player = null;
         active = false;
      } else if (player == current && MathClampUtils.isClampActive()) {
         previousYaw = yaw;
         previousPitch = pitch;
         yaw = MathHelper.wrapDegrees(yaw + MathHelper.wrapDegrees(MathClampUtils.getYaw() - yaw) * 0.4F);
         pitch = MathHelper.clamp(pitch + (MathClampUtils.getClamp() - pitch) * 0.4F, -90.0F, 90.0F);
         active = true;
      } else {
         player = current;
         active = false;
         yaw = previousYaw = current.getYaw();
         pitch = previousPitch = current.getPitch();
      }
   }

   public static boolean active() {
      return active;
   }

   public static float yaw(float delta) {
      return MathHelper.lerpAngleDegrees(delta, previousYaw, yaw);
   }

   public static float pitch(float delta) {
      return MathHelper.lerp(delta, previousPitch, pitch);
   }

   private SilentRotationPose() {
   }
}
