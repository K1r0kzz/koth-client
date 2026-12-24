package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({CloudRenderer.class})
public abstract class CloudRendererCyberspaceMixin {
   @Inject(
      method = {"renderClouds(ILnet/minecraft/client/option/CloudRenderMode;FLnet/minecraft/util/math/Vec3d;JF)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$cyberspaceClouds(CallbackInfo info) {
      if (ClientBridge.cyberspaceHidesClouds()) {
         info.cancel();
      }
   }
}
