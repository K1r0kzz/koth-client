package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LivingEntity.class})
public abstract class LivingEntityJumpCircleMixin {
   @Inject(
      method = {"jump()V"},
      at = {@At("HEAD")}
   )
   private void kothv$jumpCircle(CallbackInfo ci) {
      ClientBridge.jumpCirclesOnJump((LivingEntity)(Object)this);
   }
}
