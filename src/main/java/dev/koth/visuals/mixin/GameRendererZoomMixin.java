package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.zoom.ZoomLens;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({GameRenderer.class})
public abstract class GameRendererZoomMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothv$zoomFrame(RenderTickCounter renderTickCounter, boolean tick, CallbackInfo info) {
      ModuleManager.ZOOM.frame();
   }

   @Inject(
      method = {"getFov(Lnet/minecraft/client/render/Camera;FZ)F"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$zoomFov(Camera camera, float tickProgress, boolean shouldSetReturnValue, CallbackInfoReturnable<Float> cir) {
      if (shouldSetReturnValue) {
         cir.setReturnValue(ZoomLens.zoomFov(cir.getReturnValueF(), ModuleManager.ZOOM.magnification()));
      }
   }

   @ModifyExpressionValue(
      method = {"renderHand(FZLorg/joml/Matrix4f;)V"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/client/option/GameOptions;hudHidden:Z"
      )}
   )
   private boolean kothv$zoomHideHand(boolean renderHand) {
      return renderHand || ModuleManager.ZOOM.hidesHand();
   }
}
