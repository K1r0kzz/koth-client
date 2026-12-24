package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({InGameOverlayRenderer.class})
public abstract class InGameOverlayRendererLowFireMixin {
   private static final String RENDER_FIRE = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V";

   @WrapOperation(
      method = {"renderOverlays(ZFLnet/minecraft/client/render/command/OrderedRenderCommandQueue;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/hud/InGameOverlayRenderer;renderFireOverlay(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/texture/Sprite;)V"
      )}
   )
   private void kothv$lowFire(MatrixStack matrices, VertexConsumerProvider vertexConsumerProvider, Sprite sprite, Operation<Void> operation) {
      if (!ClientBridge.lowFireRendererReplacesOverlay()) {
         float lowFireRendererVanillaDrop = ClientBridge.lowFireRendererVanillaDrop();
         matrices.push();
         matrices.translate(0.0F, -lowFireRendererVanillaDrop, 0.0F);
         operation.call(new Object[]{matrices, vertexConsumerProvider, sprite});
         matrices.pop();
      }
   }

   @Inject(
      method = {"renderOverlays(ZFLnet/minecraft/client/render/command/OrderedRenderCommandQueue;)V"},
      at = {@At("TAIL")}
   )
   private void kothv$drawLowFire(boolean render, float tickProgress, OrderedRenderCommandQueue orderedRenderCommandQueue, CallbackInfo info) {
      ClientBridge.lowFireRendererRender(render);
   }
}
