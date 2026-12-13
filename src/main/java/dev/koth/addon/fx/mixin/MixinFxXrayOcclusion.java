package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.module.impl.render.XrayModule;
import net.minecraft.client.render.chunk.ChunkOcclusionDataBuilder;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Xray turns off chunk occlusion (Xray part of KothVisuals MixinVisGraph). */
@Mixin(value = ChunkOcclusionDataBuilder.class)
abstract class MixinFxXrayOcclusion {
   @Inject(method = "markClosed", at = @At("HEAD"), cancellable = true)
   private void kothFx$noOcclusion(BlockPos pos, CallbackInfo ci) {
      if (XrayModule.active != null) ci.cancel();
   }
}
