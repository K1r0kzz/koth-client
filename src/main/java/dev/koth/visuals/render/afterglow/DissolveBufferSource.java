package dev.koth.visuals.render.afterglow;

import dev.koth.visuals.render.Renderer;
import java.util.List;
import java.util.function.Function;
import net.minecraft.block.BlockState;
import net.minecraft.client.font.TextRenderer.TextLayerType;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.OverlayTexture;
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

final class DissolveBufferSource implements OrderedRenderCommandQueue {
   private final OrderedRenderCommandQueue root;
   private final RenderCommandQueue target;
   private final EntityDissolve dissolve;

   DissolveBufferSource(OrderedRenderCommandQueue root, RenderCommandQueue renderCommandQueue, EntityDissolve dissolve) {
      this.root = root;
      this.target = renderCommandQueue;
      this.dissolve = dissolve;
   }

   public RenderCommandQueue getBatchingQueue(int order) {
      return new DissolveBufferSource(this.root, this.root.getBatchingQueue(order), this.dissolve);
   }

   private boolean blocksGone() {
      return this.dissolve.progress > 0.45F;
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
      RenderLayer swappedLayer = this.dissolve.swap(layer);
      if (swappedLayer != null) {
         this.dissolve.capture(model, state, matrices, Renderer.get().frame());
         this.target.submitModel(model, state, matrices, swappedLayer, light, OverlayTexture.DEFAULT_UV, tintedColor, sprite, 0, null);
      }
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
      int number
   ) {
      RenderLayer swappedLayer = this.dissolve.swap(layer);
      if (swappedLayer != null) {
         this.target.submitModelPart(part, matrices, swappedLayer, light, OverlayTexture.DEFAULT_UV, sprite, sheeted, false, tintedColor, null, 0);
      }
   }

   public void submitItem(
      MatrixStack matrices, ItemDisplayContext displayContext, int light, int overlay, int outlineColors, int[] tintLayers, List<BakedQuad> quads, RenderLayer layer, Glint glintType
   ) {
      RenderLayer swappedLayer = this.dissolve.swap(layer);
      if (swappedLayer != null) {
         this.target.submitItem(matrices, displayContext, light, OverlayTexture.DEFAULT_UV, 0, tintLayers, quads, swappedLayer, Glint.NONE);
      }
   }

   public void submitBlockStateModel(MatrixStack matrices, RenderLayer layer, BlockStateModel model, float r, float g, float blue, int light, int overlay, int outlineColor) {
      RenderLayer swappedLayer = this.dissolve.swap(layer);
      if (swappedLayer != null) {
         this.target.submitBlockStateModel(matrices, swappedLayer, model, r, g, blue, light, OverlayTexture.DEFAULT_UV, 0);
      }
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
      int outline,
      BlockRenderView blockRenderView,
      BlockPos pos,
      BlockState state
   ) {
      RenderLayer solidLayer = layerFactory.apply(BlockRenderLayer.SOLID);
      RenderLayer swappedLayer = this.dissolve.swap(solidLayer);
      if (swappedLayer != null) {
         this.target.submitBlockStateModel(matrices, swappedLayer, model, r, g, blue, light, OverlayTexture.DEFAULT_UV, 0);
      }
   }

   public void submitCustom(MatrixStack matrices, RenderLayer layer, Custom customRenderer) {
      RenderLayer swappedLayer = this.dissolve.swap(layer);
      if (swappedLayer != null) {
         this.target.submitCustom(matrices, swappedLayer, customRenderer);
      }
   }

   public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outlineColor) {
      if (!this.blocksGone()) {
         this.target.submitBlock(matrices, state, light, overlay, 0);
      }
   }

   public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outline, BlockRenderView blockRenderView, BlockPos pos) {
      if (!this.blocksGone()) {
         this.target.submitBlock(matrices, state, light, overlay, 0);
      }
   }

   public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState state) {
      if (!this.blocksGone()) {
         this.target.submitMovingBlock(matrices, state);
      }
   }

   public void submitShadowPieces(MatrixStack matrices, float shadowRadius, List<ShadowPiece> pieces) {
      this.target.submitShadowPieces(matrices, shadowRadius, this.dissolve.shadow(pieces));
   }

   public void submitLabel(MatrixStack matrices, @Nullable Vec3d nameLabelPos, int y, Text label, boolean notSneaking, int light, double squaredDistanceToCamera, CameraRenderState cameraState) {
   }

   public void submitText(MatrixStack matrices, float x, float y, OrderedText text, boolean dropShadow, TextLayerType layerType, int light, int color, int backgroundColor, int outlineColor) {
   }

   public void submitFire(MatrixStack matrices, EntityRenderState renderState, Quaternionf rotation) {
      this.target.submitFire(matrices, renderState, rotation);
   }

   public void submitLeash(MatrixStack matrices, LeashData leashData) {
      this.target.submitLeash(matrices, leashData);
   }

   public void submitCustom(LayeredCustom custom) {
      this.target.submitCustom(custom);
   }
}
