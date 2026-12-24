package dev.koth.visuals.module.impl.christmas.christmas;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public final class HatFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   private static final Identifier WOOL = Identifier.ofVanilla("textures/block/white_wool.png");
   private static final RenderLayer FELT = RenderLayers.entityCutoutNoCull(WOOL);
   private static final RenderLayer SHINE = RenderLayers.eyes(WOOL);

   public HatFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
      if (HatRenderer.wears(state)) {
         PlayerEntityModel contextModel = this.getContextModel();
         HatMeshBuilder.Mesh update = HatRenderer.update(state, contextModel);
         if (update.vertices != 0) {
            int overlay = LivingEntityRenderer.getOverlay(state, 0.0F);
            matrices.push();
            contextModel.getRootPart().applyTransform(matrices);
            contextModel.head.applyTransform(matrices);
            queue.submitCustom(matrices, FELT, (matrix, vertexConsumer) -> update.emit(matrix, vertexConsumer, light, overlay));
            if (update.glows) {
               queue.submitCustom(matrices, SHINE, (entry, vertexConsumer) -> update.emitGlow(entry, vertexConsumer, light));
            }

            matrices.pop();
         }
      }
   }
}
