package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayNetworkHandler.class})
public abstract class ClientPlayNetworkHandlerShockwaveMixin {
   @Inject(
      method = {"onExplosion(Lnet/minecraft/network/packet/s2c/play/ExplosionS2CPacket;)V"},
      at = {@At("TAIL")}
   )
   private void kothv$shockwaveBlast(ExplosionS2CPacket explosionS2CPacket, CallbackInfo info) {
      ClientBridge.shockwaveWavesOnBlast(explosionS2CPacket.center(), explosionS2CPacket.radius());
   }
}
