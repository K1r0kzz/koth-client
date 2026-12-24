package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.visuals.module.ModuleManager;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Mouse.class})
public abstract class MouseFreelookMixin {
   @WrapOperation(
      method = {"updateMouse(D)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"
      )}
   )
   private void kothv$turnFreelook(ClientPlayerEntity player, double value, double turnFreelookPlayer, Operation<Void> operation) {
      if (ModuleManager.FREELOOK.engaged()) {
         ModuleManager.FREELOOK.turn(value, turnFreelookPlayer);
      } else {
         operation.call(new Object[]{player, value, turnFreelookPlayer});
      }
   }
}
