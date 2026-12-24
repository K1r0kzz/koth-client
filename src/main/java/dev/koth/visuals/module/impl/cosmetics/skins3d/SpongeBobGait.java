package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.pose.Pose;

public final class SpongeBobGait implements Gait {
   private static final GaitMath.Gait WALK = new GaitMath.Gait(
      0.6F, 1.0F, 0.08F, 0.35F, 0.35F, 0.5F, 0.12F, 0.22F, 0.5F, 0.45F, 0.0F, 0.05F, 1.3F, 1.6F, 0.07F, 0.0F, 0.0F
   );
   private static final GaitMath.Gait RUN = new GaitMath.Gait(
      0.95F, 1.6F, 0.15F, 0.4F, 0.45F, 0.95F, 0.2F, 0.35F, 0.9F, 0.4F, 0.22F, 0.08F, 1.8F, 2.0F, 0.06F, 0.0F, 0.0F
   );
   private static final GaitMath.Gait SNEAK = new GaitMath.Gait(
      0.6F, 1.35F, 0.4F, 0.2F, 0.6F, 0.1F, 0.95F, 0.12F, 0.95F, 0.1F, 0.22F, 0.02F, 0.9F, 0.8F, 0.04F, 0.0F, 0.0F
   );
   private static final int WAVE = 1;
   private static final int READY = 2;
   private static final float SPONGE_BOTTOM = 7.1F;
   private final Pose go = new Pose();
   private final Pose air = new Pose();

   @Override
   public float cadence(float progress) {
      return GaitMath.mix(1.0F, 1.2F, progress);
   }

   @Override
   public int habits() {
      return 2;
   }

   @Override
   public float habitSeconds(int habit) {
      return habit == 1 ? 2.4F : 2.0F;
   }

   @Override
   public void move(Pose base, Pose pose, GaitState gaitState) {
      stand(base, gaitState);
      if (gaitState.move > 0.0F) {
         this.go.set(pose);
         GaitMath.stride(this.go, gaitState, GaitMath.Gait.mix(WALK, SNEAK, gaitState.crouch), RUN);
         base.lerp(this.go, gaitState.move);
      }

      if (gaitState.air > 0.0F) {
         this.air.set(base);
         jump(this.air, gaitState);
         base.lerp(this.air, gaitState.air);
      }

      float landing = gaitState.landing;
      if (landing > 0.0F) {
         base.rightKnee += 0.9F * landing;
         base.leftKnee += 0.9F * landing;
         base.rightLegX -= 0.4F * landing;
         base.leftLegX -= 0.4F * landing;
      }

      GaitMath.busyArms(base, pose, gaitState);
   }

   private static void stand(Pose pose, GaitState gaitState) {
      float crouch = gaitState.crouch;
      float angle = 0.5F + 0.5F * (float)Math.sin(gaitState.time * 2.0F * Math.PI * 1.3);
      if (gaitState.rightFree) {
         pose.rightArmX = GaitMath.mix(-0.05F, -0.95F, crouch);
         pose.rightArmY = 0.0F;
         pose.rightArmZ = GaitMath.mix(0.2F + 0.04F * angle, 0.12F, crouch);
         pose.rightElbow = GaitMath.mix(0.15F, 1.0F, crouch);
      }

      if (gaitState.leftFree) {
         pose.leftArmX = GaitMath.mix(-0.05F, -0.95F, crouch);
         pose.leftArmY = 0.0F;
         pose.leftArmZ = -GaitMath.mix(0.2F + 0.04F * angle, 0.12F, crouch);
         pose.leftElbow = GaitMath.mix(0.15F, 1.0F, crouch);
      }

      pose.rightKnee = pose.rightKnee + GaitMath.mix(0.08F + 0.16F * angle, 0.7F, crouch);
      pose.leftKnee = pose.leftKnee + GaitMath.mix(0.08F + 0.16F * angle, 0.7F, crouch);
      pose.rightLegX -= 0.35F * crouch;
      pose.leftLegX -= 0.35F * crouch;
      pose.lean += 0.22F * crouch;
      if (gaitState.habit == 1 && gaitState.rightFree) {
         float habitTime = gaitState.habitTime;
         float hold = GaitMath.hold(habitTime, 0.18F, 0.2F);
         float sin = (float)Math.sin(habitTime * Math.PI * 2.0 * 5.0);
         pose.rightArmX = GaitMath.mix(pose.rightArmX, -2.55F, hold);
         pose.rightArmZ = GaitMath.mix(pose.rightArmZ, 0.55F + 0.32F * sin, hold);
         pose.rightElbow = GaitMath.mix(pose.rightElbow, 0.35F + 0.15F * sin, hold);
      } else if (gaitState.habit == 2) {
         float habitTime = gaitState.habitTime;
         float progress = GaitMath.hold(habitTime, 0.15F, 0.2F);
         float sin = (float)Math.sin(habitTime * Math.PI * 2.0 * 4.0);
         if (gaitState.rightFree) {
            pose.rightArmX = GaitMath.mix(pose.rightArmX, -0.55F - 0.35F * sin, progress);
            pose.rightArmZ = GaitMath.mix(pose.rightArmZ, 0.35F, progress);
            pose.rightElbow = GaitMath.mix(pose.rightElbow, 1.7F, progress);
         }

         if (gaitState.leftFree) {
            pose.leftArmX = GaitMath.mix(pose.leftArmX, -0.55F + 0.35F * sin, progress);
            pose.leftArmZ = GaitMath.mix(pose.leftArmZ, -0.35F, progress);
            pose.leftElbow = GaitMath.mix(pose.leftElbow, 1.7F, progress);
         }

         pose.bob = pose.bob + 0.8F * progress * Math.abs(sin);
      }
   }

   private static void jump(Pose air, GaitState gaitState) {
      float rising = gaitState.rising;
      if (gaitState.rightFree) {
         air.rightArmX = -2.7F;
         air.rightArmY = 0.0F;
         air.rightArmZ = 0.6F;
         air.rightElbow = 0.2F;
      }

      if (gaitState.leftFree) {
         air.leftArmX = -2.7F;
         air.leftArmY = 0.0F;
         air.leftArmZ = -0.6F;
         air.leftElbow = 0.2F;
      }

      air.rightLegX = -0.35F * rising;
      air.leftLegX = -0.35F * rising;
      air.rightKnee = 1.3F * rising + 0.2F;
      air.leftKnee = 1.1F * rising + 0.2F;
      air.rightLegZ = 0.08F;
      air.leftLegZ = -0.08F;
   }

   @Override
   public void finish(PoseFrame poseFrame, GaitState gaitState) {
      float ground = (float)Math.pow(Math.abs(Math.cos(gaitState.phase)), 4.0) * gaitState.ground();
      float deltaDeltaGround = 0.04F * ground - 0.02F * (1.0F - ground) * gaitState.ground() + 0.12F * gaitState.landing - 0.04F * gaitState.air * gaitState.rising;
      float finishDeltaDeltaGround = 1.0F - deltaDeltaGround;
      float otherDeltaDeltaGround = 1.0F + deltaDeltaGround * 0.6F;
      poseFrame.yScale[0] = poseFrame.yScale[0] * finishDeltaDeltaGround;
      poseFrame.xScale[0] = poseFrame.xScale[0] * otherDeltaDeltaGround;
      poseFrame.zScale[0] = poseFrame.zScale[0] * otherDeltaDeltaGround;
      poseFrame.y[0] = poseFrame.y[0] + 7.1F * (1.0F - finishDeltaDeltaGround);
   }
}
