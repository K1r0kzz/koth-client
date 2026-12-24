package dev.koth.visuals.player.hand;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

public enum SwingStyle {
   VANILLA,
   SMOOTH,
   CHOP,
   SLASH,
   PUNCH;

   private static final float PI = (float) Math.PI;

   public void item(float progress, float floatValue, SwingStyle.SwingTransform scratch) {
      progress = clamp01(progress);
      switch (this) {
         case VANILLA:
            float vanillaRoot = (float)Math.sqrt(progress);
            float vanillaWave = sin(vanillaRoot * (float) Math.PI);
            scratch.tx = -0.4F * vanillaWave;
            scratch.ty = 0.2F * sin(vanillaRoot * 2.0F * (float) Math.PI);
            scratch.tz = -0.2F * sin(progress * (float) Math.PI);
            scratch.base = 45.0F;
            scratch.yaw = -20.0F * sin(progress * progress * (float) Math.PI);
            scratch.roll = -20.0F * vanillaWave;
            scratch.pitch = -80.0F * vanillaWave;
            break;
         case SMOOTH:
            float smoothEased = easeOut(progress, 2.1F);
            float smoothWave = sin(smoothEased * (float) Math.PI);
            scratch.tx = -0.4F * smoothWave;
            scratch.ty = 0.2F * sin(smoothEased * 2.0F * (float) Math.PI);
            scratch.tz = -0.2F * sin(progress * (float) Math.PI);
            scratch.base = 45.0F;
            scratch.yaw = -20.0F * sin(smoothEased * smoothEased * (float) Math.PI);
            scratch.roll = -20.0F * smoothWave;
            scratch.pitch = -80.0F * smoothWave;
            break;
         case CHOP:
            float chopEased = easeOut(progress, 2.6F);
            float chopWave = sin(chopEased * (float) Math.PI);
            scratch.tx = -0.14F * chopWave;
            scratch.ty = -0.16F * chopWave + 0.07F * sin(chopEased * 2.0F * (float) Math.PI);
            scratch.tz = -0.3F * chopWave;
            scratch.base = 18.0F;
            scratch.yaw = -6.0F * chopWave;
            scratch.roll = -10.0F * chopWave;
            scratch.pitch = -108.0F * chopWave;
            break;
         case SLASH:
            float slashEased = easeOut(progress, 2.3F);
            float slashWave = sin(slashEased * (float) Math.PI);
            scratch.tx = -0.34F * slashWave;
            scratch.ty = 0.07F * sin(slashEased * 2.0F * (float) Math.PI) - 0.03F * slashWave;
            scratch.tz = -0.16F * sin(progress * (float) Math.PI);
            scratch.base = 70.0F;
            scratch.yaw = 8.0F * slashWave;
            scratch.roll = -22.0F * slashWave;
            scratch.pitch = -52.0F * slashWave;
            break;
         case PUNCH:
            float punchEased = easeOut(progress, 3.0F);
            float punchWave = sin(punchEased * (float) Math.PI);
            scratch.tx = -0.1F * punchWave;
            scratch.ty = 0.05F * punchWave;
            scratch.tz = -0.42F * punchWave;
            scratch.base = 0.0F;
            scratch.yaw = 0.0F;
            scratch.roll = -4.0F * punchWave;
            scratch.pitch = -9.0F * punchWave;
      }

      scratch.scale(floatValue);
   }

   public void arm(float progress, float floatValue, SwingStyle.SwingTransform scratch) {
      progress = clamp01(progress);
      scratch.base = 45.0F;
      switch (this) {
         case VANILLA:
            float vanillaRoot = (float)Math.sqrt(progress);
            scratch.tx = -0.3F * sin(vanillaRoot * (float) Math.PI);
            scratch.ty = 0.4F * sin(vanillaRoot * 2.0F * (float) Math.PI);
            scratch.tz = -0.4F * sin(progress * (float) Math.PI);
            scratch.yaw = 70.0F * sin(vanillaRoot * (float) Math.PI);
            scratch.roll = -20.0F * sin(progress * progress * (float) Math.PI);
            scratch.pitch = 0.0F;
            break;
         case SMOOTH:
            float smoothEased = easeOut(progress, 2.1F);
            scratch.tx = -0.3F * sin(smoothEased * (float) Math.PI);
            scratch.ty = 0.4F * sin(smoothEased * 2.0F * (float) Math.PI);
            scratch.tz = -0.4F * sin(progress * (float) Math.PI);
            scratch.yaw = 70.0F * sin(smoothEased * (float) Math.PI);
            scratch.roll = -20.0F * sin(smoothEased * smoothEased * (float) Math.PI);
            scratch.pitch = 0.0F;
            break;
         case CHOP:
            float chopEased = easeOut(progress, 2.6F);
            float chopWave = sin(chopEased * (float) Math.PI);
            scratch.tx = -0.18F * chopWave;
            scratch.ty = 0.18F * sin(chopEased * 2.0F * (float) Math.PI) - 0.12F * chopWave;
            scratch.tz = -0.42F * chopWave;
            scratch.yaw = 34.0F * chopWave;
            scratch.roll = -26.0F * chopWave;
            scratch.pitch = -18.0F * chopWave;
            break;
         case SLASH:
            float slashEased = easeOut(progress, 2.3F);
            float slashWave = sin(slashEased * (float) Math.PI);
            scratch.tx = -0.42F * slashWave;
            scratch.ty = 0.26F * sin(slashEased * 2.0F * (float) Math.PI);
            scratch.tz = -0.3F * sin(progress * (float) Math.PI);
            scratch.yaw = 95.0F * slashWave;
            scratch.roll = -12.0F * slashWave;
            scratch.pitch = 0.0F;
            break;
         case PUNCH:
            float punchEased = easeOut(progress, 3.0F);
            float punchWave = sin(punchEased * (float) Math.PI);
            scratch.tx = -0.22F * punchWave;
            scratch.ty = 0.1F * punchWave;
            scratch.tz = -0.62F * punchWave;
            scratch.yaw = 26.0F * punchWave;
            scratch.roll = -6.0F * punchWave;
            scratch.pitch = 0.0F;
      }

      scratch.scale(floatValue);
   }

   public float restBase(boolean arm) {
      float base;
      if (arm) {
         base = 45.0F;
      } else {
         switch (this) {
            case CHOP:
               base = 18.0F;
               break;
            case SLASH:
               base = 70.0F;
               break;
            case PUNCH:
               base = 0.0F;
               break;
            default:
               base = 45.0F;
         }
      }

      return base;
   }

   static float easeOut(float progress, float exponent) {
      return 1.0F - (float)Math.pow(1.0F - progress, exponent);
   }

   private static float sin(float angle) {
      return (float)Math.sin(angle);
   }

   private static float clamp01(float progress) {
      return progress < 0.0F ? 0.0F : Math.min(progress, 1.0F);
   }

   public static final class SwingTransform {
      public float tx;
      public float ty;
      public float tz;
      public float base;
      public float yaw;
      public float roll;
      public float pitch;

      public SwingStyle.SwingTransform set(SwingStyle.SwingTransform other) {
         this.tx = other.tx;
         this.ty = other.ty;
         this.tz = other.tz;
         this.base = other.base;
         this.yaw = other.yaw;
         this.roll = other.roll;
         this.pitch = other.pitch;
         return this;
      }

      public SwingStyle.SwingTransform rest(float base) {
         this.tx = this.ty = this.tz = this.yaw = this.roll = this.pitch = 0.0F;
         this.base = base;
         return this;
      }

      public SwingStyle.SwingTransform lerp(SwingStyle.SwingTransform other, float blend) {
         this.tx = this.tx + (other.tx - this.tx) * blend;
         this.ty = this.ty + (other.ty - this.ty) * blend;
         this.tz = this.tz + (other.tz - this.tz) * blend;
         this.base = this.base + (other.base - this.base) * blend;
         this.yaw = this.yaw + (other.yaw - this.yaw) * blend;
         this.roll = this.roll + (other.roll - this.roll) * blend;
         this.pitch = this.pitch + (other.pitch - this.pitch) * blend;
         return this;
      }

      SwingStyle.SwingTransform scale(float factor) {
         this.tx *= factor;
         this.ty *= factor;
         this.tz *= factor;
         this.yaw *= factor;
         this.roll *= factor;
         this.pitch *= factor;
         return this;
      }

      public void applyItem(MatrixStack matrices, int side) {
         matrices.translate(side * this.tx, this.ty, this.tz);
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (this.base + this.yaw)));
         matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * this.roll));
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(this.pitch));
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -this.base));
      }

      public void applyArm(MatrixStack matrices, int side) {
         matrices.translate(side * this.tx, this.ty, this.tz);
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * this.base));
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * this.yaw));
         matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * this.roll));
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(this.pitch));
      }
   }
}
