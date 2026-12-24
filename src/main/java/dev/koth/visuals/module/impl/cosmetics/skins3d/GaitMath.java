package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.pose.Pose;

public final class GaitMath {
   private GaitMath() {
   }

   public static void stride(Pose go, GaitState gaitState, GaitMath.Gait gait, GaitMath.Gait strideGait) {
      float sprint = gaitState.sprint;
      float phase = gaitState.phase;
      float cos = (float)Math.cos(phase);
      float sin = (float)Math.sin(phase);
      float mix = mix(gait.kneeLead(), strideGait.kneeLead(), sprint);
      float strideSin = Math.max(0.0F, (float)Math.sin(phase + mix));
      float otherSin = Math.max(0.0F, -((float)Math.sin(phase + mix)));
      float strideMix = mix(gait.legSwing(), strideGait.legSwing(), sprint);
      float otherMix = mix(gait.lift(), strideGait.lift(), sprint);
      go.rightLegX = strideMix * cos - otherMix * strideSin * strideSin;
      go.leftLegX = -strideMix * cos - otherMix * otherSin * otherSin;
      float nextMix = mix(gait.knee(), strideGait.knee(), sprint);
      float localMix = mix(gait.kneeRest(), strideGait.kneeRest(), sprint);
      go.rightKnee = localMix + nextMix * strideSin;
      go.leftKnee = localMix + nextMix * otherSin;
      float secondMix = mix(gait.armSwing(), strideGait.armSwing(), sprint);
      float thirdMix = mix(gait.armForward(), strideGait.armForward(), sprint);
      float rightArmZ = mix(gait.armOut(), strideGait.armOut(), sprint);
      float fourthMix = mix(gait.elbow(), strideGait.elbow(), sprint);
      float fifthMix = mix(gait.pump(), strideGait.pump(), sprint);
      if (gaitState.rightFree) {
         go.rightArmX = -thirdMix - secondMix * cos;
         go.rightArmY = 0.0F;
         go.rightArmZ = rightArmZ;
         go.rightElbow = fourthMix + fifthMix * Math.max(0.0F, cos);
      }

      if (gaitState.leftFree) {
         go.leftArmX = -thirdMix + secondMix * cos;
         go.leftArmY = 0.0F;
         go.leftArmZ = -rightArmZ;
         go.leftElbow = fourthMix + fifthMix * Math.max(0.0F, -cos);
      }

      float sixthMix = mix(gait.lean(), strideGait.lean(), sprint);
      float seventhMix = -mix(gait.twist(), strideGait.twist(), sprint) * cos;
      go.lean += sixthMix;
      go.twist += seventhMix;
      float eighthMix = mix(gait.snap(), strideGait.snap(), sprint);
      go.bob = go.bob + mix(gait.bounce(), strideGait.bounce(), sprint) * (float)Math.pow(Math.abs(sin), 1.0F / Math.max(0.2F, eighthMix));
      go.roll = go.roll + mix(gait.roll(), strideGait.roll(), sprint) * sin;
      go.hips = go.hips + mix(gait.hips(), strideGait.hips(), sprint) * sin;
      go.headX -= sixthMix;
      go.headY -= seventhMix;
      go.headX = go.headX + mix(gait.nod(), strideGait.nod(), sprint) * (float)Math.cos(2.0F * phase);
   }

   public static void busyArms(Pose pose, Pose base, GaitState gaitState) {
      if (!gaitState.rightFree) {
         pose.rightArmX = base.rightArmX;
         pose.rightArmY = base.rightArmY;
         pose.rightArmZ = base.rightArmZ;
         pose.rightElbow = 0.0F;
      }

      if (!gaitState.leftFree) {
         pose.leftArmX = base.leftArmX;
         pose.leftArmY = base.leftArmY;
         pose.leftArmZ = base.leftArmZ;
         pose.leftElbow = 0.0F;
      }
   }

   public static float breath(GaitState gaitState, float period) {
      return (float)Math.sin(gaitState.time * 2.0F * Math.PI / period);
   }

   public static float mix(float from, float to, float progress) {
      return from + (to - from) * progress;
   }

   public static float clamp01(float progress) {
      return Math.max(0.0F, Math.min(1.0F, progress));
   }

   public static float smooth(float progress) {
      progress = clamp01(progress);
      return progress * progress * (3.0F - 2.0F * progress);
   }

   public static float easeOut(float segment) {
      segment = clamp01(segment);
      return 1.0F - (1.0F - segment) * (1.0F - segment) * (1.0F - segment);
   }

   public static float easeIn(float progress) {
      progress = clamp01(progress);
      return progress * progress * progress;
   }

   public static float easeInOut(float progress) {
      progress = clamp01(progress);
      return progress < 0.5F ? 4.0F * progress * progress * progress : 1.0F - (float)Math.pow(-2.0F * progress + 2.0F, 3.0) / 2.0F;
   }

   public static float hold(float habitTime, float rise, float fall) {
      if (habitTime <= 0.0F || habitTime >= 1.0F) {
         return 0.0F;
      } else if (habitTime < rise) {
         return easeInOut(habitTime / rise);
      } else {
         return habitTime > 1.0F - fall ? easeInOut((1.0F - habitTime) / fall) : 1.0F;
      }
   }

   public static float spring(float maskTime) {
      maskTime = clamp01(maskTime);
      return 1.0F - (float)(Math.cos(maskTime * Math.PI * 2.5) * Math.exp(-5.0F * maskTime));
   }

   public record Gait(
      float legSwing,
      float knee,
      float kneeRest,
      float kneeLead,
      float lift,
      float armSwing,
      float armForward,
      float armOut,
      float elbow,
      float pump,
      float lean,
      float twist,
      float bounce,
      float snap,
      float roll,
      float hips,
      float nod
   ) {
      public static GaitMath.Gait mix(GaitMath.Gait gait, GaitMath.Gait mixGait, float crouch) {
         if (crouch <= 0.0F) {
            return gait;
         } else {
            return crouch >= 1.0F
               ? mixGait
               : new GaitMath.Gait(
                  GaitMath.mix(gait.legSwing, mixGait.legSwing, crouch),
                  GaitMath.mix(gait.knee, mixGait.knee, crouch),
                  GaitMath.mix(gait.kneeRest, mixGait.kneeRest, crouch),
                  GaitMath.mix(gait.kneeLead, mixGait.kneeLead, crouch),
                  GaitMath.mix(gait.lift, mixGait.lift, crouch),
                  GaitMath.mix(gait.armSwing, mixGait.armSwing, crouch),
                  GaitMath.mix(gait.armForward, mixGait.armForward, crouch),
                  GaitMath.mix(gait.armOut, mixGait.armOut, crouch),
                  GaitMath.mix(gait.elbow, mixGait.elbow, crouch),
                  GaitMath.mix(gait.pump, mixGait.pump, crouch),
                  GaitMath.mix(gait.lean, mixGait.lean, crouch),
                  GaitMath.mix(gait.twist, mixGait.twist, crouch),
                  GaitMath.mix(gait.bounce, mixGait.bounce, crouch),
                  GaitMath.mix(gait.snap, mixGait.snap, crouch),
                  GaitMath.mix(gait.roll, mixGait.roll, crouch),
                  GaitMath.mix(gait.hips, mixGait.hips, crouch),
                  GaitMath.mix(gait.nod, mixGait.nod, crouch)
               );
         }
      }
   }
}
