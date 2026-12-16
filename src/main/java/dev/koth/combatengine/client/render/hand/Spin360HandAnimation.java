package dev.koth.combatengine.client.render.hand;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;

public class Spin360HandAnimation extends HandAnimation {
   private boolean positiveRotation = false;

   public Spin360HandAnimation() {
      super("Spin360");
   }

   @Override
   public void apply(float swingProgress, MatrixStack matrices, int direction, Arm arm) {
      HandPoseTransform.translate(matrices, arm, 0.0F);
      matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swingProgress * (this.positiveRotation ? 360.0F : -360.0F)));
      if (swingProgress < 0.01F && swingProgress > 0.0F) {
         this.positiveRotation = !this.positiveRotation;
      }
   }
}
