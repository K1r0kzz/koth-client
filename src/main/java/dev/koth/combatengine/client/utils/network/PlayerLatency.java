package dev.koth.combatengine.client.utils.network;

import dev.koth.combatengine.client.MinecraftAccess;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

public final class PlayerLatency {
   public static int milliseconds() {
      MinecraftClient client = MinecraftAccess.CLIENT;
      if (client.player != null && client.getNetworkHandler() != null) {
         PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
         return entry == null ? 0 : entry.getLatency();
      } else {
         return 0;
      }
   }

   public static int ticks() {
      return Math.round(milliseconds() / 50.0F);
   }
}
