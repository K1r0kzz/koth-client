package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.pose.LimbBender;
import dev.koth.visuals.profile.SkinHelper;
import java.nio.ByteBuffer;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentModelLoader;
import net.minecraft.client.render.entity.equipment.EquipmentModel.LayerType;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.cosmetics.Skins3DModule;
public final class Skins3DRenderer {
   static final double DETAIL = 20.0;
   private static final float INSET = 0.02F;
   private static final Vector3f NORMAL = new Vector3f();
   private static final Vector3f POSITION = new Vector3f();
   private static final int[] SHADED = new int[4];
   private static final float[] BENT = new float[3];
   @Nullable
   private static EquipmentModelLoader equipment;
   private static final int HEIGHT = 0;
   private static final int HEAD_WIDTH = 1;
   private static final int HEAD_HEIGHT = 2;
   private static final int HEAD_DEPTH = 3;
   private static final int BODY_WIDTH = 4;
   private static final int BODY_DEPTH = 5;
   private static final int LEG_WIDTH = 6;
   private static final int LEG_DEPTH = 7;
   private static final float[] shown = new float[]{1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F};
   private static final float[] TARGET = new float[8];
   private static long easedAt;
   @Nullable
   private static SkinPreset.Proportions devBuild;
   private static boolean bypass;
   private static boolean timing;
   private static long paintNanos;
   private static long paintQuads;
   private static long frames;
   private static long lastReport;
   private static final int[] TRIANGLES = new int[]{0, 1, 2, 0, 2, 3};

   private Skins3DRenderer() {
   }

   private static Skins3DModule module() {
      return ModuleManager.SKINS_3D;
   }

   public static void pose(PlayerEntityModel model, PlayerEntityRenderState state) {
      PlayerModelAccess playerModelAccess = (PlayerModelAccess)model;
      if (playerModelAccess.kothv$body()) {
         VoxelModel.ModelLayers modelLayers = voxels(state, playerModelAccess.kothv$slim());
         body(model, modelLayers != null && modelLayers.fullModel ? modelLayers : null);
         if (modelLayers == null) {
            clear(model);
         } else if (modelLayers.fullModel) {
            boolean moves = SkinMotion.moves(state);
            if (moves && state.isInSneakingPose) {
               SkinMotion.uncrouch(model);
            }

            rig(model, modelLayers);
            if (state.isInSneakingPose && !moves) {
               model.head.originY -= 2.0F;
               model.body.originY -= 2.0F;
               model.rightArm.originY -= 2.0F;
               model.leftArm.originY -= 2.0F;
               model.rightLeg.originY -= 2.0F;
               model.leftLeg.originY -= 2.0F;
            }

            clear(model);
            SkinMotion.pose(model, state, modelLayers);
         } else {
            boolean covered = !covered(state.equippedHeadStack, EquipmentSlot.HEAD);
            boolean poseCovered = !covered(state.equippedChestStack, EquipmentSlot.CHEST);
            boolean otherCovered = !covered(state.equippedLegsStack, EquipmentSlot.LEGS);
            set(model.hat, covered ? modelLayers.layers[0] : null);
            set(model.jacket, poseCovered && otherCovered ? modelLayers.layers[1] : null);
            set(model.rightSleeve, poseCovered ? modelLayers.layers[2] : null);
            set(model.leftSleeve, poseCovered ? modelLayers.layers[3] : null);
            set(model.rightPants, otherCovered ? modelLayers.layers[4] : null);
            set(model.leftPants, otherCovered ? modelLayers.layers[5] : null);
         }
      }
   }

   public static void hand(PlayerEntityModel model, Identifier id, ModelPart modelPart) {
      PlayerModelAccess playerModelAccess = (PlayerModelAccess)model;
      boolean left = modelPart == model.leftArm;
      ModelPart sleeve = left ? model.leftSleeve : model.rightSleeve;
      VoxelModel.ModelLayers modelLayers = playerModelAccess.kothv$body() && module().enabled() && module().firstPerson.enabled() ? SkinModelCache.get(id, playerModelAccess.kothv$slim()) : null;
      set(sleeve, modelLayers == null ? null : modelLayers.layers[left ? 3 : 2]);
      if (SkinPreset.voxelModel(id) != null) {
         VoxelModel.ModelLayers handModelLayers = SkinModelCache.get(id, playerModelAccess.kothv$slim());
         set(modelPart, handModelLayers == null ? null : handModelLayers.layers[left ? 3 : 2]);
         set(sleeve, null);
      } else {
         set(modelPart, null);
      }
   }

   public static void handPose(ModelPart modelPart) {
      VoxelModel.PartQuads voxels = ((ModelPartAccess)(Object)modelPart).kothv$voxels();
      if (voxels != null) {
         modelPart.originY = modelPart.originY + Math.max(0.0F, 10.0F - voxels.maxY);
      }

      if (voxels != null && voxels.part == 2) {
         SpiderMask.handPose(modelPart);
      }
   }

   @Nullable
   private static VoxelModel.ModelLayers voxels(PlayerEntityRenderState state, boolean kothv$slim) {
      if (module().enabled() && state.skinTextures != null) {
         ClientPlayerEntity player = MinecraftClient.getInstance().player;
         boolean hasPlayer = player != null && state.id == player.getId();
         return hasPlayer || module().others.enabled() && !(state.squaredDistanceToCamera > 400.0)
            ? SkinModelCache.get(state.skinTextures.body().texturePath(), kothv$slim)
            : null;
      } else {
         return null;
      }
   }

   private static void clear(PlayerEntityModel model) {
      set(model.hat, null);
      set(model.jacket, null);
      set(model.rightSleeve, null);
      set(model.leftSleeve, null);
      set(model.rightPants, null);
      set(model.leftPants, null);
   }

   private static void body(PlayerEntityModel model, @Nullable VoxelModel.ModelLayers modelLayers) {
      set(model.head, modelLayers == null ? null : modelLayers.layers[0]);
      set(model.body, modelLayers == null ? null : modelLayers.layers[1]);
      set(model.rightArm, modelLayers == null ? null : modelLayers.layers[2]);
      set(model.leftArm, modelLayers == null ? null : modelLayers.layers[3]);
      set(model.rightLeg, modelLayers == null ? null : modelLayers.layers[4]);
      set(model.leftLeg, modelLayers == null ? null : modelLayers.layers[5]);
   }

   private static void joint(ModelPart modelPart, VoxelModel.ModelLayers modelLayers, int pivotIndex) {
      float[] base = VoxelModel.PIVOT[pivotIndex];
      float[] pivot = modelLayers.pivots[pivotIndex];
      float widen = pivot[0] / base[0];
      modelPart.originX *= widen;
      if (pivotIndex == 2 || pivotIndex == 3) {
         modelPart.originZ *= widen;
      }

      modelPart.originY = modelPart.originY + (pivot[1] - base[1]);
      modelPart.originZ = modelPart.originZ + (pivot[2] - base[2]);
   }

   public static void rig(PlayerEntityModel model, VoxelModel.ModelLayers modelLayers) {
      joint(model.rightArm, modelLayers, 2);
      joint(model.leftArm, modelLayers, 3);
      joint(model.rightLeg, modelLayers, 4);
      joint(model.leftLeg, modelLayers, 5);
      float[] pivot = modelLayers.pivots[0];
      float sin = (float)Math.sin(model.body.pitch);
      float cos = (float)Math.cos(model.body.pitch);
      model.head.originX = model.body.originX + pivot[0];
      model.head.originY = model.body.originY + cos * pivot[1] - sin * pivot[2];
      model.head.originZ = model.body.originZ + sin * pivot[1] + cos * pivot[2];
      if (modelLayers.rigidHead) {
         model.head.pitch = model.body.pitch;
         model.head.yaw = model.body.yaw;
         model.head.roll = model.body.roll;
      } else {
         model.head.pitch = Math.clamp(model.head.pitch, -0.35F, 0.4F);
         model.head.yaw = Math.clamp(model.head.yaw, -0.7F, 0.7F);
      }
   }

   private static void set(ModelPart modelPart, @Nullable VoxelModel.PartQuads layer) {
      ((ModelPartAccess)(Object)modelPart).kothv$voxels(layer);
   }

   private static boolean covered(ItemStack stack, EquipmentSlot equipmentSlot) {
      return stack.isEmpty() ? false : equipmentSlot == EquipmentSlot.HEAD || armor(stack, equipmentSlot);
   }

   private static boolean armor(ItemStack stack, EquipmentSlot equipmentSlot) {
      if (stack.isEmpty()) {
         return false;
      } else {
         EquippableComponent equippableComponent = stack.get(DataComponentTypes.EQUIPPABLE);
         if (equippableComponent != null && equippableComponent.slot() == equipmentSlot && !equippableComponent.assetId().isEmpty()) {
            EquipmentModelLoader equipmentModelLoader = equipment;
            if (equipmentModelLoader == null) {
               return true;
            } else {
               EquipmentModel equipmentModel = equipmentModelLoader.get(equippableComponent.assetId().get());
               return !equipmentModel.getLayers(equipmentSlot == EquipmentSlot.LEGS ? LayerType.HUMANOID_LEGGINGS : LayerType.HUMANOID).isEmpty();
            }
         } else {
            return false;
         }
      }
   }

   public static void hideArmor(Object item, PlayerEntityRenderState playerEntityRenderState) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (item == client.player && module().enabled() && module().hideArmor.enabled() && !client.options.getPerspective().isFirstPerson()) {
         if (armor(playerEntityRenderState.equippedHeadStack, EquipmentSlot.HEAD)) {
            playerEntityRenderState.equippedHeadStack = ItemStack.EMPTY;
         }

         if (armor(playerEntityRenderState.equippedChestStack, EquipmentSlot.CHEST)) {
            playerEntityRenderState.equippedChestStack = ItemStack.EMPTY;
         }

         if (armor(playerEntityRenderState.equippedLegsStack, EquipmentSlot.LEGS)) {
            playerEntityRenderState.equippedLegsStack = ItemStack.EMPTY;
         }

         if (armor(playerEntityRenderState.equippedFeetStack, EquipmentSlot.FEET)) {
            playerEntityRenderState.equippedFeetStack = ItemStack.EMPTY;
         }
      }
   }

   public static void equipment(EquipmentModelLoader equipmentModelLoader) {
      equipment = equipmentModelLoader;
   }

   public static void paint(VoxelModel.PartQuads kothv$voxels, Entry entry, VertexConsumer vertexConsumer, int light, int overlay, int color) {
      long now = timing ? System.nanoTime() : 0L;
      float thickness = shellThickness(kothv$voxels);
      Matrix4f matrix = entry.getPositionMatrix();
      int alpha = color >>> 24;
      int red = color >>> 16 & 0xFF;
      int green = color >>> 8 & 0xFF;
      int blue = color & 0xFF;

      for (int i = 0; i < 4; i++) {
         float shade = VoxelModel.SHADE[i];
         SHADED[i] = alpha << 24 | Math.round(red * shade) << 16 | Math.round(green * shade) << 8 | Math.round(blue * shade);
      }

      int[] quads = kothv$voxels.data;
      int[] box = kothv$voxels.box;
      float originX = box[0];
      float originY = box[1];
      float originZ = box[2];
      float cellSize = kothv$voxels.cellSize;
      boolean active = LimbBender.active();
      int minQuads = 0;

      for (int k = 0; minQuads < kothv$voxels.quads; k += 5) {
         int header = quads[k];
         int[] normal = VoxelModel.NORMALS[header & 7];
         if (active && LimbBender.lower(originY + cellSize * ((quads[k + 1] >>> 8 & 0xFF) + (quads[k + 3] >>> 8 & 0xFF)) / 2.0F)) {
            LimbBender.turnNormal(normal[0], normal[1], normal[2], BENT);
            entry.transformNormal(BENT[0], BENT[1], BENT[2], NORMAL);
         } else {
            entry.transformNormal(normal[0], normal[1], normal[2], NORMAL);
         }

         float x = NORMAL.x;
         float y = NORMAL.y;
         float z = NORMAL.z;
         float texelX = header >>> 3 & 63;
         float texelY = header >>> 9 & 63;

         for (int j = 0; j < 4; j++) {
            int packedCorner = quads[k + 1 + j];
            float paintCellSize = originX + (packedCorner & 0xFF) * cellSize + offset(packedCorner >>> 24, thickness);
            float otherCellSize = originY + (packedCorner >>> 8 & 0xFF) * cellSize + offset(packedCorner >>> 26, thickness);
            float nextCellSize = originZ + (packedCorner >>> 16 & 0xFF) * cellSize + offset(packedCorner >>> 28, thickness);
            if (active) {
               LimbBender.map(paintCellSize, otherCellSize, nextCellSize, BENT);
               paintCellSize = BENT[0];
               otherCellSize = BENT[1];
               nextCellSize = BENT[2];
            }

            matrix.transformPosition(paintCellSize / 16.0F, otherCellSize / 16.0F, nextCellSize / 16.0F, POSITION);
            int uvBits = header >>> 23 + 2 * j & 3;
            float u = (texelX + ((uvBits & 1) != 0 ? 0.98F : 0.02F)) / 64.0F;
            float v = (texelY + ((uvBits & 2) != 0 ? 0.98F : 0.02F)) / 64.0F;
            vertexConsumer.vertex(POSITION.x, POSITION.y, POSITION.z, SHADED[header >>> 15 + 2 * j & 3], u, v, overlay, light, x, y, z);
         }

         minQuads++;
      }

      if (timing) {
         paintNanos = paintNanos + (System.nanoTime() - now);
         paintQuads = paintQuads + kothv$voxels.quads;
      }
   }

   public static float shellThickness(VoxelModel.PartQuads kothv$voxels) {
      return VoxelModel.THICKNESS[kothv$voxels.part] * module().depth.floatValue();
   }

   private static float offset(int code, float thickness) {
      code &= 3;
      return code == 1 ? -thickness : (code == 2 ? thickness : 0.0F);
   }

   @Nullable
   public static VoxelModel.ModelLayers voxelsOf(Identifier texturePath, boolean kothv$slim) {
      return SkinModelCache.get(texturePath, kothv$slim);
   }

   @Nullable
   public static VoxelModel.ModelLayers layers(SkinTextures skin) {
      return module().enabled() ? SkinModelCache.get(skin.body().texturePath(), skin.model() == PlayerSkinType.SLIM) : null;
   }

   public static int triangles(ByteBuffer byteBuffer, VoxelModel.PartQuads layer, Matrix4f matrix4f) {
      float floatValue = VoxelModel.THICKNESS[layer.part] * module().depth.floatValue();
      int triangles = 0;

      for (int i = 0; i < layer.quads && byteBuffer.remaining() >= 168; i++) {
         int[] normal = VoxelModel.NORMALS[layer.normal(i)];
         matrix4f.transformDirection(NORMAL.set(normal[0], normal[1], normal[2])).normalize();
         byte data = (byte)Math.round(NORMAL.x * 127.0F);
         byte trianglesData = (byte)Math.round(NORMAL.y * 127.0F);
         byte otherData = (byte)Math.round(NORMAL.z * 127.0F);
         float texelU = layer.texelU(i);
         float texelV = layer.texelV(i);

         for (int corner : TRIANGLES) {
            matrix4f.transformPosition(
               POSITION.set(layer.coordinate(i, corner, 0, floatValue), layer.coordinate(i, corner, 1, floatValue), layer.coordinate(i, corner, 2, floatValue))
            );
            int uvCorner = layer.uvCorner(i, corner);
            byteBuffer.putFloat(POSITION.x).putFloat(POSITION.y).putFloat(POSITION.z);
            byteBuffer.putFloat((texelU + ((uvCorner & 1) != 0 ? 0.98F : 0.02F)) / 64.0F).putFloat((texelV + ((uvCorner & 2) != 0 ? 0.98F : 0.02F)) / 64.0F);
            byte nextData = (byte)Math.round(VoxelModel.SHADE[layer.shade(i, corner)] * 255.0F);
            byteBuffer.put(nextData).put(nextData).put(nextData).put((byte)-1);
            byteBuffer.put(data).put(trianglesData).put(otherData).put((byte)0);
            triangles++;
         }
      }

      return triangles;
   }

   public static SkinTextures wear(AbstractClientPlayerEntity abstractClientPlayerEntity, SkinTextures returnValue) {
      if (!bypass && abstractClientPlayerEntity == MinecraftClient.getInstance().player) {
         return module().enabled() ? module().preset().dress(returnValue) : returnValue;
      } else {
         return returnValue;
      }
   }

   public static void size(Object item, PlayerEntityRenderState playerEntityRenderState) {
      if (item == MinecraftClient.getInstance().player) {
         float widthScale = shown[0];
         float eyeScale = widthScale * (24.0F + 8.0F * shown[2]) / 32.0F;
         if (widthScale != 1.0F || eyeScale != 1.0F) {
            playerEntityRenderState.baseScale *= widthScale;
            playerEntityRenderState.standingEyeHeight *= eyeScale;
            if (playerEntityRenderState.nameLabelPos != null) {
               playerEntityRenderState.nameLabelPos = playerEntityRenderState.nameLabelPos.multiply(eyeScale);
            }
         }

         playerEntityRenderState.shadowRadius = playerEntityRenderState.shadowRadius * (widthScale * (0.5F + 0.5F * shown[4]));
      }
   }

   public static void shape(PlayerEntityModel model, PlayerEntityRenderState state) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (player != null && state.id == player.getId()) {
         if (!plain()) {
            model.head.xScale = model.head.xScale * shown[1];
            model.head.yScale = model.head.yScale * shown[2];
            model.head.zScale = model.head.zScale * shown[3];
            model.body.xScale = model.body.xScale * shown[4];
            model.body.zScale = model.body.zScale * shown[5];
            float shoulderScale = (4.0F * shown[4] + 1.0F) / 5.0F;
            model.rightArm.originX *= shoulderScale;
            model.rightArm.originZ *= shoulderScale;
            model.leftArm.originX *= shoulderScale;
            model.leftArm.originZ *= shoulderScale;
            model.rightLeg.originX = model.rightLeg.originX * shown[4];
            model.leftLeg.originX = model.leftLeg.originX * shown[4];
            model.rightLeg.xScale = model.rightLeg.xScale * shown[6];
            model.rightLeg.zScale = model.rightLeg.zScale * shown[7];
            model.leftLeg.xScale = model.leftLeg.xScale * shown[6];
            model.leftLeg.zScale = model.leftLeg.zScale * shown[7];
         }
      }
   }

   private static boolean plain() {
      for (float factor : shown) {
         if (factor != 1.0F) {
            return false;
         }
      }

      return true;
   }

   public static float yourHeight() {
      return shown[0];
   }

   public static float bodyWidth() {
      return shown[4];
   }

   public static float armSpread() {
      return (4.0F * shown[4] + 1.0F) / 5.0F;
   }

   public static void build(Matrix4f headMatrix, int part) {
      switch (part) {
         case 0:
            headMatrix.scale(shown[1], shown[2], shown[3]);
            break;
         case 1:
            headMatrix.scale(shown[4], 1.0F, shown[5]);
         case 2:
         case 3:
         default:
            break;
         case 4:
         case 5:
            headMatrix.scale(shown[6], 1.0F, shown[7]);
      }
   }

   public static float drawnHeight(Object item) {
      return item == MinecraftClient.getInstance().player ? shown[0] : 1.0F;
   }

   private static void ease() {
      SkinPreset preset = module().enabled() && module().size.enabled() ? module().preset() : SkinPreset.OWN;
      SkinPreset.Proportions proportions = devBuild != null && preset != SkinPreset.OWN ? devBuild : preset.build;
      float presetHeight = preset.height;
      TARGET[0] = proportions.scale(presetHeight);
      TARGET[1] = proportions.headWidth();
      TARGET[2] = proportions.headHeight();
      TARGET[3] = proportions.headDepth();
      TARGET[4] = proportions.bodyWidth();
      TARGET[5] = proportions.bodyDepth();
      TARGET[6] = proportions.legWidth();
      TARGET[7] = proportions.legDepth();
      long now = System.nanoTime();
      float deltaNow = easedAt == 0L ? 1.0F : Math.min(0.25F, (float)(now - easedAt) / 1.0E9F);
      easedAt = now;
      float blend = 1.0F - (float)Math.exp(-deltaNow * 9.0F);

      for (int i = 0; i < shown.length; i++) {
         shown[i] = shown[i] + (TARGET[i] - shown[i]) * blend;
         if (Math.abs(TARGET[i] - shown[i]) < 0.001F) {
            shown[i] = TARGET[i];
         }
      }
   }

   @Nullable
   public static SkinTextures own() {
      bypass = true;

      SkinTextures skin;
      try {
         skin = SkinHelper.skin();
      } finally {
         bypass = false;
      }

      return skin;
   }

   public static void release() {
   }

   public static void frame() {
      ease();
      if (timing) {
         frames++;
         long now = System.nanoTime();
         if (now - lastReport > 2000000000L) {
            if (frames > 0L) {
               KothBase.LOGGER
                  .info(
                     "3D Skins: {} quads and {} ms a frame over {} frames; {}",
                     new Object[]{paintQuads / frames, String.format(Locale.ROOT, "%.3f", paintNanos / 1000000.0 / frames), frames, SkinModelCache.stats()}
                  );
            }

            frames = 0L;
            paintQuads = 0L;
            paintNanos = 0L;
            lastReport = now;
         }
      }
   }

   public static void reloaded() {
      SpiderMaskRenderer.close();
      SkinModelCache.clear();
   }

   public static void dev(String command) {
      String[] split = command.split(";", 2);
      String argument = split.length > 1 ? split[1] : "";
      String verb = split[0];
      switch (verb) {
         case "wear":
            SkinPreset byKey = SkinPreset.byKey(argument);
            if (byKey != null) {
               module().skin.set(byKey.label);
            }
            break;
         case "depth":
            module().depth.set(Double.parseDouble(argument));
            break;
         case "build":
            String[] entries = argument.isEmpty() ? new String[0] : argument.split(";");
            devBuild = entries.length < 7
               ? null
               : new SkinPreset.Proportions(
                  Float.parseFloat(entries[0]),
                  Float.parseFloat(entries[1]),
                  Float.parseFloat(entries[2]),
                  Float.parseFloat(entries[3]),
                  Float.parseFloat(entries[4]),
                  Float.parseFloat(entries[5]),
                  Float.parseFloat(entries[6])
               );
            break;
         case "timing":
            timing = Boolean.parseBoolean(argument);
            lastReport = System.nanoTime();
            frames = 0L;
            paintQuads = 0L;
            paintNanos = 0L;
            break;
         case "clear":
            SkinModelCache.clear();
            break;
         case "habit":
            SkinMotion.devHabit(Integer.parseInt(argument));
            break;
         case "log":
            KothBase.LOGGER.info("3D Skins: {}, wearing {}, depth {}", new Object[]{SkinModelCache.stats(), module().preset().label, module().depth.get()});
            break;
         default:
            KothBase.LOGGER.warn("3D Skins: unknown dev step {}", command);
      }
   }
}
