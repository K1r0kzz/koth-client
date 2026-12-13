package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.module.impl.render.XrayModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(value = Block.class)
public abstract class MixinBlock {
   @Inject(method = "shouldDrawSide", at = @At("HEAD"), cancellable = true)
   private static void kothfx$xrayForceFace(BlockState state, BlockState neighborState, Direction direction, CallbackInfoReturnable<Boolean> cir) {
      XrayModule.Snapshot snapshot = XrayModule.active;
      if (snapshot != null && snapshot.isWhitelisted(state.getBlock()) && XrayModule.CURRENT_ALPHA.get()[0] >= 1.0F) {
         cir.setReturnValue(true);
      }
   }
}
