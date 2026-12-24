package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LivingEntity.class})
public abstract class LivingEntitySwingMixin {
   @Inject(
      method = {"swingHand(Lnet/minecraft/util/Hand;Z)V"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/entity/LivingEntity;handSwingTicks:I",
         opcode = 181
      )}
   )
   private void kothv$swingStarts(Hand hand, boolean fromServer, CallbackInfo info) {
      if (((Object)this) == MinecraftClient.getInstance().player) {
         ClientBridge.handMovementOnSwing(hand, ((LivingEntityInvokerMixin)this).kothv$swingDuration());
         ClientBridge.swingControllerOnSwing();
      }
   }
}
