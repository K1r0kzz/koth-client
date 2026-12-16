package dev.koth.combatengine.client.event.network;

import dev.koth.combatengine.client.event.Event;
import net.minecraft.network.packet.Packet;

public class PacketSendEvent extends Event {
   private final Packet<?> packet;
   private boolean flush = true;

   public PacketSendEvent(Packet<?> packet) {
      this.packet = packet;
   }

   public Packet<?> getPacket() {
      return this.packet;
   }

   public boolean shouldFlush() {
      return this.flush;
   }

   public void setFlush(boolean flush) {
      this.flush = flush;
   }
}
