package dev.koth.engine.utils;

import dev.koth.engine.categories.misc.CustomSkin;
import dev.koth.engine.categories.misc.SkinProtect;
import dev.koth.engine.gui.MatrixMatricesScreen;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.mixins.AccessorInventoryScreen;
import dev.koth.engine.render.KothRoundedUtils;
import java.awt.Color;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class QuaternionfRotateKothengine {
   private double lastAngleDegrees;
   private boolean quaternionfRotateActive;
   private float kothengineScaleAmount;
   private double quaternionfRotateAmount;
   private float bodyYawOffsetDegrees = 0.0F;

   public boolean canAmountFlag(
      double amount,
      double amount2,
      int quaternionfRotateValue,
      int quaternionfRotateValue2,
      int quaternionfRotateValue3,
      int quaternionfRotateValue4,
      int quaternionfRotateValue5
   ) {
      if (quaternionfRotateValue5 == 0
         && amount >= quaternionfRotateValue
         && amount <= quaternionfRotateValue + quaternionfRotateValue3
         && amount2 >= quaternionfRotateValue2
         && amount2 <= quaternionfRotateValue2 + quaternionfRotateValue4) {
         this.quaternionfRotateActive = true;
         this.lastAngleDegrees = amount;
         this.quaternionfRotateAmount = amount2;
         return true;
      } else {
         return false;
      }
   }

   public void renderKothengineScale(DrawContext context, int kothengineScaleValue, int editValue, int releaseRightLimit, int n4, int kothengineValue) {
      MatrixPeekUtilsRender.renderMatrixStack(
         context, kothengineScaleValue, editValue, releaseRightLimit, n4, 6, KothRoundedUtils.getPanelOverlay(new Color(255, 255, 255, 18).getRGB())
      );
      MatrixPeekUtilsRender.renderMatrixStack(
         context,
         kothengineScaleValue + 1,
         editValue + 1,
         releaseRightLimit - 2,
         n4 - 2,
         5,
         KothRoundedUtils.getPanelOverlay(new Color(12, 12, 16, 236).getRGB())
      );
      MinecraftClient instance = MinecraftClient.getInstance();
      if (instance.player != null && !MatrixMatricesScreen.isMatrixMatricesActive()) {
         int max5 = Math.max(20, (int)(n4 * 0.46F));
         int kothengineValue2 = SkinProtect.kothengineValue;
         SkinProtect.kothengineValue = kothengineValue;
         int value = CustomSkin.scaleValue;
         CustomSkin.scaleValue = -2;

         try {
            EntityRenderState kothBuildEntityState = AccessorInventoryScreen.kothBuildEntityState(instance.player);
            Quaternionf rotateZ = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf rotateX = new Quaternionf().rotateX(this.kothengineScaleAmount * (float) (Math.PI / 180.0));
            rotateZ.mul(rotateX);
            if (kothBuildEntityState instanceof LivingEntityRenderState livingEntityRenderState) {
               livingEntityRenderState.bodyYaw = 180.0F + this.bodyYawOffsetDegrees;
               livingEntityRenderState.relativeHeadYaw = 0.0F;
               livingEntityRenderState.pitch = 0.0F;
               if (livingEntityRenderState.baseScale != 0.0F) {
                  livingEntityRenderState.width = livingEntityRenderState.width / livingEntityRenderState.baseScale;
                  livingEntityRenderState.height = livingEntityRenderState.height / livingEntityRenderState.baseScale;
                  livingEntityRenderState.baseScale = 1.0F;
               }
            }

            Vector3f vector3f = new Vector3f(0.0F, kothBuildEntityState.height / 2.0F, 0.0F);
            context.addEntity(
               kothBuildEntityState,
               max5,
               vector3f,
               rotateZ,
               rotateX,
               kothengineScaleValue + 2,
               editValue + 2,
               kothengineScaleValue + releaseRightLimit - 2,
               editValue + n4 - 2
            );
         } catch (Exception var18) {
         } finally {
            SkinProtect.kothengineValue = kothengineValue2;
            CustomSkin.scaleValue = value;
         }
      }
   }

   public void handleAmountFlag(double amount, double amount2) {
      if (this.quaternionfRotateActive) {
         this.bodyYawOffsetDegrees = RotateQuaternionfUtils.getAmount(
            this.bodyYawOffsetDegrees + RotateQuaternionfUtils.getAmount(amount - this.lastAngleDegrees)
         );
         this.kothengineScaleAmount = RotateQuaternionfUtils.getAmountForFloat(
            this.kothengineScaleAmount + RotateQuaternionfUtils.getAmountForDouble(amount2 - this.quaternionfRotateAmount)
         );
         this.lastAngleDegrees = amount;
         this.quaternionfRotateAmount = amount2;
      }
   }

   public QuaternionfRotateKothengine() {
      this.kothengineScaleAmount = 0.0F;
      this.quaternionfRotateActive = false;
   }

   public void updateFlag() {
      this.quaternionfRotateActive = false;
   }
}
