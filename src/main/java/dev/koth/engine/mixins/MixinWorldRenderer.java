package dev.koth.engine.mixins;

import dev.koth.engine.categories.visuals.NoExplosions;
import dev.koth.engine.core.ModuleRegistry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientWorld.class})
public class MixinWorldRenderer {
   @Inject(
      method = {"method_8444(Lnet/minecraft/class_1297;ILnet/minecraft/class_2338;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onProcessWorldEvent(Entity entity, int worldEventValue, BlockPos pos2, int worldEventValue2, CallbackInfo callbackInfo) {
      NoExplosions module = (NoExplosions)ModuleRegistry.getModule(NoExplosions.class);
      if (module != null && module.isEnabled() && worldEventValue == 2003 && module.isOtherExplosions()) {
         callbackInfo.cancel();
      }
   }
}
