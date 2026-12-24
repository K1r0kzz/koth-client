package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MinecraftClient.class})
public abstract class MinecraftClientBridgeMixin {
   @Inject(
      method = {"handleInputEvents()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/MinecraftClient;handleBlockBreaking(Z)V"
      )}
   )
   private void kothv$bridgePlace(CallbackInfo ci) {
      ClientBridge.velocityMovementBeforeMovement((MinecraftClient)(Object)this);
   }
}
