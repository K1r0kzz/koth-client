package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.event.impl.PacketReceiveEvent;
import dev.koth.addon.fx.event.impl.PacketReceiveNettyEvent;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Inbound packets for the ported visuals: the Netty-thread event (leaked block entities) and the queued one
 * handled on the client thread (totem pops). Ported visuals never cancel packets.
 */
@Mixin(value = ClientConnection.class)
abstract class MixinFxPackets {
   @Shadow() public abstract boolean isOpen();
   @Shadow() public abstract NetworkSide getSide();

   @Inject(method = "channelRead0", at = @At("HEAD"))
   private void kothFx$packet(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
      if (this.getSide() != NetworkSide.CLIENTBOUND) return;
      PacketReceiveNettyEvent.dispatchSync(packet);
      PacketReceiveEvent.dispatchAsync(packet, this::isOpen);
   }
}
