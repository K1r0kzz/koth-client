package dev.koth.engine.mixins;

import dev.koth.engine.utils.visualfx.Shockwave;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {Camera.class},
   priority = 900
)
public abstract class MixinShockwaveCamera {
   @Shadow
   protected abstract void method_19325(float var1, float var2);

   @Inject(
      method = {"update"},
      at = {@At("TAIL")}
   )
   private void koth$landingShake(World world, Entity entity, boolean third, boolean inverse, float delta, CallbackInfo ci) {
      double shake = Shockwave.shake();
      if (shake != 0.0) {
         Camera camera = (Camera)(Object)this;
         this.method_19325(camera.getYaw(), camera.getPitch() + (float)shake);
      }
   }
}
