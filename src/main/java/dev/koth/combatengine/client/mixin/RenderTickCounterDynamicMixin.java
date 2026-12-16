package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.platform.Platform;
import net.minecraft.client.render.RenderTickCounter.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Dynamic.class})
public class RenderTickCounterDynamicMixin implements Platform.TickControl {
   @Shadow
   private float dynamicDeltaTicks;
   @Unique
   private float kothc$tickSpeedMultiplier = 1.0F;

   @Inject(
      method = {"beginRenderTick(J)I"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/client/render/RenderTickCounter$Dynamic;lastTimeMillis:J",
         ordinal = 1
      )}
   )
   private void scaleFrameDuration(long timeMillis, CallbackInfoReturnable<Integer> callback) {
      this.dynamicDeltaTicks = this.dynamicDeltaTicks * this.getTickSpeedMultiplier();
   }

   @Override
   public float getTickSpeedMultiplier() {
      return this.kothc$tickSpeedMultiplier;
   }

   @Override
   public void setTickSpeedMultiplier(float multiplier) {
      this.kothc$tickSpeedMultiplier = multiplier;
   }
}
