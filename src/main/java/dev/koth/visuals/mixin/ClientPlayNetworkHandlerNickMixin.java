package dev.koth.visuals.mixin;

import dev.koth.visuals.client.nickhider.NickHiderManager;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket.Entry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayNetworkHandler.class})
public abstract class ClientPlayNetworkHandlerNickMixin {
   @Inject(
      method = {"onPlayerList(Lnet/minecraft/network/packet/s2c/play/PlayerListS2CPacket;)V"},
      at = {@At("TAIL")}
   )
   private void kothv$playersChanged(PlayerListS2CPacket playerListS2CPacket, CallbackInfo info) {
      for (var playerAdditionEntry : playerListS2CPacket.getPlayerAdditionEntries()) {
         NickHiderManager.meet(playerAdditionEntry.profile());
      }

      if (!playerListS2CPacket.getPlayerAdditionEntries().isEmpty()) {
         NickHiderManager.playersChanged();
      }
   }
}
