package dev.koth.engine.mixins;

import dev.koth.engine.utils.WaterKothUtils;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WorldRenderer.class})
public abstract class MixinWorldRendererWater {
   @Inject(
      method = {"method_3295(IIIZ)V"},
      at = {@At("HEAD")},
      require = 0
   )
   private void kothe$waterSectionDirty(
      int kothwaterSectionValue, int kothwaterSectionValue2, int kothwaterSectionValue3, boolean kothwaterSectionFlag, CallbackInfo callbackInfo
   ) {
      WaterKothUtils.handleChunkHash(kothwaterSectionValue, kothwaterSectionValue2, kothwaterSectionValue3);
   }
}
