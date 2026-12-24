package dev.koth.visuals.mixin;

import dev.koth.visuals.module.ModuleManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({World.class})
public abstract class WorldTimeMixin {
   @Inject(
      method = {"getTimeOfDay()J"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$visibleTime(CallbackInfoReturnable<Long> cir) {
      if (((Object)this) instanceof ClientWorld world && ModuleManager.TIME.appliesTo(world)) {
         cir.setReturnValue(ModuleManager.TIME.visualTime(cir.getReturnValueJ()));
      }
   }
}
