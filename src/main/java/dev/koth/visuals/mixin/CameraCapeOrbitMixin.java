package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.cape.CapeRuntime;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin({Camera.class})
public abstract class CameraCapeOrbitMixin {
   @Shadow
   private boolean thirdPerson;

   @ModifyArgs(
      method = {"update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V",
         ordinal = 1
      )
   )
   private void kothv$capeOrbit(Args args) {
      float orbitAngle = CapeRuntime.devOrbit();
      if (this.thirdPerson && orbitAngle != 0.0F) {
         args.set(0, (Float)args.get(0) + orbitAngle);
      }
   }
}
