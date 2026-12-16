package dev.koth.engine.utils;

import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;

public class AutoVanish {
   private boolean autoVanishActive;
   public final Packet<?> packet;
   public final ClientConnection connection;

   public boolean isFlag() {
      return this.autoVanishActive;
   }

   public AutoVanish(Packet<?> vanishPacket) {
      this(vanishPacket, null);
   }

   public AutoVanish(Packet<?> vanishPacket, ClientConnection connection) {
      this.packet = vanishPacket;
      this.connection = connection;
   }

   public void updateFlag() {
      this.autoVanishActive = true;
   }
}
