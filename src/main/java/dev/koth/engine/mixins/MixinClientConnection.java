package dev.koth.engine.mixins;

import dev.koth.engine.categories.combat.CrystalAura;
import dev.koth.engine.categories.movement.Freecam;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.ConnectionTimeUtils;
import dev.koth.engine.utils.InventoryPlayer;
import dev.koth.engine.utils.LightPacketCache;
import dev.koth.engine.utils.SusLiveBlockHook;
import dev.koth.engine.utils.SusOwnCheck;
import dev.koth.engine.world.MathClampUtils;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientConnection.class})
public class MixinClientConnection {
   @Inject(
      method = {"method_10743(Lnet/minecraft/class_2596;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onPacketSend(Packet<?> packet, CallbackInfo callbackInfo) {
      if (MinecraftClient.getInstance().isOnThread() && packet instanceof PlayerInteractItemC2SPacket interact) {
         MinecraftClient client = MinecraftClient.getInstance();
         Module aura = ModuleRegistry.getModule(CrystalAura.class);
         if (aura != null
            && aura.isEnabled()
            && client.player != null
            && client.world != null
            && client.getCameraEntity() == client.player
            && !client.player.hasVehicle()
            && !Freecam.isInstanceFlag()
            && MathClampUtils.isOwnedBy(aura)) {
            AccessorInteractItemRotation mutable = (AccessorInteractItemRotation)interact;
            mutable.koth$setYaw(MathClampUtils.getYaw());
            mutable.koth$setPitch(MathClampUtils.getClamp());
         }
      }

      InventoryPlayer event = new InventoryPlayer(packet, (ClientConnection)(Object)this);
      ModuleRegistry.dispatchPacketSend(event);
      ConnectionTimeUtils.Outbound.handlePacket(event);
      if (event.isFlag()) {
         callbackInfo.cancel();
      } else {
         SusLiveBlockHook.onOutgoingAction((ClientConnection)(Object)this, packet);
      }
   }

   @Inject(
      method = {"method_52906(Lnet/minecraft/class_2596;Lio/netty/channel/ChannelFutureListener;Z)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothOrderOutbound(Packet<?> packet, ChannelFutureListener channelFutureListener, boolean kothOrderFlag, CallbackInfo callbackInfo) {
      if (ConnectionTimeUtils.Outbound.canEventLoop((ClientConnection)(Object)this, packet, channelFutureListener, kothOrderFlag)) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"method_10770(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/class_2596;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onPacketReceive(ChannelHandlerContext channelHandlerContext, Packet<?> packet, CallbackInfo callbackInfo) {
      LightPacketCache.onLightPacket(packet);
      AutoVanish event = new AutoVanish(packet, (ClientConnection)(Object)this);
      ModuleRegistry.dispatchPacketReceive(event);
      if (event.isFlag()) {
         callbackInfo.cancel();
      } else if (packet instanceof PlayerRespawnS2CPacket) {
         SusLiveBlockHook.onRespawnReceived((ClientConnection)(Object)this, packet);
      } else if (packet instanceof PlayerPositionLookS2CPacket) {
         SusOwnCheck.observePositionPacket((ClientConnection)(Object)this);
      } else {
         SusOwnCheck.observeContainerPacket((ClientConnection)(Object)this, packet);
      }
   }

   @Inject(
      method = {"method_10770(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/class_2596;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothHoldInbound(ChannelHandlerContext channelHandlerContext, Packet<?> packet, CallbackInfo callbackInfo) {
      if (ConnectionTimeUtils.Inbound.canConnectionClient((ClientConnection)(Object)this, packet)) {
         callbackInfo.cancel();
      }
   }
}
