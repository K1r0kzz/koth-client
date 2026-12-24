package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({AbstractFireBlock.class})
public abstract class AbstractFireBlockNoSmokeMixin {
   private static final String ADD_PARTICLE = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V";

   @WrapWithCondition(
      method = {"randomDisplayTick(Lnet/minecraft/block/BlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/random/Random;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/World;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"
      )}
   )
   private boolean kothv$noSmoke(World world, ParticleEffect particleEffect, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {
      return !ClientBridge.fireSpriteRecolorActive();
   }
}
