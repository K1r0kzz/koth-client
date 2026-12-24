package dev.koth.visuals.player.hand;

import java.util.List;
import java.util.function.Function;
import net.minecraft.block.BlockState;
import net.minecraft.client.font.TextRenderer.TextLayerType;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.MovingBlockRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import net.minecraft.client.render.command.OrderedRenderCommandQueue.Custom;
import net.minecraft.client.render.command.OrderedRenderCommandQueue.LayeredCustom;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState.LeashData;
import net.minecraft.client.render.entity.state.EntityRenderState.ShadowPiece;
import net.minecraft.client.render.item.ItemRenderState.Glint;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockRenderView;
import org.joml.Quaternionf;
import dev.koth.visuals.annotations.Nullable;

final class HandGeometryCollector implements OrderedRenderCommandQueue {
   private final OrderedRenderCommandQueue root;
   private final RenderCommandQueue target;
   private final HandGeometry geometry;

   HandGeometryCollector(OrderedRenderCommandQueue root, RenderCommandQueue renderCommandQueue, HandGeometry geometry) {
      this.root = root;
      this.target = renderCommandQueue;
      this.geometry = geometry;
   }

   public RenderCommandQueue getBatchingQueue(int order) {
      return new HandGeometryCollector(this.root, this.root.getBatchingQueue(order), this.geometry);
   }

   public <S> void submitModel(
      Model<? super S> model,
      S state,
      MatrixStack matrices,
      RenderLayer renderLayer,
      int light,
      int overlay,
      int tintedColor,
      @Nullable Sprite sprite,
      int outlineColor,
      @Nullable CrumblingOverlayCommand crumblingOverlay
   ) {
      model.setAngles(state);
      this.geometry.part(model.getRootPart(), matrices, renderLayer, sprite, tintedColor);
      this.target.submitModel(model, state, matrices, renderLayer, light, overlay, tintedColor, sprite, outlineColor, crumblingOverlay);
   }

   public void submitModelPart(
      ModelPart part,
      MatrixStack matrices,
      RenderLayer renderLayer,
      int light,
      int overlay,
      @Nullable Sprite sprite,
      boolean sheeted,
      boolean hasGlint,
      int tintedColor,
      @Nullable CrumblingOverlayCommand crumblingOverlay,
      int outlineColor
   ) {
      this.geometry.part(part, matrices, renderLayer, sprite, tintedColor);
      this.target.submitModelPart(part, matrices, renderLayer, light, overlay, sprite, sheeted, hasGlint, tintedColor, crumblingOverlay, outlineColor);
   }

   public void submitItem(
      MatrixStack matrices, ItemDisplayContext displayContext, int light, int overlay, int outlineColors, int[] tintLayers, List<BakedQuad> quads, RenderLayer renderLayer, Glint glintType
   ) {
      this.geometry.quads(matrices.peek(), quads, tintLayers, renderLayer);
      this.target.submitItem(matrices, displayContext, light, overlay, outlineColors, tintLayers, quads, renderLayer, glintType);
   }

   public void submitCustom(MatrixStack matrices, RenderLayer renderLayer, Custom customRenderer) {
      if (customRenderer instanceof TrailShape) {
         this.geometry.shape(matrices.peek(), renderLayer, customRenderer);
      }

      this.target.submitCustom(matrices, renderLayer, customRenderer);
   }

   public void submitBlockStateModel(MatrixStack matrices, RenderLayer renderLayer, BlockStateModel model, float r, float g, float blue, int light, int overlay, int outlineColor) {
      this.target.submitBlockStateModel(matrices, renderLayer, model, r, g, blue, light, overlay, outlineColor);
   }

   public void submitBlockStateModel(
      MatrixStack matrices,
      Function<BlockRenderLayer, RenderLayer> renderLayerGetter,
      BlockStateModel model,
      float r,
      float g,
      float blue,
      int light,
      int overlay,
      int outlineColor,
      BlockRenderView blockRenderView,
      BlockPos pos,
      BlockState state
   ) {
      ((net.fabricmc.fabric.api.renderer.v1.render.FabricRenderCommandQueue)this.target).submitBlockStateModel(matrices, renderLayerGetter, model, r, g, blue, light, overlay, outlineColor, blockRenderView, pos, state);
   }

   public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outlineColor) {
      this.target.submitBlock(matrices, state, light, overlay, outlineColor);
   }

   public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outlineColor, BlockRenderView blockRenderView, BlockPos pos) {
      ((net.fabricmc.fabric.api.renderer.v1.render.FabricRenderCommandQueue)this.target).submitBlock(matrices, state, light, overlay, outlineColor, blockRenderView, pos);
   }

   public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState state) {
      this.target.submitMovingBlock(matrices, state);
   }

   public void submitShadowPieces(MatrixStack matrices, float shadowRadius, List<ShadowPiece> shadowPieces) {
      this.target.submitShadowPieces(matrices, shadowRadius, shadowPieces);
   }

   public void submitLabel(MatrixStack matrices, @Nullable Vec3d nameLabelPos, int y, Text label, boolean notSneaking, int light, double squaredDistanceToCamera, CameraRenderState cameraState) {
      this.target.submitLabel(matrices, nameLabelPos, y, label, notSneaking, light, squaredDistanceToCamera, cameraState);
   }

   public void submitText(MatrixStack matrices, float x, float y, OrderedText text, boolean dropShadow, TextLayerType layerType, int light, int color, int backgroundColor, int outlineColor) {
      this.target.submitText(matrices, x, y, text, dropShadow, layerType, light, color, backgroundColor, outlineColor);
   }

   public void submitFire(MatrixStack matrices, EntityRenderState renderState, Quaternionf rotation) {
      this.target.submitFire(matrices, renderState, rotation);
   }

   public void submitLeash(MatrixStack matrices, LeashData leashData) {
      this.target.submitLeash(matrices, leashData);
   }

   public void submitCustom(LayeredCustom customRenderer) {
      this.target.submitCustom(customRenderer);
   }
}
