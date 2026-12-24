package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({MinecraftClient.class})
public abstract class MinecraftClientKnivesMixin {
   @Inject(
      method = {"doAttack()Z"},
      at = {@At("HEAD")}
   )
   private void kothv$knifeAttackStarts(CallbackInfoReturnable<Boolean> cir) {
      ClientBridge.swingControllerAttackStarts();
   }

   @Inject(
      method = {"doAttack()Z"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/ClientPlayerEntity;swingHand(Lnet/minecraft/util/Hand;)V"
      )}
   )
   private void kothv$knifeAttackSwings(CallbackInfoReturnable<Boolean> cir) {
      ClientBridge.swingControllerAttackSwings();
   }
}
