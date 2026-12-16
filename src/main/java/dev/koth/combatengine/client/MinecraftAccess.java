package dev.koth.combatengine.client;

import dev.koth.combatengine.client.platform.Platform;
import net.minecraft.client.MinecraftClient;

public interface MinecraftAccess {
   MinecraftClient CLIENT = MinecraftClient.getInstance();

   static void setTickSpeed(float multiplier) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client != null) {
         if (client.getRenderTickCounter() instanceof Platform.TickControl control) {
            control.setTickSpeedMultiplier(multiplier);
         }
      }
   }
}
