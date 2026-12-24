package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.pose.Pose;

public final class MarioGait implements Gait {
   private static final GaitMath.Gait WALK = new GaitMath.Gait(
      0.65F, 0.9F, 0.1F, 0.3F, 0.15F, 0.55F, 0.1F, 0.12F, 0.45F, 0.4F, 0.05F, 0.08F, 0.55F, 1.0F, 0.03F, 0.2F, 0.02F
   );
   private static final GaitMath.Gait RUN = new GaitMath.Gait(
      1.0F, 1.5F, 0.2F, 0.55F, 0.3F, 1.2F, 0.15F, 0.32F, 1.3F, 0.35F, 0.22F, 0.17F, 1.2F, 1.3F, 0.03F, 0.15F, 0.03F
   );
   private static final GaitMath.Gait SNEAK = new GaitMath.Gait(
      0.5F, 1.1F, 1.0F, 0.2F, 0.2F, 0.25F, 0.4F, 0.2F, 0.8F, 0.1F, 0.3F, 0.05F, 0.4F, 1.0F, 0.02F, 0.1F, 0.0F
   );
   private static final int LOOK = 1;
   private static final int FIST = 2;
   private final Pose go = new Pose();
   private final Pose air = new Pose();

   @Override
   public float cadence(float progress) {
      return GaitMath.mix(1.1F, 1.0F, progress);
   }

   @Override
   public int habits() {
      return 2;
   }

   @Override
   public float habitSeconds(int habit) {
      return habit == 1 ? 3.2F : 1.6F;
   }

   @Override
   public void move(Pose base, Pose pose, GaitState gaitState) {
      stand(base, gaitState);
      if (gaitState.move > 0.0F) {
         this.go.set(pose);
         GaitMath.stride(this.go, gaitState, GaitMath.Gait.mix(WALK, SNEAK, gaitState.crouch), RUN);
         float cos = (float)Math.cos(gaitState.phase);
         float sprint = gaitState.sprint * (1.0F - gaitState.crouch);
         if (gaitState.rightFree) {
            this.go.rightArmY = this.go.rightArmY - 0.38F * sprint * Math.max(0.0F, cos);
            this.go.rightArmZ = this.go.rightArmZ + 0.25F * sprint * Math.max(0.0F, -cos);
         }

         if (gaitState.leftFree) {
            this.go.leftArmY = this.go.leftArmY + 0.38F * sprint * Math.max(0.0F, -cos);
            this.go.leftArmZ = this.go.leftArmZ - 0.25F * sprint * Math.max(0.0F, cos);
         }

         base.lerp(this.go, gaitState.move);
      }

      if (gaitState.air > 0.0F) {
         this.air.set(base);
         jump(this.air, gaitState);
         base.lerp(this.air, gaitState.air);
      }

      float landing = gaitState.landing;
      if (landing > 0.0F) {
         base.rightKnee += 1.0F * landing;
         base.leftKnee += 1.0F * landing;
         base.rightLegX -= 0.45F * landing;
         base.leftLegX -= 0.45F * landing;
         base.lean += 0.25F * landing;
         base.headX -= 0.2F * landing;
      }

      GaitMath.busyArms(base, pose, gaitState);
   }

   private static void stand(Pose pose, GaitState gaitState) {
      float crouch = gaitState.crouch;
      float breath = GaitMath.breath(gaitState, 2.8F);
      if (gaitState.rightFree) {
         pose.rightArmX = GaitMath.mix(-0.06F, -0.75F, crouch);
         pose.rightArmY = 0.0F;
         pose.rightArmZ = GaitMath.mix(0.1F + 0.02F * breath, 0.25F, crouch);
         pose.rightElbow = GaitMath.mix(0.2F, 0.6F, crouch);
      }

      if (gaitState.leftFree) {
         pose.leftArmX = GaitMath.mix(-0.06F, -0.75F, crouch);
         pose.leftArmY = 0.0F;
         pose.leftArmZ = -GaitMath.mix(0.1F + 0.02F * breath, 0.25F, crouch);
         pose.leftElbow = GaitMath.mix(0.2F, 0.6F, crouch);
      }

      pose.rightKnee = pose.rightKnee + GaitMath.mix(0.06F, 1.9F, crouch);
      pose.leftKnee = pose.leftKnee + GaitMath.mix(0.06F, 1.9F, crouch);
      pose.rightLegX -= 0.95F * crouch;
      pose.leftLegX -= 0.95F * crouch;
      pose.rightLegZ += 0.12F * crouch;
      pose.leftLegZ -= 0.12F * crouch;
      pose.lean += 0.35F * crouch;
      pose.headX -= 0.35F * crouch;
      pose.bob += 0.15F * breath;
      if (gaitState.habit == 1) {
         float habitTime = gaitState.habitTime;
         float angle = (float)Math.sin(habitTime * Math.PI * 2.0) * GaitMath.hold(habitTime, 0.12F, 0.12F);
         pose.headY += 0.6F * angle;
      } else if (gaitState.habit == 2 && gaitState.rightFree) {
         float habitTime = gaitState.habitTime;
         float hold = GaitMath.hold(habitTime, 0.22F, 0.35F);
         pose.rightArmX = GaitMath.mix(pose.rightArmX, -2.95F, hold);
         pose.rightArmZ = GaitMath.mix(pose.rightArmZ, 0.15F, hold);
         pose.rightElbow = GaitMath.mix(pose.rightElbow, 0.15F, hold);
         if (gaitState.leftFree) {
            pose.leftArmZ = GaitMath.mix(pose.leftArmZ, -0.35F, hold);
         }

         pose.bob = pose.bob + 1.2F * (float)Math.sin(Math.PI * GaitMath.clamp01((habitTime - 0.15F) / 0.4F));
         pose.headX -= 0.15F * hold;
      }
   }

   private static void jump(Pose air, GaitState gaitState) {
      float rising = gaitState.rising;
      float progress = 1.0F - rising;
      boolean positiveJumpSide = gaitState.jumpSide > 0.0F;
      float rightArmX = GaitMath.mix(-3.0F, -1.5F, progress);
      float rightArmZ = GaitMath.mix(0.12F, 0.9F, progress);
      float rightElbow = GaitMath.mix(0.12F, 0.4F, progress);
      float leftArmX = GaitMath.mix(0.35F, -0.6F, progress);
      float leftArmZ = GaitMath.mix(0.35F, 0.9F, progress);
      if (positiveJumpSide ? gaitState.rightFree : gaitState.leftFree) {
         if (positiveJumpSide) {
            air.rightArmX = rightArmX;
            air.rightArmY = 0.0F;
            air.rightArmZ = rightArmZ;
            air.rightElbow = rightElbow;
         } else {
            air.leftArmX = rightArmX;
            air.leftArmY = 0.0F;
            air.leftArmZ = -rightArmZ;
            air.leftElbow = rightElbow;
         }
      }

      if (positiveJumpSide ? gaitState.leftFree : gaitState.rightFree) {
         if (positiveJumpSide) {
            air.leftArmX = leftArmX;
            air.leftArmY = 0.0F;
            air.leftArmZ = -leftArmZ;
            air.leftElbow = 0.3F;
         } else {
            air.rightArmX = leftArmX;
            air.rightArmY = 0.0F;
            air.rightArmZ = leftArmZ;
            air.rightElbow = 0.3F;
         }
      }

      float rightLegX = GaitMath.mix(-1.1F, -0.2F, progress);
      float rightKnee = GaitMath.mix(1.45F, 0.35F, progress);
      float leftLegX = GaitMath.mix(0.25F, 0.05F, progress);
      float leftKnee = GaitMath.mix(0.25F, 0.3F, progress);
      air.rightLegX = positiveJumpSide ? rightLegX : leftLegX;
      air.rightKnee = positiveJumpSide ? rightKnee : leftKnee;
      air.leftLegX = positiveJumpSide ? leftLegX : rightLegX;
      air.leftKnee = positiveJumpSide ? leftKnee : rightKnee;
      air.lean = 0.05F * rising;
      air.headX -= 0.1F * rising;
   }
}
