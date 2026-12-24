package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.pose.Pose;

public final class PikachuGait implements Gait {
   private static final GaitMath.Gait WALK = new GaitMath.Gait(
      0.5F, 0.0F, 0.0F, 0.0F, 0.15F, 0.22F, 0.55F, 0.12F, 0.0F, 0.0F, 0.1F, 0.06F, 0.6F, 1.2F, 0.09F, 0.25F, 0.04F
   );
   private static final float BOUND_LEAN = 1.0F;
   private static final int TILT = 1;
   private static final int LOOK = 2;
   private static final int CHEER = 3;
   private final Pose go = new Pose();
   private final Pose bound = new Pose();
   private final Pose air = new Pose();

   @Override
   public float cadence(float progress) {
      return GaitMath.mix(1.7F, 1.25F, progress);
   }

   @Override
   public int habits() {
      return 3;
   }

   @Override
   public float habitSeconds(int habit) {
      return habit == 3 ? 1.4F : (habit == 2 ? 3.0F : 2.6F);
   }

   @Override
   public void move(Pose base, Pose pose, GaitState gaitState) {
      stand(base, gaitState);
      if (gaitState.move > 0.0F) {
         this.go.set(pose);
         GaitMath.stride(this.go, gaitState, WALK, WALK);
         crouch(this.go, gaitState);
         if (gaitState.sprint > 0.0F) {
            this.bound.set(pose);
            bound(this.bound, gaitState);
            this.go.lerp(this.bound, gaitState.sprint * (1.0F - gaitState.crouch));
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
         base.rightLegZ += 0.3F * landing;
         base.leftLegZ -= 0.3F * landing;
         base.lean += 0.2F * landing;
         base.headX -= 0.2F * landing;
      }

      GaitMath.busyArms(base, pose, gaitState);
   }

   private static void stand(Pose pose, GaitState gaitState) {
      float breath = GaitMath.breath(gaitState, 2.2F);
      if (gaitState.rightFree) {
         pose.rightArmX = -0.45F - 0.04F * breath;
         pose.rightArmY = 0.0F;
         pose.rightArmZ = 0.05F;
         pose.rightElbow = 0.0F;
      }

      if (gaitState.leftFree) {
         pose.leftArmX = -0.45F - 0.04F * breath;
         pose.leftArmY = 0.0F;
         pose.leftArmZ = -0.05F;
         pose.leftElbow = 0.0F;
      }

      pose.headX += 0.03F * breath;
      crouch(pose, gaitState);
      if (gaitState.habit == 1) {
         float habitTime = gaitState.habitTime;
         float hold = GaitMath.hold(habitTime, 0.25F, 0.25F);
         pose.headZ += 0.38F * hold;
         pose.headX -= 0.06F * hold;
      } else if (gaitState.habit == 2) {
         float habitTime = gaitState.habitTime;
         pose.headY = pose.headY + 0.65F * (float)Math.sin(habitTime * Math.PI * 2.0) * GaitMath.hold(habitTime, 0.12F, 0.12F);
      } else if (gaitState.habit == 3) {
         float habitTime = gaitState.habitTime;
         float hold = GaitMath.hold(habitTime, 0.18F, 0.3F);
         if (gaitState.rightFree) {
            pose.rightArmX = GaitMath.mix(pose.rightArmX, -2.6F, hold);
            pose.rightArmZ = GaitMath.mix(pose.rightArmZ, 0.45F, hold);
         }

         if (gaitState.leftFree) {
            pose.leftArmX = GaitMath.mix(pose.leftArmX, -2.6F, hold);
            pose.leftArmZ = GaitMath.mix(pose.leftArmZ, -0.45F, hold);
         }

         pose.bob = pose.bob + 2.2F * (float)Math.sin(Math.PI * GaitMath.clamp01((habitTime - 0.12F) / 0.38F));
         pose.headX -= 0.2F * hold;
      }
   }

   private static void crouch(Pose go, GaitState gaitState) {
      float crouch = gaitState.crouch;
      if (!(crouch <= 0.0F)) {
         go.lean += 0.5F * crouch;
         go.headX -= 0.45F * crouch;
         if (gaitState.rightFree) {
            go.rightArmX = GaitMath.mix(go.rightArmX, -0.55F, crouch);
         }

         if (gaitState.leftFree) {
            go.leftArmX = GaitMath.mix(go.leftArmX, -0.55F, crouch);
         }

         go.rightLegZ += 0.45F * crouch;
         go.leftLegZ -= 0.45F * crouch;
      }
   }

   private static void bound(Pose bound, GaitState gaitState) {
      float phase = gaitState.phase;
      float lean = 1.0F + 0.14F * (float)Math.sin(phase + 1.2F);
      bound.lean = lean;
      bound.twist = 0.0F;
      bound.headX = bound.headX - lean * 0.85F - 0.12F;
      bound.headY *= 0.5F;
      if (gaitState.rightFree) {
         bound.rightArmX = -lean + 0.85F * (float)Math.sin(phase);
         bound.rightArmY = 0.0F;
         bound.rightArmZ = 0.12F;
         bound.rightElbow = 0.0F;
      }

      if (gaitState.leftFree) {
         bound.leftArmX = -lean + 0.85F * (float)Math.sin(phase - 0.35F);
         bound.leftArmY = 0.0F;
         bound.leftArmZ = -0.12F;
         bound.leftElbow = 0.0F;
      }

      bound.rightLegX = -0.1F + 0.9F * (float)Math.sin(phase + 2.6F);
      bound.leftLegX = -0.1F + 0.9F * (float)Math.sin(phase + 2.25F);
      bound.rightLegZ = 0.05F;
      bound.leftLegZ = -0.05F;
      bound.rightKnee = bound.leftKnee = 0.0F;
      bound.bob = 1.6F * Math.max(0.0F, (float)Math.sin(phase + 0.4F));
      bound.roll = 0.0F;
      bound.hips = 0.0F;
   }

   private static void jump(Pose air, GaitState gaitState) {
      float sprint = gaitState.sprint * (1.0F - gaitState.crouch);
      float rising = gaitState.rising;
      float rightArmX = GaitMath.mix(-2.4F, -2.0F, sprint);
      float rightArmZ = GaitMath.mix(0.45F, 0.12F, sprint);
      if (gaitState.rightFree) {
         air.rightArmX = rightArmX;
         air.rightArmY = 0.0F;
         air.rightArmZ = rightArmZ;
      }

      if (gaitState.leftFree) {
         air.leftArmX = rightArmX;
         air.leftArmY = 0.0F;
         air.leftArmZ = -rightArmZ;
      }

      float rightLegX = GaitMath.mix(-0.7F * rising, 1.0F, sprint);
      air.rightLegX = rightLegX;
      air.leftLegX = rightLegX;
      air.lean = GaitMath.mix(0.05F, 0.85F, sprint);
      air.headX = air.headX - air.lean * 0.85F;
      air.bob = 0.0F;
   }
}
