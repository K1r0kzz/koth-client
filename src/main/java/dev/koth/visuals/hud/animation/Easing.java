package dev.koth.visuals.hud.animation;

@FunctionalInterface
public interface Easing {
   Easing LINEAR = amount -> amount;
   Easing SMOOTHSTEP = amount -> amount * amount * (3.0F - 2.0F * amount);
   Easing QUAD_OUT = amount -> 1.0F - (1.0F - amount) * (1.0F - amount);
   Easing CUBIC_OUT = amount -> 1.0F - cube(1.0F - amount);
   Easing CUBIC_IN_OUT = amount -> amount < 0.5F ? 4.0F * amount * amount * amount : 1.0F - cube(-2.0F * amount + 2.0F) / 2.0F;
   Easing QUINT_OUT = amount -> 1.0F - (float)Math.pow(1.0F - amount, 5.0);
   Easing EXPO_OUT = amount -> amount >= 1.0F ? 1.0F : 1.0F - (float)Math.pow(2.0, -10.0F * amount);
   Easing EXPO_IN_OUT = amount -> amount <= 0.0F
      ? 0.0F
      : (amount >= 1.0F ? 1.0F : (amount < 0.5F ? (float)Math.pow(2.0, 20.0F * amount - 10.0F) / 2.0F : (2.0F - (float)Math.pow(2.0, -20.0F * amount + 10.0F)) / 2.0F));
   Easing SINE_IN_OUT = amount -> (float)(-(Math.cos(Math.PI * amount) - 1.0) / 2.0);
   Easing BACK_OUT = amount -> {
      float overshoot = 1.70158F;
      float overshootPlusOne = overshoot + 1.0F;
      return 1.0F + overshootPlusOne * cube(amount - 1.0F) + overshoot * (amount - 1.0F) * (amount - 1.0F);
   };
   Easing ELASTIC_OUT = amount -> amount <= 0.0F
      ? 0.0F
      : (amount >= 1.0F ? 1.0F : (float)(Math.pow(2.0, -10.0F * amount) * Math.sin((amount * 10.0F - 0.75) * (Math.PI * 2.0 / 3.0)) + 1.0));
   Easing EMPHASIZED = bezier(0.05F, 0.7F, 0.1F, 1.0F);
   Easing STANDARD = bezier(0.2F, 0.0F, 0.0F, 1.0F);
   Easing ACCELERATE = bezier(0.3F, 0.0F, 0.8F, 0.15F);

   float apply(float progress);

   static float clamp01(float progress) {
      return progress < 0.0F ? 0.0F : Math.min(progress, 1.0F);
   }

   private static float cube(float cube) {
      return cube * cube * cube;
   }

   static Easing bezier(float startX, float startY, float endX, float endY) {
      return amount -> {
         if (amount <= 0.0F) {
            return 0.0F;
         } else if (amount >= 1.0F) {
            return 1.0F;
         } else {
            float totalError = amount;

            for (int i = 0; i < 8; i++) {
               float error = bezierPoint(totalError, startX, endX) - amount;
               if (Math.abs(error) < 1.0E-5F) {
                  return bezierPoint(totalError, startY, endY);
               }

               float slope = bezierSlope(totalError, startX, endX);
               if (Math.abs(slope) < 1.0E-6F) {
                  break;
               }

               totalError -= error / slope;
            }

            float low = 0.0F;
            float high = 1.0F;
            totalError = amount;

            for (int j = 0; j < 24; j++) {
               float x = bezierPoint(totalError, startX, endX);
               if (Math.abs(x - amount) < 1.0E-5F) {
                  break;
               }

               if (x < amount) {
                  low = totalError;
               } else {
                  high = totalError;
               }

               totalError = (low + high) * 0.5F;
            }

            return bezierPoint(totalError, startY, endY);
         }
      };
   }

   private static float bezierPoint(float totalError, float startX, float startY) {
      float bezierPointTotalError = 1.0F - totalError;
      return 3.0F * bezierPointTotalError * bezierPointTotalError * totalError * startX + 3.0F * bezierPointTotalError * totalError * totalError * startY + totalError * totalError * totalError;
   }

   private static float bezierSlope(float totalError, float startX, float startY) {
      float bezierSlopeTotalError = 1.0F - totalError;
      return 3.0F * bezierSlopeTotalError * bezierSlopeTotalError * startX + 6.0F * bezierSlopeTotalError * totalError * (startY - startX) + 3.0F * totalError * totalError * (1.0F - startY);
   }
}
