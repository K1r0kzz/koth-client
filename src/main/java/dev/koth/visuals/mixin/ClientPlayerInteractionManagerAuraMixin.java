package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientPlayerInteractionManager.class})
public abstract class ClientPlayerInteractionManagerAuraMixin {
   @ModifyArg(
      method = {"method_41929(Lnet/minecraft/util/Hand;Lnet/minecraft/entity/player/PlayerEntity;Lorg/apache/commons/lang3/mutable/MutableObject;I)Lnet/minecraft/network/packet/Packet;"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/packet/c2s/play/PlayerInteractItemC2SPacket;<init>(Lnet/minecraft/util/Hand;IFF)V"
      ),
      index = 2
   )
   private float kothv$itemYaw(float yaw) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return player == null ? yaw : ClientBridge.rotationManagerPacketViewYaw(player, yaw);
   }

   @Inject(
      method = {"interactItem(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"},
      at = {@At("RETURN")}
   )
   private void kothv$auraUsedItem(PlayerEntity playerEntity, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
      if (playerEntity instanceof ClientPlayerEntity player && !player.isSpectator()) {
         ClientBridge.rotationManagerServerHasItemView(player);
      }
   }
}
