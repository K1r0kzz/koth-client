package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.module.impl.render.XrayModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AbstractBlock.AbstractBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(value = AbstractBlockState.class)
public abstract class MixinBlockStateBase {
   @Inject(method = "getAmbientOcclusionLightLevel", at = @At("HEAD"), cancellable = true)
   private void kothfx$xrayNoAmbientOcclusion(BlockView level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
      if (XrayModule.active != null) {
         cir.setReturnValue(1.0F);
      }
   }
}
