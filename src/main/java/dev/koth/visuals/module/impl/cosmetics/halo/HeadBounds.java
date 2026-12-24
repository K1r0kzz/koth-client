package dev.koth.visuals.module.impl.cosmetics.halo;

import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.cosmetics.skins3d.ModelPartAccess;
import dev.koth.visuals.module.impl.cosmetics.skins3d.VoxelModel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Box;
import dev.koth.visuals.annotations.Nullable;

public final class HeadBounds {
   public static final int SIZE = 7;
   private static final float HAT = 0.5F;
   private static final float HELMET = 1.0F;
   static int sources;
   private static final Map<VoxelModel.PartQuads, float[]> LAYERS = new WeakHashMap<>();

   private HeadBounds() {
   }

   public static void bounds(PlayerEntityModel contextModel, PlayerEntityRenderState state, float[] bounds) {
      set(bounds, -4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F);
      bounds[6] = 4.0F;
      int mask = 0;
      VoxelModel.PartQuads headVoxels = voxels(contextModel.head);
      if (headVoxels != null) {
         float[] headLayer = layer(headVoxels);
         if (headLayer != null) {
            set(bounds, headLayer[0], headLayer[1], headLayer[2], headLayer[3], headLayer[4], headLayer[5]);
            bounds[6] = headLayer[7];
            mask |= 1;
         }
      }

      if (contextModel.hat.visible) {
         VoxelModel.PartQuads hatVoxels = voxels(contextModel.hat);
         if (hatVoxels != null) {
            float[] hatLayer = layer(hatVoxels);
            if (hatLayer != null) {
               union(bounds, hatLayer[0], hatLayer[1], hatLayer[2], hatLayer[3], hatLayer[4], hatLayer[5]);
               bounds[6] = Math.max(bounds[6], hatLayer[7]);
               mask |= 2;
            }
         } else if (headVoxels == null) {
            union(bounds, -4.5F, -8.5F, -4.5F, 4.5F, 0.5F, 4.5F);
            bounds[6] = 4.5F;
            mask |= 4;
         }
      }

      if (helmet(state.equippedHeadStack)) {
         union(bounds, -5.0F, -9.0F, -5.0F, 5.0F, 1.0F, 5.0F);
         mask |= 8;
      }

      if (state.wearingSkullType != null) {
         union(bounds, -4.85F, -9.85F, -4.85F, 4.85F, 0.0F, 4.85F);
         mask |= 16;
      }

      if (!state.headItemRenderState.isEmpty()) {
         item(state.headItemRenderState.getModelBoundingBox(), bounds);
         mask |= 32;
      }

      if (state.extraEars) {
         union(bounds, -9.0F, -14.0F, -1.0F, 9.0F, -5.0F, 1.0F);
         mask |= 64;
      }

      sources = mask;
   }

   static void bounds(@Nullable VoxelModel.ModelLayers model, float[] bounds) {
      set(bounds, -4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F);
      float[] cachedLayer = model == null ? null : layer(model.layers[0]);
      if (cachedLayer != null && model.fullModel) {
         set(bounds, cachedLayer[0], cachedLayer[1], cachedLayer[2], cachedLayer[3], cachedLayer[4], cachedLayer[5]);
         bounds[6] = cachedLayer[7];
      } else if (cachedLayer != null) {
         union(bounds, cachedLayer[0], cachedLayer[1], cachedLayer[2], cachedLayer[3], cachedLayer[4], cachedLayer[5]);
         bounds[6] = Math.max(4.0F, cachedLayer[7]);
      } else {
         union(bounds, -4.5F, -8.5F, -4.5F, 4.5F, 0.5F, 4.5F);
         bounds[6] = 4.5F;
      }
   }

   private static boolean helmet(ItemStack equippedHeadStack) {
      if (equippedHeadStack.isEmpty()) {
         return false;
      } else {
         EquippableComponent equippableComponent = equippedHeadStack.get(DataComponentTypes.EQUIPPABLE);
         return equippableComponent != null && equippableComponent.slot() == EquipmentSlot.HEAD && equippableComponent.assetId().isPresent();
      }
   }

   private static void item(Box modelBoundingBox, float[] bounds) {
      if (modelBoundingBox != null && (!(modelBoundingBox.getLengthX() <= 0.0) || !(modelBoundingBox.getLengthY() <= 0.0))) {
         float scale = 10.0F;
         float minX = (float)(-modelBoundingBox.maxX) * scale;
         float maxX = (float)(-modelBoundingBox.minX) * scale;
         float minY = -4.0F - (float)modelBoundingBox.maxY * scale;
         float maxY = -4.0F - (float)modelBoundingBox.minY * scale;
         float minZ = (float)modelBoundingBox.minZ * scale;
         float maxZ = (float)modelBoundingBox.maxZ * scale;
         union(bounds, minX, minY, minZ, maxX, maxY, maxZ);
      } else {
         union(bounds, -5.0F, -9.0F, -5.0F, 5.0F, 1.0F, 5.0F);
      }
   }

   @Nullable
   private static VoxelModel.PartQuads voxels(ModelPart head) {
      return ((ModelPartAccess)(Object)head).kothv$voxels();
   }

   @Nullable
   private static float[] layer(VoxelModel.PartQuads partQuads) {
      float thickness = VoxelModel.THICKNESS[partQuads.part] * ModuleManager.SKINS_3D.depth.floatValue();
      float[] cached = LAYERS.get(partQuads);
      if (cached != null && cached[6] == thickness) {
         return cached;
      } else if (partQuads.quads == 0) {
         return null;
      } else {
         float[] bounds = new float[]{Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, thickness, 0.0F};

         for (int i = 0; i < partQuads.quads; i++) {
            for (int j = 0; j < 4; j++) {
               for (int k = 0; k < 3; k++) {
                  float coordinate = partQuads.coordinate(i, j, k, thickness);
                  bounds[k] = Math.min(bounds[k], coordinate);
                  bounds[k + 3] = Math.max(bounds[k + 3], coordinate);
               }
            }
         }

         float lowBand = bounds[1] + (bounds[4] - bounds[1]) * 0.4F;
         float highBand = bounds[1] + (bounds[4] - bounds[1]) * 0.6F;
         float minBand = Float.MAX_VALUE;
         float maxBand = -Float.MAX_VALUE;

         for (int index = 0; index < partQuads.quads; index++) {
            for (int corner = 0; corner < 4; corner++) {
               float coordY = partQuads.coordinate(index, corner, 1, thickness);
               if (coordY >= lowBand && coordY <= highBand) {
                  float coordX = partQuads.coordinate(index, corner, 0, thickness);
                  minBand = Math.min(minBand, coordX);
                  maxBand = Math.max(maxBand, coordX);
               }
            }
         }

         bounds[7] = maxBand > minBand ? (maxBand - minBand) / 2.0F : (bounds[3] - bounds[0]) / 2.0F;
         LAYERS.put(partQuads, bounds);
         return bounds;
      }
   }

   private static void set(float[] target, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
      target[0] = minX;
      target[1] = minY;
      target[2] = minZ;
      target[3] = maxX;
      target[4] = maxY;
      target[5] = maxZ;
   }

   private static void union(float[] target, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
      target[0] = Math.min(target[0], minX);
      target[1] = Math.min(target[1], minY);
      target[2] = Math.min(target[2], minZ);
      target[3] = Math.max(target[3], maxX);
      target[4] = Math.max(target[4], maxY);
      target[5] = Math.max(target[5], maxZ);
   }
}
