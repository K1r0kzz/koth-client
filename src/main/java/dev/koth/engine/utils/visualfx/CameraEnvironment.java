package dev.koth.engine.utils.visualfx;

import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;

public final class CameraEnvironment {
   public static boolean surface() {
      MinecraftClient c = MinecraftClient.getInstance();
      return c.world != null && surface(c.gameRenderer.getCamera().getSubmersionType());
   }

   public static boolean surface(CameraSubmersionType type) {
      return type == CameraSubmersionType.NONE;
   }

   private CameraEnvironment() {
   }
}
