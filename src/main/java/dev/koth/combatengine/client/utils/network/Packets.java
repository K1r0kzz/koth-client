package dev.koth.combatengine.client.utils.network;

import dev.koth.combatengine.client.MinecraftAccess;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;

public final class Packets implements MinecraftAccess {
   private static final double RELATIVE_COORDINATE_SCALE = 4096.0;

   public static void send(Packet<?> packet) {
      MinecraftClient client = CLIENT;
      if (client.getNetworkHandler() != null) {
         client.getNetworkHandler().sendPacket(packet);
      }
   }

   public static double applyRelativeDelta(double coordinate, long delta) {
      return delta == 0L ? coordinate : (Math.round(coordinate * 4096.0) + delta) / 4096.0;
   }
}
