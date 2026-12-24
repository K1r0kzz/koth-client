package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.pose.Pose;

public final class UwuGirlGait implements Gait {
   private static final GaitMath.Gait WALK = new GaitMath.Gait(
      0.55F, 0.75F, 0.06F, 0.3F, 0.08F, 0.35F, 0.05F, 0.17F, 0.3F, 0.2F, 0.0F, 0.06F, 0.45F, 1.0F, 0.035F, 0.7F, 0.02F
   );
   private static final GaitMath.Gait RUN = new GaitMath.Gait(
      0.7F, 1.45F, 0.15F, 0.65F, 0.1F, 0.45F, 0.3F, 0.55F, 1.25F, 0.2F, 0.14F, 0.06F, 0.9F, 1.4F, 0.03F, 0.4F, 0.03F
   );
   private static final GaitMath.Gait SNEAK = new GaitMath.Gait(
      0.4F, 0.9F, 0.9F, 0.25F, 0.1F, 0.15F, 0.5F, 0.05F, 1.0F, 0.1F, 0.25F, 0.03F, 0.3F, 1.0F, 0.02F, 0.3F, 0.0F
   );
   public static final int UWU = 1;
   public static final int TWIRL = 2;
   public static final int SWAY = 3;
   private final Pose go = new Pose();
   private final Pose air = new Pose();

   @Override
   public float cadence(float progress) {
      return GaitMath.mix(1.1F, 1.3F, progress);
   }

   @Override
   public int habits() {
      return 3;
   }

   @Override
   public float habitSeconds(int habit) {
      return habit == 1 ? 1.8F : (habit == 2 ? 3.0F : 3.2F);
   }

   @Override
   public void move(Pose base, Pose pose, GaitState gaitState) {
      stand(base, gaitState);
      if (gaitState.move > 0.0F) {
         this.go.set(pose);
         GaitMath.stride(this.go, gaitState, GaitMath.Gait.mix(WALK, SNEAK, gaitState.crouch), RUN);
         float sin = (float)Math.sin(gaitState.phase);
         float sprint = (1.0F - gaitState.sprint) * (1.0F - gaitState.crouch);
         this.go.rightLegZ -= 0.06F * sprint;
         this.go.leftLegZ += 0.06F * sprint;
         this.go.headZ += 0.05F * sin * sprint;
         base.lerp(this.go, gaitState.move);
      }

      if (gaitState.air > 0.0F) {
         this.air.set(base);
         jump(this.air, gaitState);
         base.lerp(this.air, gaitState.air);
      }

      float landing = gaitState.landing;
      if (landing > 0.0F) {
         base.rightKnee += 0.8F * landing;
         base.leftKnee += 0.8F * landing;
         base.rightLegX -= 0.35F * landing;
         base.leftLegX -= 0.35F * landing;
         base.rightLegZ -= 0.1F * landing;
         base.leftLegZ += 0.1F * landing;
      }

      GaitMath.busyArms(base, pose, gaitState);
   }

   private static void stand(Pose pose, GaitState gaitState) {
      float breath = GaitMath.breath(gaitState, 3.2F);
      float crouch = gaitState.crouch;
      if (gaitState.rightFree) {
         pose.rightArmX = GaitMath.mix(-0.38F, -0.85F, crouch);
         pose.rightArmY = -0.32F;
         pose.rightArmZ = -0.08F;
         pose.rightElbow = GaitMath.mix(0.85F, 1.1F, crouch);
      }

      if (gaitState.leftFree) {
         pose.leftArmX = GaitMath.mix(-0.38F, -0.85F, crouch);
         pose.leftArmY = 0.32F;
         pose.leftArmZ = 0.08F;
         pose.leftElbow = GaitMath.mix(0.85F, 1.1F, crouch);
      }

      pose.hips += 0.55F * (1.0F - crouch);
      pose.leftKnee += 0.28F * (1.0F - crouch);
      pose.leftLegZ -= 0.04F * (1.0F - crouch);
      pose.headZ += 0.06F * (1.0F - crouch) + 0.02F * breath;
      pose.headX += 0.02F * breath;
      pose.rightKnee += 1.3F * crouch;
      pose.leftKnee += 1.3F * crouch;
      pose.rightLegX -= 0.6F * crouch;
      pose.leftLegX -= 0.6F * crouch;
      pose.rightLegZ -= 0.14F * crouch;
      pose.leftLegZ += 0.14F * crouch;
      pose.lean += 0.25F * crouch;
      pose.headX -= 0.25F * crouch;
      float habitTime = gaitState.habitTime;
      if (gaitState.habit == 1) {
         float hold = GaitMath.hold(habitTime, 0.2F, 0.25F);
         float sin = (float)Math.sin(habitTime * Math.PI * 2.0 * 2.0);
         if (gaitState.rightFree) {
            pose.rightArmX = GaitMath.mix(pose.rightArmX, -2.25F, hold);
            pose.rightArmY = GaitMath.mix(pose.rightArmY, -0.6F, hold);
            pose.rightArmZ = GaitMath.mix(pose.rightArmZ, -0.12F, hold);
            pose.rightElbow = GaitMath.mix(pose.rightElbow, 2.15F, hold);
         }

         if (gaitState.leftFree) {
            pose.leftArmX = GaitMath.mix(pose.leftArmX, -2.25F, hold);
            pose.leftArmY = GaitMath.mix(pose.leftArmY, 0.6F, hold);
            pose.leftArmZ = GaitMath.mix(pose.leftArmZ, 0.12F, hold);
            pose.leftElbow = GaitMath.mix(pose.leftElbow, 2.15F, hold);
         }

         pose.headZ += (0.22F + 0.06F * sin) * hold;
         pose.headX += 0.06F * hold;
      } else if (gaitState.habit == 2 && gaitState.rightFree) {
         float progress = GaitMath.hold(habitTime, 0.2F, 0.2F);
         float angle = (float)(habitTime * Math.PI * 2.0 * 3.0);
         pose.rightArmX = GaitMath.mix(pose.rightArmX, -2.15F + 0.08F * (float)Math.sin(angle), progress);
         pose.rightArmY = GaitMath.mix(pose.rightArmY, 0.1F, progress);
         pose.rightArmZ = GaitMath.mix(pose.rightArmZ, 0.42F + 0.06F * (float)Math.cos(angle), progress);
         pose.rightElbow = GaitMath.mix(pose.rightElbow, 1.95F, progress);
         pose.headZ -= 0.15F * progress;
      } else if (gaitState.habit == 3) {
         float hold = GaitMath.hold(habitTime, 0.15F, 0.15F);
         float sin = (float)Math.sin(habitTime * Math.PI * 2.0 * 1.5);
         pose.hips += 0.6F * sin * hold;
         pose.headZ -= 0.12F * sin * hold;
         pose.roll += 0.04F * sin * hold;
      }
   }

   private static void jump(Pose air, GaitState gaitState) {
      float rising = gaitState.rising;
      if (gaitState.rightFree) {
         air.rightArmX = -1.8F;
         air.rightArmY = 0.0F;
         air.rightArmZ = 0.35F;
         air.rightElbow = 0.85F;
      }

      if (gaitState.leftFree) {
         air.leftArmX = -1.8F;
         air.leftArmY = 0.0F;
         air.leftArmZ = -0.35F;
         air.leftElbow = 0.85F;
      }

      air.rightLegX = 0.3F;
      air.leftLegX = 0.2F;
      air.rightKnee = 1.55F * rising + 0.5F;
      air.leftKnee = 1.35F * rising + 0.5F;
      air.rightLegZ = -0.05F;
      air.leftLegZ = 0.05F;
      air.headX -= 0.1F;
   }
}
