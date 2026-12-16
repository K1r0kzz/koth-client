/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.categories.misc.CustomSkin;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.utils.ForeShinScale;
import dev.koth.engine.utils.KothengineWarm;
import dev.koth.engine.utils.LoftLatheCopy;
import dev.koth.engine.utils.PoseProgress;
import dev.koth.engine.utils.TextureKothengineUtils;
import dev.koth.engine.utils.WarmBrainrotBase;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class RenderMatrixUtilsWarm {
    private static final RenderStateDataKey<Frame> dataKey = RenderStateDataKey.create(() -> "koth:brainrot");
    private static final Set<String> SKIN_CUSTOM_SET = new HashSet<String>();
    private static final Map<KothengineWarm, ForeShinScale> FORE_SHIN_CACHE = new IdentityHashMap<KothengineWarm, ForeShinScale>();
    private static final Map<KothengineWarm, float[]> PERSON_CUSTOM_CACHE = new IdentityHashMap<KothengineWarm, float[]>();
    private static final Map<KothengineWarm, float[]> MAX_AMOUNTS_CACHE = new IdentityHashMap<KothengineWarm, float[]>();
    private static final Vector3f VECTOR3_FVECTOR3F = new Vector3f();
    private static final Vector3f VECTOR3F = new Vector3f();

    private static float[] getAmounts(WarmBrainrotBase warmBrainrotBase, KothengineWarm kothengineWarm, PoseProgress poseProgress) {
        ForeShinScale ifAbsent = FORE_SHIN_CACHE.computeIfAbsent(kothengineWarm, KothengineWarm::getListSize);
        ifAbsent.getAmounts();
        warmBrainrotBase.handleShinProgress(poseProgress, ifAbsent);
        float[] matrixWarmValues = kothengineWarm.getAmounts();
        kothengineWarm.handleAmounts(ifAbsent, matrixWarmValues);
        return matrixWarmValues;
    }

    private static void handleCustomSkin(WarmBrainrotBase warmBrainrotBase, String customSkinText, Throwable throwable) {
        if (SKIN_CUSTOM_SET.add(warmBrainrotBase.formatTungDin())) {
            try {
                DisabledEnabled.getInstance().handleDisabledEnabled("Custom Skin", warmBrainrotBase.formatTungDinString() + " failed to render and was switched off", false);
            } catch (Throwable throwable2) {
                // empty catch block
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    public static boolean canCustomSubmit(OrderedRenderCommandQueue orderedRenderCommandQueue, PlayerEntityRenderState playerEntityRenderState, MatrixStack matrixStack, RenderLayer renderLayer, int customSubmitValue, int customSubmitValue2, int customSubmitValue3, int vectorOutlineValue) {
        Frame frame = (Frame)playerEntityRenderState.getData(dataKey);
        if (frame == null) {
            return false;
        }
        WarmBrainrotBase warmBrainrotBase = frame.warmBrainrotBase;
        if (SKIN_CUSTOM_SET.contains(warmBrainrotBase.formatTungDin())) {
            return false;
        }
        try {
            boolean customSubmitFlag2;
            KothengineWarm classKothengineWarm = warmBrainrotBase.getClassKothengineWarm();
            if (classKothengineWarm == null) {
                return false;
            }
            KothengineWarm cameraFlag = RenderMatrixUtilsWarm.getCameraFlag(warmBrainrotBase, classKothengineWarm, frame);
            frame.poseProgress.headYawRadians = -playerEntityRenderState.relativeHeadYaw * ((float)Math.PI / 180);
            frame.poseProgress.shinProgressAmount = -playerEntityRenderState.pitch * ((float)Math.PI / 180);
            Identifier kothengineTexture = TextureKothengineUtils.getKothengineTexture(warmBrainrotBase, classKothengineWarm);
            float[] customSubmitValues = RenderMatrixUtilsWarm.getAmounts(warmBrainrotBase, cameraFlag, frame.poseProgress);
            boolean customSubmitFlag = renderLayer != null && renderLayer.isOutline();
            boolean bl = customSubmitFlag2 = customSubmitValue3 >>> 24 < 255;
            RenderLayer renderLayer2 = customSubmitFlag ? RenderLayers.outlineNoCull((Identifier)kothengineTexture) : (customSubmitFlag2 ? RenderLayers.entityTranslucent((Identifier)kothengineTexture) : RenderLayers.entityCutoutNoCull((Identifier)kothengineTexture));
            matrixStack.push();
            try {
                matrixStack.translate(0.0f, 1.501f, 0.0f);
                matrixStack.scale(-0.0625f, -0.0625f, 0.0625f);
                if (!playerEntityRenderState.flipUpsideDown) {
                    if (playerEntityRenderState.isInSneakingPose) {
                        matrixStack.translate(0.0f, 2.1333334f, 0.0f);
                    }
                    if (playerEntityRenderState.hasVehicle) {
                        matrixStack.translate(0.0f, -Math.max(0.0f, warmBrainrotBase.getAmount(classKothengineWarm) - 10.240001f), 0.0f);
                    }
                }
                if (!customSubmitFlag) {
                    orderedRenderCommandQueue.submitCustom(matrixStack, renderLayer2, (entry, colorx) -> RenderMatrixUtilsWarm.handleVectorEmit(warmBrainrotBase, cameraFlag, customSubmitValues, -1, entry, colorx, customSubmitValue3, customSubmitValue, customSubmitValue2));
                    if (vectorOutlineValue == 0) {
                        boolean bl2 = true;
                        return bl2;
                    }
                    Optional affectedOutline = renderLayer2.getAffectedOutline();
                    if (affectedOutline.isPresent()) {
                        orderedRenderCommandQueue.submitCustom(matrixStack, (RenderLayer)affectedOutline.get(), (entry2, vertices) -> RenderMatrixUtilsWarm.handleVectorOutline(warmBrainrotBase, cameraFlag, customSubmitValues, entry2, vertices, vectorOutlineValue));
                    }
                    boolean bl3 = true;
                    return bl3;
                }
                int customSubmitValue5 = vectorOutlineValue != 0 ? vectorOutlineValue : customSubmitValue3;
                orderedRenderCommandQueue.submitCustom(matrixStack, renderLayer2, (mats, vertices2) -> RenderMatrixUtilsWarm.handleVectorOutline(warmBrainrotBase, cameraFlag, customSubmitValues, mats, vertices2, customSubmitValue5));
                boolean customSubmit = true;
                return customSubmit;
            } finally {
                matrixStack.pop();
            }
        } catch (Throwable e) {
            RenderMatrixUtilsWarm.handleCustomSkin(warmBrainrotBase, "render", e);
            return false;
        }
    }

    static float[] getAmounts(float matrixWarmLimit) {
        if (!(matrixWarmLimit <= 0.0f) && !(matrixWarmLimit >= 10.0f)) {
            float matrixWarmFactor = Math.min(2.0f, 10.0f / matrixWarmLimit);
            return new float[]{matrixWarmFactor, 12.0f - matrixWarmLimit * matrixWarmFactor};
        }
        return new float[]{1.0f, 0.0f};
    }

    public static boolean canInvisible(PlayerEntityRenderState playerEntityRenderState) {
        return !playerEntityRenderState.invisible && playerEntityRenderState.getData(dataKey) != null;
    }

    public static void updateCustomSkin() {
        SKIN_CUSTOM_SET.clear();
        FORE_SHIN_CACHE.clear();
        PERSON_CUSTOM_CACHE.clear();
        MAX_AMOUNTS_CACHE.clear();
    }

    private static KothengineWarm getCameraFlag(WarmBrainrotBase warmBrainrotBase, KothengineWarm cameraFlag, Frame frame) {
        if (!frame.progressPoseActive && !(frame.toCamera <= 64.0)) {
            KothengineWarm classKothengine = warmBrainrotBase.getClassKothengine();
            if (classKothengine == null) {
                return cameraFlag;
            }
            if (frame.toCamera <= 576.0) {
                return classKothengine;
            }
            KothengineWarm classThrowableThread = warmBrainrotBase.getClassThrowableThread();
            return classThrowableThread != null ? classThrowableThread : classKothengine;
        }
        return cameraFlag;
    }

    private static void handleVectorEmit(WarmBrainrotBase warmBrainrotBase, KothengineWarm kothengineWarm, float[] vectorEmitValues, int vectorEmitValue, MatrixStack.Entry entry, VertexConsumer vertices, int vectorEmitValue2, int customSubmitValue, int vectorEmitValue4) {
        try {
            Matrix4f positionMatrix = entry.getPositionMatrix();
            boolean vectorEmitFlag = vectorEmitValue2 != -1;
            for (int i = 0; i < kothengineWarm.listSize; ++i) {
                float[] loftLatheValues;
                if (vectorEmitValue >= 0 && !kothengineWarm.canFlag(i, vectorEmitValue) || (loftLatheValues = kothengineWarm.vectorEmitFloats[i]).length == 0) continue;
                int index = i * 21;
                float vectorEmitFactor = vectorEmitValues[index];
                float vectorEmitFactor2 = vectorEmitValues[index + 1];
                float vectorEmitFactor3 = vectorEmitValues[index + 2];
                float vectorEmitValue5 = vectorEmitValues[index + 3];
                float vectorEmitFactor4 = vectorEmitValues[index + 4];
                float vectorEmitFactor5 = vectorEmitValues[index + 5];
                float vectorEmitFactor6 = vectorEmitValues[index + 6];
                float vectorEmitValue6 = vectorEmitValues[index + 7];
                float vectorEmitFactor7 = vectorEmitValues[index + 8];
                float vectorEmitFactor8 = vectorEmitValues[index + 9];
                float vectorEmitFactor9 = vectorEmitValues[index + 10];
                float vectorEmitValue7 = vectorEmitValues[index + 11];
                float vectorEmitFactor10 = vectorEmitValues[index + 12];
                float vectorEmitFactor11 = vectorEmitValues[index + 13];
                float vectorEmitFactor12 = vectorEmitValues[index + 14];
                float vectorEmitFactor13 = vectorEmitValues[index + 15];
                float vectorEmitFactor14 = vectorEmitValues[index + 16];
                float vectorEmitFactor15 = vectorEmitValues[index + 17];
                float vectorEmitFactor16 = vectorEmitValues[index + 18];
                float vectorEmitFactor17 = vectorEmitValues[index + 19];
                float vectorEmitFactor18 = vectorEmitValues[index + 20];
                for (int j = 0; j < loftLatheValues.length; j += 9) {
                    float vectorEmitFactor19 = loftLatheValues[j];
                    float vectorEmitFactor20 = loftLatheValues[j + 1];
                    float vectorEmitFactor21 = loftLatheValues[j + 2];
                    positionMatrix.transformPosition(vectorEmitFactor * vectorEmitFactor19 + vectorEmitFactor2 * vectorEmitFactor20 + vectorEmitFactor3 * vectorEmitFactor21 + vectorEmitValue5, vectorEmitFactor4 * vectorEmitFactor19 + vectorEmitFactor5 * vectorEmitFactor20 + vectorEmitFactor6 * vectorEmitFactor21 + vectorEmitValue6, vectorEmitFactor7 * vectorEmitFactor19 + vectorEmitFactor8 * vectorEmitFactor20 + vectorEmitFactor9 * vectorEmitFactor21 + vectorEmitValue7, VECTOR3_FVECTOR3F);
                    float vectorEmitFactor22 = loftLatheValues[j + 5];
                    float vectorEmitFactor23 = loftLatheValues[j + 6];
                    float vectorEmitFactor24 = loftLatheValues[j + 7];
                    entry.transformNormal(vectorEmitFactor10 * vectorEmitFactor22 + vectorEmitFactor11 * vectorEmitFactor23 + vectorEmitFactor12 * vectorEmitFactor24, vectorEmitFactor13 * vectorEmitFactor22 + vectorEmitFactor14 * vectorEmitFactor23 + vectorEmitFactor15 * vectorEmitFactor24, vectorEmitFactor16 * vectorEmitFactor22 + vectorEmitFactor17 * vectorEmitFactor23 + vectorEmitFactor18 * vectorEmitFactor24, VECTOR3F);
                    int matrixWarmValue = LoftLatheCopy.getValue(loftLatheValues, j);
                    if (vectorEmitFlag) {
                        matrixWarmValue = RenderMatrixUtilsWarm.getValue(matrixWarmValue, vectorEmitValue2);
                    }
                    vertices.vertex(RenderMatrixUtilsWarm.VECTOR3_FVECTOR3F.x, RenderMatrixUtilsWarm.VECTOR3_FVECTOR3F.y, RenderMatrixUtilsWarm.VECTOR3_FVECTOR3F.z, matrixWarmValue, loftLatheValues[j + 3], loftLatheValues[j + 4], vectorEmitValue4, customSubmitValue, RenderMatrixUtilsWarm.VECTOR3F.x, RenderMatrixUtilsWarm.VECTOR3F.y, RenderMatrixUtilsWarm.VECTOR3F.z);
                }
            }
        } catch (Throwable e) {
            RenderMatrixUtilsWarm.handleCustomSkin(warmBrainrotBase, "emit", e);
        }
    }

    private RenderMatrixUtilsWarm() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean canPersonCustom(OrderedRenderCommandQueue orderedRenderCommandQueue, ModelPart modelPart, MatrixStack matrixStack, int personCustomValue, boolean personCustomFlag) {
        MinecraftClient instance = MinecraftClient.getInstance();
        if (instance.player == null) {
            return false;
        }
        WarmBrainrotBase brainrotTurn = CustomSkin.getBrainrotTurn((AbstractClientPlayerEntity)instance.player);
        if (brainrotTurn != null && !SKIN_CUSTOM_SET.contains(brainrotTurn.formatTungDin())) {
            try {
                KothengineWarm classKothengineWarm = brainrotTurn.getClassKothengineWarm();
                if (classKothengineWarm == null) {
                    brainrotTurn.updateThrowableThread();
                    return false;
                }
                int vectorEmitValue = classKothengineWarm.personCustomValue;
                if (vectorEmitValue < 0) {
                    return true;
                }
                Identifier kothengineTexture = TextureKothengineUtils.getKothengineTexture(brainrotTurn, classKothengineWarm);
                float[] ifAbsent = PERSON_CUSTOM_CACHE.computeIfAbsent(classKothengineWarm, kothengineWarm -> {
                    float[] personCustomValues = kothengineWarm.getAmounts();
                    kothengineWarm.handleAmounts(kothengineWarm.getListSize(), personCustomValues);
                    return personCustomValues;
                });
                float[] ifAbsent2 = MAX_AMOUNTS_CACHE.computeIfAbsent(classKothengineWarm, kothengineWarm2 -> RenderMatrixUtilsWarm.getAmounts(kothengineWarm2.getMax()));
                matrixStack.push();
                try {
                    modelPart.applyTransform(matrixStack);
                    matrixStack.scale(personCustomFlag ? -0.0625f : 0.0625f, -0.0625f, 0.0625f);
                    matrixStack.translate(0.0f, -ifAbsent2[1], 0.0f);
                    matrixStack.scale(ifAbsent2[0], ifAbsent2[0], ifAbsent2[0]);
                    matrixStack.translate(-classKothengineWarm.personCustomTable[3 * vectorEmitValue], -classKothengineWarm.personCustomTable[3 * vectorEmitValue + 1], -classKothengineWarm.personCustomTable[3 * vectorEmitValue + 2]);
                    orderedRenderCommandQueue.submitCustom(matrixStack, RenderLayers.entityCutoutNoCull((Identifier)kothengineTexture), (entry, arm) -> RenderMatrixUtilsWarm.handleVectorEmit(brainrotTurn, classKothengineWarm, ifAbsent, vectorEmitValue, entry, arm, -1, personCustomValue, OverlayTexture.DEFAULT_UV));
                } finally {
                    matrixStack.pop();
                }
                return true;
            } catch (Throwable e) {
                RenderMatrixUtilsWarm.handleCustomSkin(brainrotTurn, "first person", e);
                return false;
            }
        }
        return false;
    }

    private static int getValue(int matrixWarmValue, int matrixWarmValue2) {
        int matrixWarmValue3 = (matrixWarmValue >>> 24) * (matrixWarmValue2 >>> 24) / 255;
        int matrixWarmValue4 = (matrixWarmValue >> 16 & 0xFF) * (matrixWarmValue2 >> 16 & 0xFF) / 255;
        int matrixWarmValue5 = (matrixWarmValue >> 8 & 0xFF) * (matrixWarmValue2 >> 8 & 0xFF) / 255;
        int matrixWarmValue6 = (matrixWarmValue & 0xFF) * (matrixWarmValue2 & 0xFF) / 255;
        return matrixWarmValue3 << 24 | matrixWarmValue4 << 16 | matrixWarmValue5 << 8 | matrixWarmValue6;
    }

   public static void handleProgressPose(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState) {
      try {
         if (playerEntityRenderState.getData(dataKey) != null) {
            playerEntityRenderState.setData(dataKey, null);
         }

         if (!(playerLikeEntity instanceof AbstractClientPlayerEntity abstractClientPlayerEntity)) {
            return;
         }

         WarmBrainrotBase brainrotTurn = CustomSkin.getBrainrotTurn(abstractClientPlayerEntity);
         if (brainrotTurn == null || SKIN_CUSTOM_SET.contains(brainrotTurn.formatTungDin())) {
            return;
         }

         if (brainrotTurn.getClassKothengineWarm() == null) {
            brainrotTurn.updateThrowableThread();
            return;
         }

         RenderMatrixUtilsWarm.Frame frame = new RenderMatrixUtilsWarm.Frame(brainrotTurn);
         PoseProgress poseProgress = frame.poseProgress;
         poseProgress.age = playerEntityRenderState.age;
         poseProgress.animationProgress = playerEntityRenderState.limbSwingAnimationProgress;
         poseProgress.limbSwingStrength = Math.min(1.0F, Math.max(0.0F, playerEntityRenderState.limbSwingAmplitude));
         poseProgress.swingProgress = playerEntityRenderState.handSwingProgress;
         poseProgress.leaningPitch = playerEntityRenderState.leaningPitch;
         poseProgress.sneakingPose = playerEntityRenderState.isInSneakingPose;
         poseProgress.gliding = playerEntityRenderState.isGliding;
         poseProgress.swimming = playerEntityRenderState.isSwimming;
         poseProgress.vehicle = playerEntityRenderState.hasVehicle;
         poseProgress.inPose = playerEntityRenderState.isInPose(EntityPose.SLEEPING);
         poseProgress.usingItem = playerEntityRenderState.isUsingItem;
         poseProgress.shinProgressActive = playerEntityRenderState.hurt;
         poseProgress.hashCode = abstractClientPlayerEntity.getUuid().hashCode();
         frame.progressPoseActive = abstractClientPlayerEntity == MinecraftClient.getInstance().player;
         if (frame.progressPoseActive && CustomSkin.scaleValue >= 0) {
            poseProgress.poseProgressActive = true;
            poseProgress.limbSwingStrength = 0.0F;
            poseProgress.swingProgress = 0.0F;
         }

         frame.toCamera = playerEntityRenderState.squaredDistanceToCamera;
         playerEntityRenderState.setData(dataKey, frame);
      } catch (Throwable var6) {
      }
   }

    private static void handleVectorOutline(WarmBrainrotBase warmBrainrotBase, KothengineWarm kothengineWarm, float[] vectorOutlineValues, MatrixStack.Entry entry, VertexConsumer vertices, int vectorOutlineValue) {
        try {
            Matrix4f positionMatrix = entry.getPositionMatrix();
            for (int i = 0; i < kothengineWarm.listSize; ++i) {
                float[] vectorOutlineValues2 = kothengineWarm.vectorEmitFloats[i];
                int index = i * 21;
                for (int j = 0; j < vectorOutlineValues2.length; j += 9) {
                    float vectorOutlineFactor = vectorOutlineValues2[j];
                    float vectorOutlineFactor2 = vectorOutlineValues2[j + 1];
                    float vectorOutlineFactor3 = vectorOutlineValues2[j + 2];
                    positionMatrix.transformPosition(vectorOutlineValues[index] * vectorOutlineFactor + vectorOutlineValues[index + 1] * vectorOutlineFactor2 + vectorOutlineValues[index + 2] * vectorOutlineFactor3 + vectorOutlineValues[index + 3], vectorOutlineValues[index + 4] * vectorOutlineFactor + vectorOutlineValues[index + 5] * vectorOutlineFactor2 + vectorOutlineValues[index + 6] * vectorOutlineFactor3 + vectorOutlineValues[index + 7], vectorOutlineValues[index + 8] * vectorOutlineFactor + vectorOutlineValues[index + 9] * vectorOutlineFactor2 + vectorOutlineValues[index + 10] * vectorOutlineFactor3 + vectorOutlineValues[index + 11], VECTOR3_FVECTOR3F);
                    vertices.vertex(RenderMatrixUtilsWarm.VECTOR3_FVECTOR3F.x, RenderMatrixUtilsWarm.VECTOR3_FVECTOR3F.y, RenderMatrixUtilsWarm.VECTOR3_FVECTOR3F.z).color(vectorOutlineValue).texture(vectorOutlineValues2[j + 3], vectorOutlineValues2[j + 4]);
                }
            }
        } catch (Throwable e) {
            RenderMatrixUtilsWarm.handleCustomSkin(warmBrainrotBase, "outline", e);
        }
    }

    private static final class Frame {
        boolean progressPoseActive;
        final PoseProgress poseProgress = new PoseProgress();
        final WarmBrainrotBase warmBrainrotBase;
        double toCamera;

        Frame(WarmBrainrotBase warmBrainrotBase) {
            this.warmBrainrotBase = warmBrainrotBase;
        }
    }
}

