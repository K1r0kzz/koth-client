package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.pose.Pose;
import org.joml.Vector3f;

public final class SpiderManGait implements Gait {
   private static final GaitMath.Gait WALK = new GaitMath.Gait(
      0.75F, 0.85F, 0.08F, 0.3F, 0.1F, 0.45F, 0.05F, 0.08F, 0.3F, 0.25F, 0.06F, 0.08F, 0.5F, 1.0F, 0.02F, 0.2F, 0.02F
   );
   private static final GaitMath.Gait RUN = new GaitMath.Gait(
      1.05F, 1.55F, 0.18F, 0.4F, 0.3F, 1.0F, 0.15F, 0.1F, 1.35F, 0.25F, 0.32F, 0.16F, 1.0F, 1.3F, 0.02F, 0.1F, 0.02F
   );
   private static final GaitMath.Gait CREEP = new GaitMath.Gait(
      0.35F, 0.5F, 0.0F, 0.3F, 0.3F, 0.3F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.04F, 0.35F, 1.0F, 0.04F, 0.25F, 0.0F
   );
   private static final int SHOOTER = 1;
   private static final int NECK = 2;
   private static final int LOOK = 3;
   private final Pose go = new Pose();
   private final Pose stance = new Pose();
   private final Pose air = new Pose();
   private static final float PALM = 9.4F;
   private static final Vector3f GROUND = new Vector3f();
   private static final Vector3f OUT = new Vector3f(-1.0F, 0.2F, 0.15F);

   @Override
   public float cadence(float scale) {
      return GaitMath.mix(1.0F, 1.0F, scale);
   }

   @Override
   public int habits() {
      return 3;
   }

   @Override
   public float habitSeconds(int habit) {
      return habit == 1 ? 2.6F : (habit == 2 ? 2.4F : 3.0F);
   }

   @Override
   public void move(Pose pose, Pose base, GaitState gaitState) {
      stand(pose, gaitState);
      if (gaitState.move > 0.0F) {
         this.go.set(base);
         GaitMath.stride(this.go, gaitState, WALK, RUN);
         pose.lerp(this.go, gaitState.move * (1.0F - gaitState.crouch));
      }

      if (gaitState.crouch > 0.0F) {
         this.stance.set(base);
         stance(this.stance, gaitState);
         pose.lerp(this.stance, gaitState.crouch * (1.0F - gaitState.air));
      }

      if (gaitState.air > 0.0F) {
         this.air.set(pose);
         jump(this.air, gaitState);
         pose.lerp(this.air, gaitState.air);
      }

      float landing = gaitState.landing;
      if (landing > 0.0F) {
         pose.rightKnee += 1.4F * landing;
         pose.leftKnee += 1.2F * landing;
         pose.rightLegX -= 0.7F * landing;
         pose.leftLegX -= 0.45F * landing;
         pose.rightLegZ += 0.2F * landing;
         pose.leftLegZ -= 0.2F * landing;
         pose.lean += 0.45F * landing;
         pose.headX -= 0.4F * landing;
         if (gaitState.rightFree) {
            pose.rightArmX = GaitMath.mix(pose.rightArmX, -0.85F, landing);
            pose.rightElbow = GaitMath.mix(pose.rightElbow, 0.15F, landing);
         }

         if (gaitState.leftFree) {
            pose.leftArmX = GaitMath.mix(pose.leftArmX, 0.5F, landing);
            pose.leftArmZ = GaitMath.mix(pose.leftArmZ, -0.7F, landing);
            pose.leftElbow = GaitMath.mix(pose.leftElbow, 0.6F, landing);
         }
      }

      SpiderMaskPose.pose(pose, gaitState);
      GaitMath.busyArms(pose, base, gaitState);
   }

   private static void stand(Pose pose, GaitState gaitState) {
      float breath = GaitMath.breath(gaitState, 3.0F);
      float sway = (float)Math.sin(gaitState.time * 0.9F);
      if (gaitState.rightFree) {
         pose.rightArmX = -0.05F;
         pose.rightArmY = 0.0F;
         pose.rightArmZ = 0.08F + 0.02F * breath;
         pose.rightElbow = 0.18F;
      }

      if (gaitState.leftFree) {
         pose.leftArmX = -0.05F;
         pose.leftArmY = 0.0F;
         pose.leftArmZ = -0.08F - 0.02F * breath;
         pose.leftElbow = 0.18F;
      }

      pose.hips += 0.45F * sway;
      pose.rightKnee = pose.rightKnee + 0.12F * Math.max(0.0F, -sway);
      pose.leftKnee = pose.leftKnee + 0.12F * Math.max(0.0F, sway);
      pose.headX += 0.02F * breath;
      float habitTime = gaitState.habitTime;
      if (gaitState.habit == 1 && gaitState.rightFree) {
         float raise = GaitMath.hold(habitTime, 0.18F, 0.22F);
         float extend = GaitMath.hold((habitTime - 0.55F) / 0.18F, 0.3F, 0.5F);
         pose.rightArmX = GaitMath.mix(pose.rightArmX, -1.15F - 0.45F * extend, raise);
         pose.rightArmY = GaitMath.mix(pose.rightArmY, -0.55F + 0.3F * extend, raise);
         pose.rightArmZ = GaitMath.mix(pose.rightArmZ, 0.05F, raise);
         pose.rightElbow = GaitMath.mix(pose.rightElbow, 1.55F - 1.0F * extend, raise);
         pose.headX += 0.32F * raise * (1.0F - extend);
         pose.headY -= 0.3F * raise * (1.0F - extend);
      } else if (gaitState.habit == 2) {
         float tilt = GaitMath.hold(habitTime, 0.15F, 0.15F);
         float wave = (float)Math.sin(habitTime * Math.PI * 2.0 * 1.5);
         pose.headZ += 0.32F * wave * tilt;
         pose.headX = pose.headX + 0.12F * tilt * (float)Math.cos(habitTime * Math.PI * 2.0 * 1.5);
      } else if (gaitState.habit == 3) {
         pose.headY = pose.headY + 0.65F * (float)Math.sin(habitTime * Math.PI * 2.0) * GaitMath.hold(habitTime, 0.12F, 0.12F);
      }
   }

   private static void stance(Pose stance, GaitState gaitState) {
      float moveAmount = gaitState.move;
      float phase = gaitState.phase;
      float cos = (float)Math.cos(phase);
      float rightLift = Math.max(0.0F, (float)Math.sin(phase + 0.3F));
      float leftLift = Math.max(0.0F, -((float)Math.sin(phase + 0.3F)));
      stance.lean = 0.78F;
      stance.twist = 0.14F;
      stance.headX = stance.headX - 0.78F - 0.18F;
      stance.headY -= 0.14F;
      stance.rightLegX = -1.3F + CREEP.legSwing() * cos * moveAmount - CREEP.lift() * rightLift * moveAmount;
      stance.leftLegX = -1.0F - CREEP.legSwing() * cos * moveAmount - CREEP.lift() * leftLift * moveAmount;
      stance.rightLegZ = 0.7F;
      stance.leftLegZ = -0.7F;
      stance.rightLegY = 0.3F;
      stance.leftLegY = -0.3F;
      stance.rightKnee = 2.25F + CREEP.knee() * rightLift * moveAmount;
      stance.leftKnee = 2.0F + CREEP.knee() * leftLift * moveAmount;
      if (gaitState.rightFree) {
         stance.rightArmX = -1.1F;
         stance.rightArmY = 0.15F;
         stance.rightArmZ = -0.05F;
         stance.rightElbow = 0.2F;
      }

      if (gaitState.leftFree) {
         stance.leftArmX = 0.75F - 0.25F * cos * moveAmount;
         stance.leftArmY = -0.2F;
         stance.leftArmZ = -1.05F;
         stance.leftElbow = 0.95F;
      }

      stance.bob = CREEP.bounce() * Math.abs((float)Math.sin(phase)) * moveAmount;
      stance.roll = CREEP.roll() * (float)Math.sin(phase) * moveAmount;
      stance.hips = CREEP.hips() * (float)Math.sin(phase) * moveAmount;
   }

   @Override
   public void finish(PoseFrame poseFrame, GaitState gaitState) {
      float crouchAmount = gaitState.crouch * (1.0F - gaitState.air) * (gaitState.rightFree && gaitState.mask == 0 ? 1 : 0);
      if (!(crouchAmount <= 0.0F)) {
         float swing = (float)Math.sin(gaitState.phase) * gaitState.move;
         GROUND.set(-1.6F, 24.0F - poseFrame.y[6] - 0.35F, -5.2F - 1.6F * swing);
         ClientBridge.skinArmPoseReach(poseFrame, 2, GROUND, 9.4F, OUT, crouchAmount);
      }
   }

   private static void jump(Pose air, GaitState gaitState) {
      float rising = gaitState.rising;
      float fall = 1.0F - rising;
      boolean rightLead = gaitState.jumpSide > 0.0F;
      if (gaitState.rightFree) {
         air.rightArmX = GaitMath.mix(-1.45F, -0.9F, fall);
         air.rightArmY = 0.0F;
         air.rightArmZ = GaitMath.mix(1.05F, 1.25F, fall);
         air.rightElbow = 0.3F;
      }

      if (gaitState.leftFree) {
         air.leftArmX = GaitMath.mix(-1.45F, -0.9F, fall);
         air.leftArmY = 0.0F;
         air.leftArmZ = -GaitMath.mix(1.05F, 1.25F, fall);
         air.leftElbow = 0.3F;
      }

      float frontLeg = GaitMath.mix(-1.2F, -0.5F, fall);
      float frontKnee = GaitMath.mix(1.6F, 0.9F, fall);
      float backLeg = GaitMath.mix(0.45F, 0.15F, fall);
      float backKnee = GaitMath.mix(0.45F, 0.6F, fall);
      air.rightLegX = rightLead ? frontLeg : backLeg;
      air.rightKnee = rightLead ? frontKnee : backKnee;
      air.leftLegX = rightLead ? backLeg : frontLeg;
      air.leftKnee = rightLead ? backKnee : frontKnee;
      air.lean = 0.12F;
      air.headX -= 0.12F;
   }
}
