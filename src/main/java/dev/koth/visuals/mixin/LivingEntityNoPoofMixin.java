package dev.koth.visuals.mixin;

import dev.koth.visuals.render.afterglow.AfterglowManager;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LivingEntity.class})
public abstract class LivingEntityNoPoofMixin {
   @Inject(
      method = {"addDeathParticles()V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$noPoof(CallbackInfo info) {
      if (AfterglowManager.hidesPoof((LivingEntity)(Object)this)) {
         info.cancel();
      }
   }
}
