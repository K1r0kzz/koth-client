package dev.koth.visuals.render.xray;

import dev.koth.visuals.mixin.ModelPartAccessorMixin;
import dev.koth.visuals.mixin.RenderLayerAccessorMixin;
import java.util.List;
import java.util.function.Function;
import net.minecraft.block.BlockState;
import net.minecraft.client.font.TextRenderer.TextLayerType;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.MovingBlockRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import net.minecraft.client.render.command.OrderedRenderCommandQueue.Custom;
import net.minecraft.client.render.command.OrderedRenderCommandQueue.LayeredCustom;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.ElytraEntityModel;
import net.minecraft.client.render.entity.model.PlayerCapeModel;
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

final class XRayCollector implements OrderedRenderCommandQueue {
   private final OrderedRenderCommandQueue root;
   private final RenderCommandQueue target;
   private final XRayGeometry geometry;
   private final XRayFrame frame;
   private final int slot;

   XRayCollector(OrderedRenderCommandQueue root, RenderCommandQueue renderCommandQueue, XRayGeometry geometry, XRayFrame frame, int slot) {
      this.root = root;
      this.target = renderCommandQueue;
      this.geometry = geometry;
      this.frame = frame;
      this.slot = slot;
   }

   public RenderCommandQueue getBatchingQueue(int order) {
      return new XRayCollector(this.root, this.root.getBatchingQueue(order), this.geometry, this.frame, this.slot);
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
      try {
         capture(model, state, matrices, renderLayer, sprite, this.geometry, this.frame, this.slot);
      } catch (RuntimeException exception) {
         KothXRay.fail(exception);
      }

      this.target.submitModel(model, state, matrices, renderLayer, light, overlay, tintedColor, sprite, outlineColor, crumblingOverlay);
   }

   static <S> void capture(
      Model<? super S> model, S value, MatrixStack matrices, RenderLayer renderLayer, @Nullable Sprite sprite, XRayGeometry geometry, XRayFrame frame, int slot
   ) {
      String kothv$name = ((RenderLayerAccessorMixin)renderLayer).kothv$name();
      if (surface(kothv$name)) {
         boolean shouldPose = false;
         byte data;
         if (model instanceof ElytraEntityModel || model instanceof PlayerCapeModel) {
            data = 2;
         } else if (armour(kothv$name)) {
            data = 1;
         } else {
            if (!(model instanceof BipedEntityModel) || frame.posed(slot)) {
               return;
            }

            data = 0;
            shouldPose = true;
         }

         model.setAngles(value);
         if (shouldPose) {
            pose((BipedEntityModel<?>)model, matrices, frame, slot);
         }

         geometry.part(model.getRootPart(), matrices, renderLayer, sprite, slot, data);
      }
   }

   static void pose(BipedEntityModel<?> model, MatrixStack matrices, XRayFrame frame, int slot) {
      ModelPart[] modelParts = new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
      frame.markPosed(slot);
      ModelPart rootPart = model.getRootPart();
      if (rootPart.visible) {
         matrices.push();
         rootPart.applyTransform(matrices);

         for (int i = 0; i < modelParts.length; i++) {
            ModelPart modelPart = modelParts[i];
            if (modelPart.visible) {
               List kothv$cubes = ((ModelPartAccessorMixin)(Object)modelPart).kothv$cubes();
               if (!kothv$cubes.isEmpty()) {
                  Cuboid kothv$cube = (Cuboid)kothv$cubes.getFirst();
                  matrices.push();
                  modelPart.applyTransform(matrices);
                  frame.part(slot, i, matrices.peek().getPositionMatrix(), kothv$cube.minX, kothv$cube.minY, kothv$cube.minZ, kothv$cube.maxX, kothv$cube.maxY, kothv$cube.maxZ);
                  matrices.pop();
               }
            }
         }

         matrices.pop();
      }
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
            && !kothv$name.contains("crumbling");
   }

   static boolean armour(String kothv$name) {
      return kothv$name.startsWith("armor");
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
      int number
   ) {
      this.target.submitModelPart(part, matrices, renderLayer, light, overlay, sprite, sheeted, hasGlint, tintedColor, crumblingOverlay, number);
   }

   public void submitItem(
      MatrixStack matrices, ItemDisplayContext displayContext, int light, int overlay, int outlineColors, int[] tintLayers, List<BakedQuad> bakedQuadList, RenderLayer renderLayer, Glint glintType
   ) {
      this.target.submitItem(matrices, displayContext, light, overlay, outlineColors, tintLayers, bakedQuadList, renderLayer, glintType);
   }

   public void submitBlockStateModel(MatrixStack matrices, RenderLayer renderLayer, BlockStateModel model, float r, float g, float blue, int light, int overlay, int outlineColor) {
      this.target.submitBlockStateModel(matrices, renderLayer, model, r, g, blue, light, overlay, outlineColor);
   }

   public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outlineColor) {
      this.target.submitBlock(matrices, state, light, overlay, outlineColor);
   }

   public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState state) {
      this.target.submitMovingBlock(matrices, state);
   }

   public void submitCustom(MatrixStack matrices, RenderLayer renderLayer, Custom customRenderer) {
      this.target.submitCustom(matrices, renderLayer, customRenderer);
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
