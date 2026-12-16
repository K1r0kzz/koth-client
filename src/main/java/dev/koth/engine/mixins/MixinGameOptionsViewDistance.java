package dev.koth.engine.mixins;

import dev.koth.engine.categories.visuals.CustomWorld;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({GameOptions.class})
public class MixinGameOptionsViewDistance {
   @Inject(
      method = {"method_38521()I"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothe$clampViewDistance(CallbackInfoReturnable<Integer> callbackInfoReturnable) {
      CustomWorld cw = CustomWorld.getCustomWorld();
      if (cw != null && cw.isBase()) {
         int original = callbackInfoReturnable.getReturnValueI();
         int chunks = Math.max(2, (int)(cw.getFogEnd() / 16.0F));
         callbackInfoReturnable.setReturnValue(Math.min(chunks, original));
      }
   }
}
