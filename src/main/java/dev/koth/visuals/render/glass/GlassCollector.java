package dev.koth.visuals.render.glass;

import dev.koth.visuals.mixin.RenderLayerAccessorMixin;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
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

final class GlassCollector implements OrderedRenderCommandQueue {
   private static final float SHADOW = 0.55F;
   private final OrderedRenderCommandQueue root;
   private final RenderCommandQueue target;
   private final GlassGeometry geometry;
   private final int slot;
   private final boolean body;
   private final boolean items;
   private final boolean armour;
   private final Set<ModelPart> skip;
   private static final OrderedRenderCommandQueue DROP = new OrderedRenderCommandQueue() {
      public RenderCommandQueue getBatchingQueue(int model) {
         return this;
      }

      public <S> void submitModel(
         Model<? super S> model,
         S state,
         MatrixStack matrices,
         RenderLayer renderLayer,
         int light,
         int number,
         int list,
         @Nullable Sprite sprite,
         int glint,
         @Nullable CrumblingOverlayCommand crumblingOverlay
      ) {
      }

      public void submitModelPart(
         ModelPart model,
         MatrixStack matrices,
         RenderLayer renderLayer,
         int light,
         int overlay,
         @Nullable Sprite otherSprite,
         boolean list,
         boolean sprite,
         int glint,
         @Nullable CrumblingOverlayCommand crumblingOverlay,
         int blockPos
      ) {
      }

      public void submitItem(
         MatrixStack matrices, ItemDisplayContext displayContext, int number, int overlay, int outlineColors, int[] tintLayers, List<BakedQuad> quads, RenderLayer renderLayer, Glint glintType
      ) {
      }

      public void submitBlockStateModel(
         MatrixStack matrices, RenderLayer renderLayer, BlockStateModel blockStateModel, float r, float g, float blue, int list, int sprite, int glint
      ) {
      }

      public void submitBlockStateModel(
         MatrixStack matrices,
         Function<BlockRenderLayer, RenderLayer> mapper,
         BlockStateModel blockStateModel,
         float text,
         float g,
         float blue,
         int list,
         int sprite,
         int glint,
         BlockRenderView blockRenderView,
         BlockPos pos,
         BlockState state
      ) {
      }

      public void submitBlock(MatrixStack matrices, BlockState state, int number, int overlay, int outlineColor) {
      }

      public void submitBlock(MatrixStack matrices, BlockState state, int number, int text, int outlineColor, BlockRenderView blockRenderView, BlockPos pos) {
      }

      public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState state) {
      }

      public void submitCustom(MatrixStack matrices, RenderLayer renderLayer, Custom customRenderer) {
      }

      public void submitShadowPieces(MatrixStack matrices, float shadowRadius, List<ShadowPiece> shadowPieces) {
      }

      public void submitLabel(MatrixStack matrices, @Nullable Vec3d nameLabelPos, int y, Text label, boolean notSneaking, int number, double list, CameraRenderState cameraState) {
      }

      public void submitText(
         MatrixStack matrices, float x, float y, OrderedText text, boolean dropShadow, TextLayerType layerType, int list, int sprite, int glint, int crumblingOverlayCommand
      ) {
      }

      public void submitFire(MatrixStack matrices, EntityRenderState renderState, Quaternionf rotation) {
      }

      public void submitLeash(MatrixStack matrices, LeashData leashData) {
      }

      public void submitCustom(LayeredCustom customRenderer) {
      }
   };

   GlassCollector(
      OrderedRenderCommandQueue root, RenderCommandQueue renderCommandQueue, GlassGeometry geometry, int slot, boolean body, boolean items, boolean armour, Set<ModelPart> skip
   ) {
      this.root = root;
      this.target = renderCommandQueue;
      this.geometry = geometry;
      this.slot = slot;
      this.body = body;
      this.items = items;
      this.armour = armour;
      this.skip = skip;
   }

   static GlassCollector into(GlassGeometry geometry, int slot) {
      return new GlassCollector(DROP, DROP, geometry, slot, true, true, true, Set.of());
   }

   public RenderCommandQueue getBatchingQueue(int order) {
      return new GlassCollector(this.root, this.root.getBatchingQueue(order), this.geometry, this.slot, this.body, this.items, this.armour, this.skip);
   }

   private boolean glass(RenderLayer renderLayer) {
      if (GlassRenderer.inItem()) {
         return this.items;
      } else {
         return armour(renderLayer) ? this.body && this.armour : this.body;
      }
   }

   static boolean armour(RenderLayer renderLayer) {
      return armour(((RenderLayerAccessorMixin)renderLayer).kothv$name());
   }

   static boolean armour(String kothv$name) {
      return kothv$name.startsWith("armor");
   }

   static boolean surface(RenderLayer renderLayer) {
      return surface(((RenderLayerAccessorMixin)renderLayer).kothv$name());
   }

   static boolean surface(String kothv$name) {
      return kothv$name.contains("outline")
         ? kothv$name.contains("no_outline")
         : !kothv$name.contains("glint")
            && !kothv$name.contains("eyes")
            && !kothv$name.contains("energy")
            && !kothv$name.contains("emissive")
            && !kothv$name.contains("shadow")
            && !kothv$name.contains("lines")
            && !kothv$name.startsWith("text")
            && !kothv$name.contains("leash")
            && !kothv$name.contains("crumbling")
            && !kothv$name.contains("beacon")
            && !kothv$name.contains("lightning")
            && !kothv$name.contains("portal")
            && !kothv$name.contains("gateway")
            && !kothv$name.contains("breeze")
            && !kothv$name.contains("dragon")
            && !kothv$name.contains("water_mask")
            && !kothv$name.contains("debug")
            && !kothv$name.contains("weather");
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
      if (!this.glass(renderLayer)) {
         this.target.submitModel(model, state, matrices, renderLayer, light, overlay, tintedColor, sprite, outlineColor, crumblingOverlay);
      } else {
         if (surface(renderLayer)) {
            try {
               model.setAngles(state);
               this.geometry.part(model.getRootPart(), matrices, renderLayer, sprite, light, this.slot, this.flags(false), this.skip);
            } catch (RuntimeException exception) {
               GlassRenderer.fail(exception);
            }
         }
      }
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
      if (!this.glass(renderLayer)) {
         this.target.submitModelPart(part, matrices, renderLayer, light, overlay, sprite, sheeted, hasGlint, tintedColor, crumblingOverlay, outlineColor);
      } else {
         if (surface(renderLayer)) {
            try {
               this.geometry.part(part, matrices, renderLayer, sprite, light, this.slot, this.flags(hasGlint), this.skip);
            } catch (RuntimeException exception) {
               GlassRenderer.fail(exception);
            }
         }
      }
   }

   public void submitItem(
      MatrixStack matrices, ItemDisplayContext displayContext, int light, int overlay, int outlineColors, int[] tintLayers, List<BakedQuad> quads, RenderLayer renderLayer, Glint glintType
   ) {
      if (!this.glass(renderLayer)) {
         this.target.submitItem(matrices, displayContext, light, overlay, outlineColors, tintLayers, quads, renderLayer, glintType);
      } else {
         if (surface(renderLayer)) {
            try {
               this.geometry.quads(matrices.peek(), quads, renderLayer, light, this.slot, this.flags(glintType != Glint.NONE));
            } catch (RuntimeException exception) {
               GlassRenderer.fail(exception);
            }
         }
      }
   }

   private int flags(boolean glint) {
      int bits = glint ? 2 : 0;
      return GlassRenderer.inItem() ? bits | 4 : bits;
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
      this.target.submitBlock(matrices, state, light, overlay, outlineColor);
   }

   public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState state) {
      this.target.submitMovingBlock(matrices, state);
   }

   public void submitCustom(MatrixStack matrices, RenderLayer renderLayer, Custom customRenderer) {
      this.target.submitCustom(matrices, renderLayer, customRenderer);
   }

   public void submitShadowPieces(MatrixStack matrices, float shadowRadius, List<ShadowPiece> shadowPieces) {
      if (this.body) {
         ArrayList<EntityRenderState.ShadowPiece> results = new ArrayList<>(shadowPieces.size());

         for (ShadowPiece shadowPiece : shadowPieces) {
            results.add(new ShadowPiece(shadowPiece.relativeX(), shadowPiece.relativeY(), shadowPiece.relativeZ(), shadowPiece.shapeBelow(), shadowPiece.alpha() * 0.55F));
         }

         shadowPieces = results;
      }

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
