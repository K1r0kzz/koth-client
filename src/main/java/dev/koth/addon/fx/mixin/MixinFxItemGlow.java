package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.module.impl.render.ItemEspModule;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item ESP glow and glow colour (Item ESP part of KothVisuals MixinEntity). */
@Mixin(value = Entity.class)
abstract class MixinFxItemGlow {
   @Inject(method = "isGlowing", at = @At("HEAD"), cancellable = true)
   private void kothFx$glowing(CallbackInfoReturnable<Boolean> cir) {
      Entity self = (Entity)(Object)this;
      if (self.getEntityWorld().isClient() && ItemEspModule.shouldGlow(self)) cir.setReturnValue(true);
   }

   @Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
   private void kothFx$teamColor(CallbackInfoReturnable<Integer> cir) {
      Entity self = (Entity)(Object)this;
      if (self.getEntityWorld().isClient() && ItemEspModule.shouldGlow(self)) cir.setReturnValue(ItemEspModule.glowColor(self));
   }
}
