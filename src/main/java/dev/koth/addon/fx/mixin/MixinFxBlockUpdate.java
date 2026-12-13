package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.event.impl.BlockUpdateEvent;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client block changes for the ported chunk finders (KothVisuals MixinClientLevel). */
@Mixin(value = ClientWorld.class)
abstract class MixinFxBlockUpdate {
   @Inject(method = "updateListeners", at = @At("HEAD"))
   private void kothFx$blockUpdated(BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
      BlockUpdateEvent.dispatch(pos, oldState, newState);
   }
}
