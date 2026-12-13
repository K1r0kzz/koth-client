package dev.koth.simon.rotation;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;

/** chat-v4 gg.simon.rotation.PlayerMouseRotationApplier (FreeLook sync dropped: KOTH has no FreeLookHudModule). */
public class PlayerMouseRotationApplier {
   public static void applyMouseDelta(PlayerEntity player, float yawDelta, float pitchDelta) {
      float previousPitch = player.getPitch();
      float previousYaw = player.getYaw();
      player.setYaw((float)(player.getYaw() + yawDelta * 0.15));
      player.setPitch((float)(player.getPitch() - pitchDelta * 0.15));
      if (player.getPitch() < -90.0F) {
         player.setPitch(-90.0F);
      }

      if (player.getPitch() > 90.0F) {
         player.setPitch(90.0F);
      }

      player.lastPitch = player.lastPitch + player.getPitch() - previousPitch;
      player.lastYaw = player.lastYaw + player.getYaw() - previousYaw;
      player.setHeadYaw(player.getYaw());
      player.lastHeadYaw = player.headYaw;
   }

   public static void setLocalPlayerRotation(float yaw, float pitch) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      float previousPitch = player.getPitch();
      float previousYaw = player.getYaw();
      player.setYaw(yaw);
      player.setPitch(pitch);
      if (player.getPitch() < -90.0F) {
         player.setPitch(-90.0F);
      }

      if (player.getPitch() > 90.0F) {
         player.setPitch(90.0F);
      }

      player.lastPitch = player.lastPitch + player.getPitch() - previousPitch;
      player.lastYaw = player.lastYaw + player.getYaw() - previousYaw;
   }

   public static void applyTrackedMouseDelta(float yawDelta, float pitchDelta) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      float trackedPitch = RotationManager.getViewPitch(player);
      float trackedYaw = RotationManager.getViewYaw(player);
      player.setYaw((float)(trackedYaw + yawDelta * 0.15));
      player.setPitch((float)(trackedPitch - pitchDelta * 0.15));
      if (player.getPitch() < -90.0F) {
         player.setPitch(-90.0F);
      }

      if (player.getPitch() > 90.0F) {
         player.setPitch(90.0F);
      }

      player.lastPitch = player.lastPitch + player.getPitch() - trackedPitch;
      player.lastYaw = player.lastYaw + player.getYaw() - trackedYaw;
   }

   public static void applyLocalMouseDelta(float yawDelta, float pitchDelta) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      float previousPitch = player.getPitch();
      float previousYaw = player.getYaw();
      player.setYaw((float)(player.getYaw() + yawDelta * 0.15));
      player.setPitch((float)(player.getPitch() - pitchDelta * 0.15));
      if (player.getPitch() < -90.0F) {
         player.setPitch(-90.0F);
      }

      if (player.getPitch() > 90.0F) {
         player.setPitch(90.0F);
      }

      player.lastPitch = player.lastPitch + player.getPitch() - previousPitch;
      player.lastYaw = player.lastYaw + player.getYaw() - previousYaw;
   }
}
