package dev.koth.engine.mixins;

import dev.koth.engine.categories.visuals.Animations;
import dev.koth.engine.categories.visuals.HandCustomer;
import dev.koth.engine.categories.visuals.SwordInspect;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.utils.AttachmentFramebuffer;
import dev.koth.engine.utils.KnifeFinish;
import dev.koth.engine.utils.KnifeFinishTextures;
import dev.koth.engine.utils.KnifeHold;
import dev.koth.engine.utils.KnifeMesh;
import dev.koth.engine.utils.KnifeRig;
import java.lang.reflect.Method;
import java.util.function.IntToDoubleFunction;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.ShieldItem;
import net.minecraft.item.consume.UseAction;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({HeldItemRenderer.class})
public abstract class MixinHeldItemRenderer {
   @Shadow
   private ItemStack field_4048;
   @Shadow
   @Final
   private EntityRenderManager field_4046;
   @Unique
   private Matrix4f kothe$knifeCorrection;
   @Unique
   private Entry kothe$knifeArmEntry;
   @Unique
   private static Method kothe$applySwingTransformsMethod;
   @Unique
   private static Method kothe$applyUseTransformsMethod;
   @Unique
   private static boolean kothe$lancingResolved;

   @Inject(
      method = {"swingArm"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void koth$kothSwing(float progress, MatrixStack matrices, int side, Arm arm, CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (ModuleRegistry.getModule(Animations.class) instanceof Animations animation && animation.isEnabled()) {
         animation.swing(matrices, arm, progress);
         ci.cancel();
      }
   }

   @Shadow
   public abstract void method_3233(LivingEntity var1, ItemStack var2, ItemDisplayContext var3, MatrixStack var4, OrderedRenderCommandQueue var5, int var6);

   @Shadow
   protected abstract void method_65816(float var1, MatrixStack var2, int var3, Arm var4);

   @Shadow
   protected abstract void method_3224(MatrixStack var1, Arm var2, float var3);

   @Shadow
   protected abstract void method_3218(MatrixStack var1, float var2, Arm var3, ItemStack var4, PlayerEntity var5);

   @Shadow
   protected abstract void method_49340(MatrixStack var1, float var2, Arm var3, PlayerEntity var4);

   @Shadow
   protected abstract void method_3231(MatrixStack var1, OrderedRenderCommandQueue var2, int var3, float var4, float var5, float var6);

   @Shadow
   protected abstract void method_3222(MatrixStack var1, OrderedRenderCommandQueue var2, int var3, float var4, Arm var5, float var6, ItemStack var7);

   @Shadow
   protected abstract void method_3219(MatrixStack var1, OrderedRenderCommandQueue var2, int var3, float var4, float var5, Arm var6);

   @Inject(
      method = {"method_22976(FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_746;I)V"},
      at = {@At("HEAD")}
   )
   private void kothe$beforeHands(
      float kothbeforeHandsValue,
      MatrixStack matrixStack,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      ClientPlayerEntity clientPlayerEntity,
      int kothbeforeHandsValue2,
      CallbackInfo callbackInfo
   ) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      AttachmentFramebuffer.getInstance().updatePostTextureTrailSamplerActive();
   }

   @Inject(
      method = {"method_22976(FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_746;I)V"},
      at = {@At("TAIL")}
   )
   private void kothe$afterHands(
      float kothafterHandsValue,
      MatrixStack matrixStack,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      ClientPlayerEntity clientPlayerEntity,
      int kothafterHandsValue2,
      CallbackInfo callbackInfo
   ) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      AttachmentFramebuffer renderer = AttachmentFramebuffer.getInstance();
      renderer.updatePostTexture3();
      renderer.isAmountPost();
   }

   @Inject(
      method = {"method_3219(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;IFFLnet/minecraft/class_1306;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1007;method_4220(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;ILnet/minecraft/class_2960;Z)V"
      )}
   )
   private void kothe$knifeRightArm(
      MatrixStack matrixStack,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      int kothknifeRightValue,
      float kothknifeRightValue2,
      float kothknifeRightValue3,
      Arm arm,
      CallbackInfo callbackInfo
   ) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      this.kothe$poseKnifeArm(matrixStack);
   }

   @Inject(
      method = {"method_3219(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;IFFLnet/minecraft/class_1306;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1007;method_4221(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;ILnet/minecraft/class_2960;Z)V"
      )}
   )
   private void kothe$knifeLeftArm(
      MatrixStack matrixStack,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      int kothknifeLeftValue,
      float kothknifeLeftValue2,
      float kothknifeLeftValue3,
      Arm arm,
      CallbackInfo callbackInfo
   ) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      this.kothe$poseKnifeArm(matrixStack);
   }

   @Unique
   private void kothe$poseKnifeArm(MatrixStack matrixStack) {
      if (this.kothe$knifeCorrection != null) {
         matrixStack.multiplyPositionMatrix(this.kothe$knifeCorrection);
         this.kothe$knifeArmEntry = matrixStack.peek().copy();
      }
   }

   @Unique
   private boolean kothe$renderKnifeInHand(
      SwordInspect swordInspect,
      KnifeRig knifeRig,
      AbstractClientPlayerEntity abstractClientPlayerEntity,
      Arm arm,
      ItemStack stack,
      float kothrenderKnifeValue,
      float equipOffsetValue,
      MatrixStack matrices,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      int armHoldingValue
   ) {
      boolean meshes = KnifeMesh.canModel(knifeRig);
      if (!meshes && !swordInspect.canModelBaked(knifeRig)) {
         return false;
      } else {
         int side = arm == Arm.RIGHT ? 1 : -1;
         IntToDoubleFunction ch = KnifeHold.getIntToDoubleFunction(swordInspect.getSwishRound(kothrenderKnifeValue), kothrenderKnifeValue);
         this.kothe$knifeCorrection = kothe$matrix(KnifeHold.getAmounts(side, ch));
         this.kothe$knifeArmEntry = null;
         matrices.push();

         try {
            this.method_3219(matrices, orderedRenderCommandQueue, armHoldingValue, equipOffsetValue, 0.0F, arm);
         } finally {
            matrices.pop();
            this.kothe$knifeCorrection = null;
         }

         Entry armEntry = this.kothe$knifeArmEntry;
         this.kothe$knifeArmEntry = null;
         if (armEntry == null) {
            return false;
         } else {
            matrices.push();

            try {
               matrices.peek().copy(armEntry);
               ((PlayerEntityModel)(Object)this.field_4046.getPlayerRenderer(abstractClientPlayerEntity).getModel()).getArm(arm).applyTransform(matrices);
               matrices.multiplyPositionMatrix(
                  kothe$matrix(KnifeHold.getAmounts(side, 0.48, ch, abstractClientPlayerEntity.getSkin().model() == PlayerSkinType.SLIM))
               );
               float[] pose = new float[3];
               ItemDisplayContext ctx = arm == Arm.RIGHT ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
               KnifeFinishTextures.Skin finish = meshes
                  ? KnifeFinishTextures.getTimeRigs(knifeRig, KnifeFinish.getFinish(swordInspect.formatEnumKnifeFinish()))
                  : null;

               for (int i = 0; i < knifeRig.getParentParts(); i++) {
                  matrices.push();

                  try {
                     knifeRig.handlePivotParent(i, ch, pose);
                     matrices.translate(pose[1], pose[2], 0.0F);
                     matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(pose[0]));
                     KnifeMesh mesh = meshes ? KnifeMesh.getTexturesKnife(knifeRig.getParentParts(i).model()) : null;
                     KnifeFinish.Skin skin = finish != null ? finish.getSkins(i) : null;
                     if (mesh != null && mesh.canAmounts(skin)) {
                        orderedRenderCommandQueue.submitCustom(
                           matrices,
                           finish.renderLayerKothrenderKnife,
                           (entry, vertices) -> mesh.handleAmountsLight(entry, vertices, armHoldingValue, OverlayTexture.DEFAULT_UV, skin)
                        );
                        if (finish.canLayerRender(i)) {
                           orderedRenderCommandQueue.getBatchingQueue(1)
                              .submitCustom(matrices, finish.renderLayer, (entry, vertices2) -> mesh.handleAmounts(entry, vertices2, skin));
                        }

                        if (stack.hasGlint()) {
                           orderedRenderCommandQueue.submitCustom(
                              matrices,
                              RenderLayers.entityGlint(),
                              (entry, vertices3) -> mesh.handleAmountsLight(entry, vertices3, armHoldingValue, OverlayTexture.DEFAULT_UV)
                           );
                        }
                     } else if (mesh != null) {
                        orderedRenderCommandQueue.submitCustom(
                           matrices,
                           KnifeMesh.getCullCutout(),
                           (entry, vertices4) -> mesh.handleAmountsLight(entry, vertices4, armHoldingValue, OverlayTexture.DEFAULT_UV)
                        );
                        if (stack.hasGlint()) {
                           orderedRenderCommandQueue.submitCustom(
                              matrices,
                              RenderLayers.entityGlint(),
                              (entry, vertices5) -> mesh.handleAmountsLight(entry, vertices5, armHoldingValue, OverlayTexture.DEFAULT_UV)
                           );
                        }
                     } else {
                        matrices.translate(8.0F, 8.0F, 8.0F);
                        matrices.scale(16.0F, 16.0F, 16.0F);
                        this.method_3233(
                           abstractClientPlayerEntity,
                           swordInspect.getModelProbe(stack, knifeRig, i),
                           ctx,
                           matrices,
                           orderedRenderCommandQueue,
                           armHoldingValue
                        );
                     }
                  } finally {
                     matrices.pop();
                  }
               }
            } finally {
               matrices.pop();
            }

            return true;
         }
      }
   }

   @Unique
   private static Matrix4f kothe$matrix(double[] kothmatrixValues) {
      return new Matrix4f(
         (float)kothmatrixValues[0],
         (float)kothmatrixValues[4],
         (float)kothmatrixValues[8],
         (float)kothmatrixValues[12],
         (float)kothmatrixValues[1],
         (float)kothmatrixValues[5],
         (float)kothmatrixValues[9],
         (float)kothmatrixValues[13],
         (float)kothmatrixValues[2],
         (float)kothmatrixValues[6],
         (float)kothmatrixValues[10],
         (float)kothmatrixValues[14],
         (float)kothmatrixValues[3],
         (float)kothmatrixValues[7],
         (float)kothmatrixValues[11],
         (float)kothmatrixValues[15]
      );
   }

   @Unique
   private HandCustomer kothe$handCustomer() {
      return (HandCustomer)ModuleRegistry.getModule(HandCustomer.class);
   }

   @Inject(
      method = {"method_3228(Lnet/minecraft/class_742;FFLnet/minecraft/class_1268;FLnet/minecraft/class_1799;FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothe$renderFirstPersonItem(
      AbstractClientPlayerEntity abstractClientPlayerEntity,
      float kothrenderFirstValue,
      float kothrenderFirstValue2,
      Hand hand,
      float kothrenderKnifeValue,
      ItemStack stack,
      float equipOffsetValue,
      MatrixStack matrices,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      int glintEnumValue,
      CallbackInfo callbackInfo
   ) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      SwordInspect si = (SwordInspect)ModuleRegistry.getModule(SwordInspect.class);
      if (si != null && si.canSwappedSlot(abstractClientPlayerEntity, hand, stack)) {
         si.handleGlintEnum(abstractClientPlayerEntity, stack, matrices, orderedRenderCommandQueue, glintEnumValue);
         callbackInfo.cancel();
      } else {
         if (si != null && !abstractClientPlayerEntity.isUsingSpyglass() && !abstractClientPlayerEntity.isInvisible()) {
            KnifeRig rig = si.getHand(abstractClientPlayerEntity, hand, stack);
            if (rig != null
               && (rig != KnifeRig.BUTTERFLY_TP || si.isSwappedButterfly())
               && (!abstractClientPlayerEntity.isUsingItem() || abstractClientPlayerEntity.getActiveHand() != hand)) {
               Arm kArm = abstractClientPlayerEntity.getMainArm();
               if (this.kothe$renderKnifeInHand(
                  si, rig, abstractClientPlayerEntity, kArm, stack, kothrenderKnifeValue, equipOffsetValue, matrices, orderedRenderCommandQueue, glintEnumValue
               )) {
                  callbackInfo.cancel();
                  return;
               }
            }
         }

         if (si != null && si.canEmptyHand(hand, stack) && !abstractClientPlayerEntity.isUsingSpyglass()) {
            callbackInfo.cancel();
            Arm iArm = hand == Hand.MAIN_HAND ? abstractClientPlayerEntity.getMainArm() : abstractClientPlayerEntity.getMainArm().getOpposite();
            int iSide = iArm == Arm.RIGHT ? 1 : -1;
            matrices.push();
            si.handleMultiplyAnim(matrices, iSide, iArm);
            if (!abstractClientPlayerEntity.isInvisible()) {
               matrices.push();
               si.handleMultiplyTranslate(matrices, iSide, iArm);
               this.method_3219(matrices, orderedRenderCommandQueue, glintEnumValue, equipOffsetValue, 0.0F, iArm);
               matrices.pop();
            }

            this.method_3224(matrices, iArm, equipOffsetValue);
            si.handleAnimTranslate(matrices, iSide, iArm);
            si.handleAnimInspect(matrices, iSide, iArm);
            this.method_3233(
               abstractClientPlayerEntity,
               stack,
               iArm == Arm.RIGHT ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
               matrices,
               orderedRenderCommandQueue,
               glintEnumValue
            );
            matrices.pop();
         } else {
            HandCustomer hc = this.kothe$handCustomer();
            if (hc != null && hc.isBase() && !abstractClientPlayerEntity.isUsingSpyglass()) {
               callbackInfo.cancel();
               this.kothe$renderFirstPersonItemInternal(
                  hc,
                  abstractClientPlayerEntity,
                  kothrenderFirstValue,
                  kothrenderFirstValue2,
                  hand,
                  kothrenderKnifeValue,
                  stack,
                  equipOffsetValue,
                  matrices,
                  orderedRenderCommandQueue,
                  glintEnumValue
               );
            }
         }
      }
   }

   @Unique
   private void kothe$renderFirstPersonItemInternal(
      HandCustomer handCustomer,
      AbstractClientPlayerEntity abstractClientPlayerEntity,
      float kothrenderFirstValue,
      float kothrenderFirstValue2,
      Hand hand,
      float swingArmValue,
      ItemStack stack,
      float equipOffsetValue,
      MatrixStack matrices,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      int armHoldingValue
   ) {
      boolean isMainHand = hand == Hand.MAIN_HAND;
      Arm arm = isMainHand ? abstractClientPlayerEntity.getMainArm() : abstractClientPlayerEntity.getMainArm().getOpposite();
      matrices.push();
      if (stack.isEmpty()) {
         if (handCustomer.isBase()) {
            handCustomer.handleTranslateRight(matrices, arm);
         }

         if (isMainHand && !abstractClientPlayerEntity.isInvisible()) {
            this.method_3219(matrices, orderedRenderCommandQueue, armHoldingValue, equipOffsetValue, swingArmValue, arm);
         }
      } else if (stack.contains(DataComponentTypes.MAP_ID)) {
         if (handCustomer.isBase()) {
            handCustomer.handleTranslateRight(matrices, arm);
         }

         if (isMainHand && this.field_4048.isEmpty()) {
            this.method_3231(matrices, orderedRenderCommandQueue, armHoldingValue, kothrenderFirstValue2, equipOffsetValue, swingArmValue);
         } else {
            this.method_3222(matrices, orderedRenderCommandQueue, armHoldingValue, equipOffsetValue, arm, swingArmValue, stack);
         }
      } else if (stack.isOf(Items.CROSSBOW)) {
         if (handCustomer.isBase()) {
            handCustomer.handleTranslateRight(matrices, arm);
         }

         this.method_3224(matrices, arm, equipOffsetValue);
         boolean isCharged = CrossbowItem.isCharged(stack);
         boolean isRightArm = arm == Arm.RIGHT;
         int i = isRightArm ? 1 : -1;
         if (abstractClientPlayerEntity.isUsingItem()
            && abstractClientPlayerEntity.getItemUseTimeLeft() > 0
            && abstractClientPlayerEntity.getActiveHand() == hand
            && !isCharged) {
            matrices.translate(i * -0.4785682F, -0.094387F, 0.05731531F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-11.935F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 65.3F));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * -9.785F));
            float f = stack.getMaxUseTime(abstractClientPlayerEntity) - (abstractClientPlayerEntity.getItemUseTimeLeft() - kothrenderFirstValue + 1.0F);
            float g = f / CrossbowItem.getPullTime(stack, abstractClientPlayerEntity);
            float clamp = MathHelper.clamp(g, 0.0F, 1.0F);
            if (clamp > 0.1F) {
               float h = MathHelper.sin((f - 0.1F) * 1.3F);
               float k = h * (clamp - 0.1F);
               matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
            }

            matrices.translate(clamp * 0.0F, clamp * 0.0F, clamp * 0.04F);
            matrices.scale(1.0F, 1.0F, 1.0F + clamp * 0.2F);
            matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(i * 45.0F));
         } else {
            this.method_65816(swingArmValue, matrices, i, arm);
            if (isCharged && swingArmValue < 0.001F && isMainHand) {
               matrices.translate(i * -0.641864F, 0.0F, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 10.0F));
            }
         }

         this.method_3233(
            abstractClientPlayerEntity,
            stack,
            isRightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
            matrices,
            orderedRenderCommandQueue,
            armHoldingValue
         );
      } else {
         boolean isRightArm = arm == Arm.RIGHT;
         int side = isRightArm ? 1 : -1;
         if (abstractClientPlayerEntity.isUsingItem()
            && abstractClientPlayerEntity.getItemUseTimeLeft() > 0
            && abstractClientPlayerEntity.getActiveHand() == hand) {
            if (handCustomer.isBase()) {
               handCustomer.handleTranslateRight(matrices, arm);
            }

            UseAction useAction = stack.getUseAction();
            if (!useAction.hasNoOffset()) {
               this.method_3224(matrices, arm, equipOffsetValue);
            }

            switch (useAction) {
               case NONE:
               default:
                  break;
               case EAT:
               case DRINK:
                  this.method_3218(matrices, kothrenderFirstValue, arm, stack, abstractClientPlayerEntity);
                  this.method_3224(matrices, arm, equipOffsetValue);
                  break;
               case BLOCK:
                  if (!(stack.getItem() instanceof ShieldItem)) {
                     matrices.translate(side * -0.14142136F, 0.08F, 0.14142136F);
                     matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-102.25F));
                     matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 13.365F));
                     matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 78.05F));
                  }
                  break;
               case BOW: {
                  matrices.translate(side * -0.2785682F, 0.18344387F, 0.15731531F);
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-13.935F));
                  matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 35.3F));
                  matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * -9.785F));
                  float f = stack.getMaxUseTime(abstractClientPlayerEntity) - (abstractClientPlayerEntity.getItemUseTimeLeft() - kothrenderFirstValue + 1.0F);
                  float gx = f / 20.0F;
                  float kothrenderFirstLimit = (gx * gx + gx * 2.0F) / 3.0F;
                  if (kothrenderFirstLimit > 1.0F) {
                     kothrenderFirstLimit = 1.0F;
                  }

                  if (kothrenderFirstLimit > 0.1F) {
                     float h = MathHelper.sin((f - 0.1F) * 1.3F);
                     float k = h * (kothrenderFirstLimit - 0.1F);
                     matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
                  }

                  matrices.translate(kothrenderFirstLimit * 0.0F, kothrenderFirstLimit * 0.0F, kothrenderFirstLimit * 0.04F);
                  matrices.scale(1.0F, 1.0F, 1.0F + kothrenderFirstLimit * 0.2F);
                  matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(side * 45.0F));
                  break;
               }
               case TRIDENT: {
                  matrices.translate(side * -0.5F, 0.7F, 0.1F);
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-55.0F));
                  matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 35.3F));
                  matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * -9.785F));
                  float f = stack.getMaxUseTime(abstractClientPlayerEntity) - (abstractClientPlayerEntity.getItemUseTimeLeft() - kothrenderFirstValue + 1.0F);
                  float g = f / 10.0F;
                  if (g > 1.0F) {
                     g = 1.0F;
                  }

                  if (g > 0.1F) {
                     float h = MathHelper.sin((f - 0.1F) * 1.3F);
                     float k = h * (g - 0.1F);
                     matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
                  }

                  matrices.translate(0.0F, 0.0F, g * 0.2F);
                  matrices.scale(1.0F, 1.0F, 1.0F + g * 0.2F);
                  matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(side * 45.0F));
                  break;
               }
               case BRUSH:
                  this.method_49340(matrices, kothrenderFirstValue, arm, abstractClientPlayerEntity);
                  break;
               case BUNDLE:
                  this.method_65816(swingArmValue, matrices, side, arm);
                  break;
               case SPEAR: {
                  matrices.translate(side * 0.56F, -0.52F, -0.72F);
                  float f = stack.getMaxUseTime(abstractClientPlayerEntity) - (abstractClientPlayerEntity.getItemUseTimeLeft() - kothrenderFirstValue + 1.0F);
                  kothe$invokeLancingUse(abstractClientPlayerEntity.getTimeSinceLastKineticAttack(kothrenderFirstValue), matrices, f, arm, stack);
               }
            }
         } else if (abstractClientPlayerEntity.isUsingRiptide()) {
            if (handCustomer.isBase()) {
               handCustomer.handleTranslateRight(matrices, arm);
            }

            this.method_3224(matrices, arm, equipOffsetValue);
            matrices.translate(side * -0.4F, 0.8F, 0.3F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 65.0F));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * -85.0F));
         } else {
            boolean handled = false;
            if (handCustomer.isBase()) {
               handled = handCustomer.canMultiplyDegrees(swingArmValue, equipOffsetValue, matrices, side, arm);
            }

            if (!handled) {
               if (handCustomer.isBase()) {
                  handCustomer.handleTranslateRight(matrices, arm);
               }

               this.method_3224(matrices, arm, equipOffsetValue);
               switch (stack.getSwingAnimation().type()) {
                  case NONE:
                  default:
                     break;
                  case WHACK:
                     this.method_65816(swingArmValue, matrices, side, arm);
                     break;
                  case STAB:
                     kothe$invokeLancingSwing(swingArmValue, matrices, side, arm);
               }
            }
         }

         this.method_3233(
            abstractClientPlayerEntity,
            stack,
            isRightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
            matrices,
            orderedRenderCommandQueue,
            armHoldingValue
         );
      }

      matrices.pop();
   }

   @Unique
   private static void kothe$resolveLancing() {
      if (!kothe$lancingResolved) {
         kothe$lancingResolved = true;

         try {
            Class<?> lancingClass = Class.forName("net.minecraft.client.render.entity.state.Lancing");

            for (Method m : lancingClass.getDeclaredMethods()) {
               if ((m.getName().equals("method_75391") || m.getName().equals("applySwingTransforms") || m.getName().equals("applySwingOffset"))
                  && m.getParameterCount() == 4) {
                  m.setAccessible(true);
                  kothe$applySwingTransformsMethod = m;
               }

               if ((m.getName().equals("method_75396") || m.getName().equals("applyUseTransforms") || m.getName().equals("applyUseOffset"))
                  && m.getParameterCount() == 5) {
                  m.setAccessible(true);
                  kothe$applyUseTransformsMethod = m;
               }
            }
         } catch (Exception var5) {
         }
      }
   }

   @Unique
   private static void kothe$invokeLancingSwing(float kothinvokeLancingValue, MatrixStack matrixStack, int side, Arm arm) {
      kothe$resolveLancing();
      if (kothe$applySwingTransformsMethod != null) {
         try {
            kothe$applySwingTransformsMethod.invoke(null, kothinvokeLancingValue, matrixStack, side, arm);
         } catch (Exception var5) {
         }
      }
   }

   @Unique
   private static void kothe$invokeLancingUse(float kothinvokeLancingValue, MatrixStack matrixStack, float f, Arm arm, ItemStack stack) {
      kothe$resolveLancing();
      if (kothe$applyUseTransformsMethod != null) {
         try {
            kothe$applyUseTransformsMethod.invoke(null, kothinvokeLancingValue, matrixStack, f, arm, stack);
         } catch (Exception var6) {
         }
      }
   }
}
