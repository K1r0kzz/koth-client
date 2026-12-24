package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Entity.class})
public abstract class EntityShockwaveMixin {
   private static final String FALL_ON = "Lnet/minecraft/world/level/block/Block;fallOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;D)V";

   @Inject(
      method = {"fall(DZLnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/block/Block;onLandedUpon(Lnet/minecraft/world/World;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/Entity;D)V"
      )}
   )
   private void kothv$shockwaveLand(double fallSpeed, boolean onGround, BlockState state, BlockPos pos, CallbackInfo info) {
      Entity entity = (Entity)(Object)this;
      ClientBridge.shockwaveWavesOnLand(entity, entity.fallDistance);
   }

   @Inject(
      method = {"playStepSounds(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)V"},
      at = {@At("HEAD")}
   )
   private void kothv$shockwaveStep(BlockPos pos, BlockState state, CallbackInfo info) {
      ClientBridge.shockwaveWavesOnStep((Entity)(Object)this);
   }
}
