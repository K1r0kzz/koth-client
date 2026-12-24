package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MinecraftClient.class})
public abstract class MinecraftClientAuraMixin {
   @Inject(
      method = {"tick()V"},
      at = {@At("HEAD")}
   )
   private void kothv$auraAim(CallbackInfo info) {
      ClientBridge.silentAuraTick((MinecraftClient)(Object)this);
   }

   @Inject(
      method = {"handleInputEvents()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/MinecraftClient;handleBlockBreaking(Z)V"
      )}
   )
   private void kothv$auraAttack(CallbackInfo info) {
      ClientBridge.silentAuraAttackTick((MinecraftClient)(Object)this);
   }

   @Inject(
      method = {"tick()V"},
      at = {@At("TAIL")}
   )
   private void kothv$auraBody(CallbackInfo info) {
      ClientBridge.silentAuraEndTick((MinecraftClient)(Object)this);
   }
}
