package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientConnection.class})
public class ClientConnectionMixin {
   @Unique
   private boolean kothc$resendingWithoutFlush;

   @Inject(
      method = {"handlePacket"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static <T extends PacketListener> void beforeHandlePacket(Packet<T> packet, PacketListener listener, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         PacketReceiveEvent event = new PacketReceiveEvent(packet);
         event.post();
         if (event.cancelled) {
            callback.cancel();
         }
      }
   }

   @Inject(
      method = {"send(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void beforeSend(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         if (!this.kothc$resendingWithoutFlush) {
            PacketSendEvent event = new PacketSendEvent(packet);
            event.post();
            if (event.cancelled) {
               callback.cancel();
            } else if (flush && !event.shouldFlush()) {
               callback.cancel();
               this.kothc$resendingWithoutFlush = true;

               try {
                  ((ClientConnection)(Object)this).send(packet, listener, false);
               } finally {
                  this.kothc$resendingWithoutFlush = false;
               }
            }
         }
      }
   }
}
