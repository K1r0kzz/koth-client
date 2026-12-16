package dev.koth.engine.mixins;

import dev.koth.engine.categories.visuals.CustomWorld;
import net.minecraft.client.world.ClientWorld.Properties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Properties.class})
public class MixinClientWorldProperties {
   @Inject(
      method = {"method_217()J"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothe$timeOfDay(CallbackInfoReturnable<Long> callbackInfoReturnable) {
      CustomWorld cw = CustomWorld.getCustomWorld();
      if (cw != null) {
         callbackInfoReturnable.setReturnValue(cw.getValueJ(callbackInfoReturnable.getReturnValueJ()));
      }
   }
}
