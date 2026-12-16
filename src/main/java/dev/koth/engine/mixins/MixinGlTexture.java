package dev.koth.engine.mixins;

import dev.koth.engine.render.KothRoundedUtils;
import net.minecraft.client.texture.GlTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GlTexture.class})
public class MixinGlTexture {
   @Inject(
      at = {@At("HEAD")},
      method = {"close()V"}
   )
   private void kothe$flushBeforeClose(CallbackInfo callbackInfo) {
      KothRoundedUtils.updateRenderThread();
   }
}
