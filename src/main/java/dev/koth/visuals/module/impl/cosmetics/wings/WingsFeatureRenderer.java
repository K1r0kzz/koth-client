package dev.koth.visuals.module.impl.cosmetics.wings;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

public final class WingsFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   private static final RenderLayer SURFACE = RenderLayers.entityCutoutNoCull(WingTextures.ALBEDO);
   private static final RenderLayer LIGHT = RenderLayers.eyes(WingTextures.GLOW);

   public WingsFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
      if (WingsRuntime.wears(state) && WingTextures.ready()) {
         WingMesh update = WingsRuntime.update(state, light);
         if (update.quads() != 0) {
            int overlay = LivingEntityRenderer.getOverlay(state, 0.0F);
            matrices.push();
            PlayerEntityModel contextModel = this.getContextModel();
            contextModel.getRootPart().applyTransform(matrices);
            contextModel.body.applyTransform(matrices);
            WingsRuntime.drawn(state, matrices.peek().getPositionMatrix(), update);
            queue.submitCustom(matrices, SURFACE, (matrix, vertexConsumer) -> WingsRuntime.emitSurface(update, matrix, vertexConsumer, light, overlay));
            if (WingsRuntime.glows(update)) {
               queue.submitCustom(matrices, LIGHT, (entry, vertexConsumer) -> WingsRuntime.emitGlow(update, entry, vertexConsumer));
            }

            matrices.pop();
         }
      }
   }
}
