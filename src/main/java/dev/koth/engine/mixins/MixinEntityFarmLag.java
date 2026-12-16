package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.koth.engine.categories.visuals.NoFarmLag;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Entity.class})
public class MixinEntityFarmLag {
   @WrapWithCondition(
      method = {"method_5746()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1937;method_8406(Lnet/minecraft/class_2394;DDDDDD)V"
      )}
   )
   private boolean kothe$noFarmLagSplash(
      World world,
      ParticleEffect particleEffect,
      double kothnoFarmValue,
      double kothnoFarmValue2,
      double kothnoFarmValue3,
      double kothnoFarmValue4,
      double kothnoFarmValue5,
      double kothnoFarmValue6
   ) {
      if (!world.isClient()) {
         return true;
      } else {
         NoFarmLag module = NoFarmLag.getNoFarmLag();
         return module == null || !module.canBase((Entity)(Object)this);
      }
   }
}
