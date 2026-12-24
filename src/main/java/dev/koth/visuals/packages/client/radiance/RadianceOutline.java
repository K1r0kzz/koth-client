package dev.koth.visuals.packages.client.radiance;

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

final class RadianceOutline implements OrderedRenderCommandQueue {
   private final OrderedRenderCommandQueue root;
   private final RenderCommandQueue target;
   private final RadianceOutline.QuadSink marker;

   RadianceOutline(OrderedRenderCommandQueue root, RenderCommandQueue renderCommandQueue, RadianceOutline.QuadSink quadSink) {
      this.root = root;
      this.target = renderCommandQueue;
      this.marker = quadSink;
   }

   public RenderCommandQueue getBatchingQueue(int order) {
      return new RadianceOutline(this.root, this.root.getBatchingQueue(order), this.marker);
   }

   private int outline(int outlineColor, RenderLayer layer) {
      return outlineColor == 0 && !layer.isOutline() ? this.marker.marker() : outlineColor;
   }

   public <S> void submitModel(
      Model<? super S> model,
      S state,
      MatrixStack matrices,
      RenderLayer layer,
      int light,
      int overlay,
      int tintedColor,
      @Nullable Sprite sprite,
      int outlineColor,
      @Nullable CrumblingOverlayCommand crumblingOverlay
   ) {
      int resolvedOutline = this.outline(outlineColor, layer);
      if (resolvedOutline != outlineColor) {
         this.marker.model(model, matrices);
      }

      this.target.submitModel(model, state, matrices, layer, light, overlay, tintedColor, sprite, resolvedOutline, crumblingOverlay);
   }

   public void submitModelPart(
      ModelPart part,
      MatrixStack matrices,
      RenderLayer layer,
      int light,
      int overlay,
      @Nullable Sprite sprite,
      boolean sheeted,
      boolean hasGlint,
      int tintedColor,
      @Nullable CrumblingOverlayCommand crumblingOverlay,
      int outlineColor
   ) {
      int resolvedOutline = this.outline(outlineColor, layer);
      if (resolvedOutline != outlineColor) {
         this.marker.part(part, matrices);
      }

      this.target.submitModelPart(part, matrices, layer, light, overlay, sprite, sheeted, hasGlint, tintedColor, crumblingOverlay, resolvedOutline);
   }

   public void submitItem(
      MatrixStack matrices, ItemDisplayContext displayContext, int light, int overlay, int outlineColor, int[] tintLayers, List<BakedQuad> quads, RenderLayer layer, Glint glintType
   ) {
      int resolvedOutline = this.outline(outlineColor, layer);
      if (resolvedOutline != outlineColor) {
         this.marker.quads(quads, matrices);
      }

      this.target.submitItem(matrices, displayContext, light, overlay, resolvedOutline, tintLayers, quads, layer, glintType);
   }

   public void submitBlockStateModel(MatrixStack matrices, RenderLayer layer, BlockStateModel model, float r, float g, float blue, int light, int overlay, int outlineColor) {
      int resolvedOutline = this.outline(outlineColor, layer);
      if (resolvedOutline != outlineColor) {
         this.marker.block(matrices);
      }

      this.target.submitBlockStateModel(matrices, layer, model, r, g, blue, light, overlay, resolvedOutline);
   }

   public void submitBlockStateModel(
      MatrixStack matrices,
      Function<BlockRenderLayer, RenderLayer> layerFactory,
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
      RenderLayer solidLayer = layerFactory.apply(BlockRenderLayer.SOLID);
      int resolvedOutline = outlineColor != 0 ? outlineColor : this.marker.marker();
      if (resolvedOutline != outlineColor) {
         this.marker.block(matrices);
      }

      this.target.submitBlockStateModel(matrices, solidLayer, model, r, g, blue, light, overlay, resolvedOutline);
   }

   public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outlineColor) {
      int resolvedOutline = outlineColor != 0 ? outlineColor : this.marker.marker();
      if (resolvedOutline != outlineColor) {
         this.marker.block(matrices);
      }

      this.target.submitBlock(matrices, state, light, overlay, resolvedOutline);
   }

   public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outlineColor, BlockRenderView blockRenderView, BlockPos pos) {
      int resolvedOutline = outlineColor != 0 ? outlineColor : this.marker.marker();
      if (resolvedOutline != outlineColor) {
         this.marker.block(matrices);
      }

      this.target.submitBlock(matrices, state, light, overlay, resolvedOutline);
   }

   public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState movingBlockState) {
      this.target.submitMovingBlock(matrices, movingBlockState);
   }

   public void submitCustom(MatrixStack matrices, RenderLayer layer, Custom customRenderer) {
      this.target.submitCustom(matrices, layer, customRenderer);
   }

   public void submitShadowPieces(MatrixStack matrices, float shadowRadius, List<ShadowPiece> pieces) {
      this.target.submitShadowPieces(matrices, shadowRadius, pieces);
   }

   public void submitLabel(MatrixStack matrices, @Nullable Vec3d nameLabelPos, int y, Text label, boolean notSneaking, int light, double squaredDistanceToCamera, CameraRenderState cameraState) {
      this.target.submitLabel(matrices, nameLabelPos, y, label, notSneaking, light, squaredDistanceToCamera, cameraState);
   }

   public void submitText(MatrixStack matrices, float x, float y, OrderedText text, boolean dropShadow, TextLayerType layerType, int light, int color, int backgroundColor, int outlineColor) {
      this.target.submitText(matrices, x, y, text, dropShadow, layerType, light, color, backgroundColor, outlineColor);
   }

   public void submitFire(MatrixStack matrices, EntityRenderState state, Quaternionf rotation) {
      this.target.submitFire(matrices, state, rotation);
   }

   public void submitLeash(MatrixStack matrices, LeashData leashData) {
      this.target.submitLeash(matrices, leashData);
   }

   public void submitCustom(LayeredCustom custom) {
      this.target.submitCustom(custom);
   }

   interface QuadSink {
      int marker();

      default void model(Model<?> model, MatrixStack matrices) {
      }

      default void part(ModelPart part, MatrixStack matrices) {
      }

      default void quads(List<BakedQuad> quads, MatrixStack matrices) {
      }

      default void block(MatrixStack matrices) {
      }

   }
}
