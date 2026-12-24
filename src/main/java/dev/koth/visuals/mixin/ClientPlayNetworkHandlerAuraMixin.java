package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRotationS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayNetworkHandler.class})
public abstract class ClientPlayNetworkHandlerAuraMixin {
   @Inject(
      method = {"onPlayerPositionLook(Lnet/minecraft/network/packet/s2c/play/PlayerPositionLookS2CPacket;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$auraTeleported(PlayerPositionLookS2CPacket playerPositionLookS2CPacket, CallbackInfo info) {
      if (MinecraftClient.getInstance().player != null) {
         ClientBridge.rotationManagerServerHasView(MinecraftClient.getInstance().player);
      }
   }

   @Inject(
      method = {"onPlayerRotation(Lnet/minecraft/network/packet/s2c/play/PlayerRotationS2CPacket;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$auraTurned(PlayerRotationS2CPacket playerRotationS2CPacket, CallbackInfo info) {
      if (MinecraftClient.getInstance().player != null) {
         ClientBridge.rotationManagerServerHasView(MinecraftClient.getInstance().player);
      }
   }
}
