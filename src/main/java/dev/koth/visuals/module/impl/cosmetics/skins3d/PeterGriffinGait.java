package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.pose.Pose;

public final class PeterGriffinGait implements Gait {
   private static final GaitMath.Gait WALK = new GaitMath.Gait(
      0.42F, 0.5F, 0.05F, 0.3F, 0.1F, 0.22F, 0.24F, 0.16F, 0.5F, 0.2F, -0.03F, 0.07F, 0.35F, 1.0F, 0.05F, 0.4F, 0.025F
   );
   private static final GaitMath.Gait RUN = new GaitMath.Gait(
      0.8F, 1.1F, 0.15F, 0.35F, 0.25F, 0.85F, 0.1F, 0.12F, 1.35F, 0.15F, 0.2F, 0.14F, 1.0F, 1.4F, 0.04F, 0.3F, 0.04F
   );
   private static final GaitMath.Gait SNEAK = new GaitMath.Gait(
      0.55F, 1.25F, 0.35F, 0.2F, 0.45F, 0.1F, 0.8F, 0.06F, 1.05F, 0.1F, 0.42F, 0.04F, 0.6F, 0.8F, 0.03F, 0.2F, 0.02F
   );
   private static final int LOOK = 1;
   private static final int RUB = 2;
   private final Pose go = new Pose();
   private final Pose air = new Pose();

   @Override
   public float cadence(float progress) {
      return GaitMath.mix(1.15F, 1.05F, progress);
   }

   @Override
   public int habits() {
      return 2;
   }

   @Override
   public float habitSeconds(int habit) {
      return habit == 2 ? 2.6F : 3.4F;
   }

   @Override
   public void move(Pose base, Pose pose, GaitState gaitState) {
      float crouch = gaitState.crouch;
      stand(base, gaitState);
      if (gaitState.move > 0.0F) {
         this.go.set(pose);
         GaitMath.stride(this.go, gaitState, GaitMath.Gait.mix(WALK, SNEAK, crouch), RUN);
         base.lerp(this.go, gaitState.move);
      }

      if (gaitState.air > 0.0F) {
         this.air.set(base);
         jump(this.air, gaitState);
         base.lerp(this.air, gaitState.air);
      }

      land(base, gaitState);
      GaitMath.busyArms(base, pose, gaitState);
   }

   private static void stand(Pose pose, GaitState gaitState) {
      float breath = GaitMath.breath(gaitState, 3.4F);
      float crouch = gaitState.crouch;
      if (gaitState.rightFree) {
         pose.rightArmX = GaitMath.mix(-0.12F, -0.75F, crouch);
         pose.rightArmY = 0.0F;
         pose.rightArmZ = GaitMath.mix(0.13F + 0.025F * breath, 0.05F, crouch);
         pose.rightElbow = GaitMath.mix(0.25F, 1.05F, crouch);
      }

      if (gaitState.leftFree) {
         pose.leftArmX = GaitMath.mix(-0.12F, -0.75F, crouch);
         pose.leftArmY = 0.0F;
         pose.leftArmZ = -GaitMath.mix(0.13F + 0.025F * breath, 0.05F, crouch);
         pose.leftElbow = GaitMath.mix(0.25F, 1.05F, crouch);
      }

      pose.lean += 0.42F * crouch;
      pose.headX -= 0.42F * crouch;
      pose.rightKnee += 0.45F * crouch;
      pose.leftKnee += 0.45F * crouch;
      pose.headX += 0.02F * breath;
      if (gaitState.habit == 1) {
         float habitTime = gaitState.habitTime;
         float angle = (float)Math.sin(habitTime * Math.PI * 2.0) * GaitMath.hold(habitTime, 0.15F, 0.15F);
         pose.headY += 0.55F * angle;
         pose.headX = pose.headX - 0.06F * Math.abs(angle);
      } else if (gaitState.habit == 2 && gaitState.rightFree) {
         float habitTime = gaitState.habitTime;
         float hold = GaitMath.hold(habitTime, 0.2F, 0.2F);
         float angle = (float)(habitTime * Math.PI * 2.0 * 3.0);
         pose.rightArmX = GaitMath.mix(pose.rightArmX, -0.62F + 0.1F * (float)Math.sin(angle), hold);
         pose.rightArmY = GaitMath.mix(pose.rightArmY, 0.35F, hold);
         pose.rightArmZ = GaitMath.mix(pose.rightArmZ, -0.05F + 0.08F * (float)Math.cos(angle), hold);
         pose.rightElbow = GaitMath.mix(pose.rightElbow, 1.05F, hold);
         pose.headX += 0.12F * hold;
      }
   }

   private static void jump(Pose air, GaitState gaitState) {
      float rising = gaitState.rising;
      float sin = (float)Math.sin(gaitState.time * 16.0F) * 0.14F;
      if (gaitState.rightFree) {
         air.rightArmX = -2.2F - 0.35F * (1.0F - rising) + sin;
         air.rightArmY = 0.0F;
         air.rightArmZ = 0.55F;
         air.rightElbow = 0.35F;
      }

      if (gaitState.leftFree) {
         air.leftArmX = -2.2F - 0.35F * (1.0F - rising) - sin;
         air.leftArmY = 0.0F;
         air.leftArmZ = -0.55F;
         air.leftElbow = 0.35F;
      }

      float jumpSide = gaitState.jumpSide;
      air.rightLegX = jumpSide > 0.0F ? -0.45F * rising : 0.15F;
      air.leftLegX = jumpSide > 0.0F ? 0.15F : -0.45F * rising;
      air.rightKnee = jumpSide > 0.0F ? 0.8F * rising + 0.2F : 0.3F;
      air.leftKnee = jumpSide > 0.0F ? 0.3F : 0.8F * rising + 0.2F;
      air.lean = -0.08F;
      air.headX += 0.08F;
   }

   private static void land(Pose pose, GaitState gaitState) {
      float landing = gaitState.landing;
      if (!(landing <= 0.0F)) {
         pose.rightKnee += 0.55F * landing;
         pose.leftKnee += 0.55F * landing;
         pose.rightLegX -= 0.25F * landing;
         pose.leftLegX -= 0.25F * landing;
         pose.lean += 0.12F * landing;
         pose.headX -= 0.1F * landing;
         if (pose.rightArmZ < 0.5F) {
            pose.rightArmZ += 0.25F * landing;
         }

         if (pose.leftArmZ > -0.5F) {
            pose.leftArmZ -= 0.25F * landing;
         }
      }
   }

   @Override
   public void finish(PoseFrame poseFrame, GaitState gaitState) {
      float breath = GaitMath.breath(gaitState, 3.4F) * gaitState.idle();
      float sin = (float)Math.sin(2.0F * gaitState.phase - 0.6F) * gaitState.ground() * GaitMath.mix(0.012F, 0.03F, gaitState.sprint);
      poseFrame.xScale[1] = poseFrame.xScale[1] * (1.0F + 0.012F * breath + sin);
      poseFrame.zScale[1] = poseFrame.zScale[1] * (1.0F + 0.02F * breath + sin);
   }
}
