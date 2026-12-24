package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.pose.Pose;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SpiderMaskPose {
   public static final int NONE = 0;
   public static final int OFF = 1;
   public static final int ON = 2;
   public static final float GRIP = 0.3F;
   public static final float FREE = 0.95F;
   public static final float RELEASE = 1.85F;
   public static final float OFF_END = 2.3F;
   public static final float THWIP = 0.3F;
   public static final float CATCH = 0.6F;
   public static final float LIFTED = 0.95F;
   public static final float SEATED = 1.35F;
   public static final float ON_END = 1.95F;
   private static final float PULL = 0.42F;
   private static final float PALM = 9.4F;
   private static final Vector3f GRIP_POINT = new Vector3f(-0.6F, -7.7F, 1.2F);
   private static final float SHELL_DROP = 1.0F;
   private static final Vector3f RIGHT_EDGE = new Vector3f(-3.0F, -1.8F, -0.2F);
   private static final Vector3f LEFT_EDGE = new Vector3f(3.0F, -1.8F, -0.2F);
   private static final Vector3f RIGHT_JAW = new Vector3f(-2.6F, -1.6F, -1.0F);
   private static final Vector3f LEFT_JAW = new Vector3f(2.6F, -1.6F, -1.0F);
   private static final Vector3f RIGHT_ELBOW = new Vector3f(-1.0F, 0.35F, 0.3F);
   private static final Vector3f LEFT_ELBOW = new Vector3f(1.0F, 0.35F, 0.3F);
   private static final Vector3f PULLED = new Vector3f(-2.4F, -2.6F, -8.6F);
   private static final Vector3f FOLD_GRIP = new Vector3f(0.0F, -0.5F, -3.9F);
   private static final Quaternionf HANG = new Quaternionf().rotationY((float) Math.PI).rotateX((float) (-Math.PI / 2));
   private static final float BUNCH = 0.12F;
   private static final float OPEN = 0.18F;
   private static final Vector3f CAUGHT = new Vector3f(-2.8F, 3.8F, -6.6F);
   private static final Matrix4f HEAD = new Matrix4f();
   private static final Matrix4f M = new Matrix4f();
   private static final Vector3f TARGET = new Vector3f();
   private static final Vector3f REST = new Vector3f();
   private static final Vector3f V = new Vector3f();
   private static final Vector3f W = new Vector3f();
   private static final Vector3f S = new Vector3f();
   private static final Vector3f E = new Vector3f();
   private static final Quaternionf HEAD_TURN = new Quaternionf();
   private static final Quaternionf R = new Quaternionf();
   private static final Quaternionf R2 = new Quaternionf();
   private static final Quaternionf FOREARM = new Quaternionf();

   private SpiderMaskPose() {
   }

   public static boolean bare(int mode, float time) {
      return mode == 1 ? time >= 0.3F : mode == 2 && time < 1.35F;
   }

   public static float length(int mode) {
      return mode == 1 ? 2.3F : (mode == 2 ? 1.95F : 0.0F);
   }

   public static void pose(Pose pose, GaitState gaitState) {
      float maskTime = gaitState.maskTime;
      if (gaitState.mask == 1) {
         float headOffset = 0.5F * GaitMath.easeInOut(maskTime / 0.3F) + 0.14F * GaitMath.smooth((maskTime - 0.42F) / 0.53F);
         float settle = GaitMath.spring((maskTime - 0.95F + 0.05F) / 0.45F);
         pose.headX = GaitMath.mix(pose.headX + headOffset, pose.headX - 0.04F, settle);
         pose.headY = pose.headY - 0.12F * GaitMath.hold(maskTime / 0.95F, 0.3F, 0.2F);
         float shake = GaitMath.clamp01((maskTime - 0.95F - 0.12F) / 0.55F);
         if (shake > 0.0F && shake < 1.0F) {
            pose.headY = pose.headY + 0.34F * (float)Math.sin(shake * Math.PI * 2.0 * 2.5) * (1.0F - shake);
            pose.headZ = pose.headZ + 0.08F * (float)Math.sin(shake * Math.PI * 2.0 * 2.5 + 0.8F) * (1.0F - shake);
         }

         pose.lean = pose.lean + 0.12F * GaitMath.hold(maskTime / 0.95F, 0.35F, 0.15F);
         pose.twist = pose.twist - 0.1F * GaitMath.hold(maskTime / 0.95F, 0.4F, 0.2F);
         pose.twist = pose.twist + 0.16F * GaitMath.hold((maskTime - 1.62F) / 0.5F, 0.4F, 0.6F);
         if (gaitState.rightFree) {
            float rightHold = GaitMath.hold(maskTime / 1.15F, 0.3F, 0.3F);
            pose.rightArmX = GaitMath.mix(pose.rightArmX, -2.6F, rightHold);
            pose.rightArmZ = GaitMath.mix(pose.rightArmZ, -0.2F, rightHold);
            pose.rightElbow = GaitMath.mix(pose.rightElbow, 0.6F, rightHold);
         }

         if (gaitState.leftFree) {
            float leftHold = GaitMath.hold(maskTime / 1.25F, 0.35F, 0.3F);
            pose.leftArmZ = GaitMath.mix(pose.leftArmZ, -0.32F, leftHold);
            pose.leftArmX = GaitMath.mix(pose.leftArmX, -0.3F, leftHold);
            pose.leftElbow = GaitMath.mix(pose.leftElbow, 0.55F, leftHold);
         }
      } else if (gaitState.mask == 2) {
         float turnHold = GaitMath.hold(maskTime / 0.70000005F, 0.35F, 0.25F);
         pose.headY = GaitMath.mix(pose.headY, gaitState.maskYaw, turnHold * 0.8F);
         pose.headX = GaitMath.mix(pose.headX, gaitState.maskPitch, turnHold * 0.7F);
         pose.twist = pose.twist + 0.35F * gaitState.maskYaw * turnHold;
         pose.headX = pose.headX + 0.28F * GaitMath.hold((maskTime - 0.95F + 0.1F) / 0.50000006F, 0.5F, 0.3F);
         pose.headX = pose.headX + 0.12F * GaitMath.hold((maskTime - 1.35F) / 0.45F, 0.3F, 0.6F);
         float armHold = GaitMath.hold((maskTime - 0.6F) / 1.35F, 0.2F, 0.3F);
         if (gaitState.rightFree) {
            pose.rightArmX = GaitMath.mix(pose.rightArmX, -1.5F, GaitMath.hold(maskTime / 1.95F, 0.12F, 0.2F));
            pose.rightElbow = GaitMath.mix(pose.rightElbow, 0.8F, armHold);
         }

         if (gaitState.leftFree) {
            pose.leftArmX = GaitMath.mix(pose.leftArmX, -2.4F, armHold);
            pose.leftArmZ = GaitMath.mix(pose.leftArmZ, 0.2F, armHold);
            pose.leftElbow = GaitMath.mix(pose.leftElbow, 1.2F, armHold);
         }
      }
   }

   public static void figure(PoseFrame frame, GaitState state, SpiderMaskPose.MaskPoseState poseState, Vector3f out) {
      poseState.shown = false;
      poseState.folded = false;
      float maskTime = state.maskTime;
      head(frame);
      int rightArm = 2;
      int leftArm = 3;
      ClientBridge.skinArmPosePalm(frame, rightArm, 9.4F, REST);
      if (state.mask == 1) {
         off(frame, state, maskTime, poseState);
      } else if (state.mask == 2) {
         on(frame, state, maskTime, poseState);
      }

      ClientBridge.skinArmPosePalm(frame, rightArm, 9.4F, out);
   }

   private static void off(PoseFrame frame, GaitState state, float maskTime, SpiderMaskPose.MaskPoseState poseState) {
      int arm = 2;
      Vector3f grip = onHead(GRIP_POINT, 0.0F, 0.0F, V);
      float drop = GaitMath.hold(maskTime / 0.95F, 0.3F, 0.2F);
      frame.y[arm] = frame.y[arm] - 1.3F * drop;
      if (maskTime < 0.3F) {
         float approach = GaitMath.easeInOut(maskTime / 0.3F);
         TARGET.set(REST).lerp(grip, approach).add(0.3F, -2.4F * (float)Math.sin(Math.PI * approach), -0.8F * (float)Math.sin(Math.PI * approach));
         reach(frame, arm, TARGET, GaitMath.smooth(maskTime / 0.18F) * (state.rightFree ? 1 : 0));
      } else if (maskTime < 0.42F) {
         float pull = (maskTime - 0.3F) / 0.119999975F;
         TARGET.set(grip).add(0.0F, -0.25F * GaitMath.smooth(pull), -0.1F * GaitMath.smooth(pull));
         reach(frame, arm, TARGET, state.rightFree ? 1.0F : 0.0F);
         place(poseState, GRIP_POINT, TARGET, HEAD_TURN, 1.0F, 1.0F + 0.05F * GaitMath.smooth(pull), 1.0F);
      } else if (maskTime < 0.95F) {
         float swing = (maskTime - 0.42F) / 0.53F;
         float swingEase = GaitMath.easeInOut(swing);
         TARGET.set(grip).add(0.0F, -0.25F, 0.0F).lerp(PULLED, swingEase).add(0.0F, -2.4F * (float)Math.sin(Math.PI * swing), 0.0F);
         reach(frame, arm, TARGET, state.rightFree ? 1.0F : 0.0F);
         float wave = (float)Math.sin(Math.PI * swing);
         R.set(HEAD_TURN).rotateX(-1.85F * GaitMath.easeIn(Math.min(1.0F, swing * 1.1F)) - 0.25F * swingEase);
         ClientBridge.skinArmPosePalm(frame, arm, 9.4F, TARGET);
         place(poseState, GRIP_POINT, TARGET, R, 1.0F - 0.07F * wave, 1.05F + 0.3F * wave - 0.05F * swing, 1.0F - 0.05F * wave);
      } else {
         float flight = GaitMath.easeInOut((maskTime - 0.95F) / 0.3F);
         Vector3f waypoint = W.set(-3.4F, 4.2F, -6.2F);
         if (maskTime < 1.62F) {
            TARGET.set(PULLED).lerp(waypoint, flight).add(0.0F, 0.35F * (float)Math.sin(maskTime * 9.0F) * flight, 0.0F);
         } else if (maskTime < 1.85F) {
            float segment = (maskTime - 1.62F) / 0.23000002F;
            TARGET.set(waypoint).lerp(V.set(-4.8F, 9.2F, -0.6F), GaitMath.easeInOut(segment / 0.45F));
            TARGET.lerp(V.set(-3.0F, 6.4F, -9.0F), GaitMath.easeOut((segment - 0.45F) / 0.45F));
         } else {
            float finale = (maskTime - 1.85F) / 0.44999993F;
            TARGET.set(-3.0F, 6.4F, -9.0F).lerp(V.set(-3.6F, 9.6F, -5.0F), GaitMath.easeOut(finale * 1.6F));
         }

         float reachWeight = maskTime < 1.85F ? 1.0F : 1.0F - GaitMath.smooth((maskTime - 1.85F - 0.1F) / 0.34999993F);
         reach(frame, arm, TARGET, reachWeight * (state.rightFree ? 1 : 0));
         if (maskTime < 1.85F) {
            ClientBridge.skinArmPosePalm(frame, arm, 9.4F, TARGET);
            if (maskTime < 1.0699999F) {
               float tilt = GaitMath.easeIn((maskTime - 0.95F) / 0.12F);
               R.set(HEAD_TURN).rotateX(-2.1F - 0.5F * tilt);
               place(poseState, GRIP_POINT, TARGET, R, GaitMath.mix(0.93F, 0.55F, tilt), GaitMath.mix(1.0F, 0.45F, tilt), GaitMath.mix(0.95F, 0.55F, tilt));
            } else {
               hang(poseState, TARGET, maskTime - 0.95F - 0.12F);
            }
         }
      }
   }

   private static void on(PoseFrame frame, GaitState state, float maskTime, SpiderMaskPose.MaskPoseState poseState) {
      int rightArm = 2;
      int leftArm = 3;
      boolean rightFree = state.rightFree;
      boolean leftFree = state.leftFree;
      if (maskTime < 0.6F) {
         float catchWeight = GaitMath.smooth(maskTime / 0.22F);
         V.set(state.maskDir[0], state.maskDir[1], state.maskDir[2]);
         Vector3f vector3f = W.set(frame.x[rightArm], frame.y[rightArm], frame.z[rightArm]).add(V.mul(9.7F));
         float catchEase = GaitMath.easeIn((maskTime - 0.3F - 0.04F) / 0.26000002F);
         float lift = GaitMath.hold((maskTime - 0.3F + 0.03F) / 0.1F, 0.3F, 0.7F);
         TARGET.set(vector3f).add(0.0F, -0.9F * lift, 0.0F).lerp(CAUGHT, catchEase);
         reach(frame, rightArm, TARGET, catchWeight * (rightFree ? 1 : 0));
      } else {
         float shellBlend = GaitMath.easeInOut((maskTime - 0.6F - 0.08F) / 0.26999998F);
         float settle = GaitMath.easeInOut((maskTime - 0.95F) / 0.40000004F);
         float shellDrop = 7.2F * (1.0F - settle);
         float yScale = GaitMath.mix(1.14F, 1.0F, settle);
         float xzScale = GaitMath.mix(1.05F, 1.0F, settle);
         if (maskTime < 1.35F) {
            TARGET.set(CAUGHT).lerp(shellPoint(RIGHT_EDGE, shellDrop, 0.8F * (1.0F - settle), xzScale, yScale, S), shellBlend);
            reach(frame, rightArm, TARGET, rightFree ? 1.0F : 0.0F);
            ClientBridge.skinArmPosePalm(frame, rightArm, 9.4F, TARGET);
            if (maskTime < 0.78000003F) {
               hang(poseState, TARGET, maskTime - 0.6F + 0.3F);
            } else {
               float wobble = 0.25F * (float)Math.sin((maskTime - 0.6F) * 10.0F) * (1.0F - shellBlend);
               R.identity().rotateX(0.35F + wobble).rotateZ(0.25F);
               R.slerp(HEAD_TURN, shellBlend);
               float scaleXZ = GaitMath.mix(0.6F, xzScale, shellBlend);
               float scaleY = GaitMath.mix(0.55F, yScale, shellBlend);
               place(poseState, RIGHT_EDGE, TARGET, R, scaleXZ, scaleY, scaleXZ);
               if (leftFree) {
                  float leftWeight = GaitMath.smooth((maskTime - 0.6F - 0.12F) / 0.22999996F);
                  W.set(LEFT_EDGE).sub(RIGHT_EDGE).mul(scaleXZ, scaleY, scaleXZ);
                  reach(frame, leftArm, R.transform(W).add(TARGET), leftWeight);
               }
            }
         } else {
            float seatedProgress = (maskTime - 1.35F) / 0.6F;
            float jawDrop = 0.9F * GaitMath.hold(seatedProgress / 0.5F, 0.4F, 0.6F);
            float jawWeight = 1.0F - GaitMath.smooth((seatedProgress - 0.35F) / 0.65F);
            reach(frame, rightArm, onHead(RIGHT_JAW, -jawDrop, 0.0F, TARGET, false), jawWeight * (rightFree ? 1 : 0));
            if (leftFree) {
               reach(frame, leftArm, onHead(LEFT_JAW, -jawDrop, 0.0F, TARGET, false), jawWeight);
            }
         }
      }
   }

   private static void hang(SpiderMaskPose.MaskPoseState poseState, Vector3f position, float maskTime) {
      float sway = 0.45F * (float)Math.sin(maskTime * 9.0F) * (float)Math.exp(-maskTime * 3.2F);
      R.set(HANG).premul(R2.rotationX(sway).rotateZ(0.2F * sway));
      place(poseState, FOLD_GRIP, position, R, 0.92F, 1.0F, 0.82F);
      poseState.folded = true;
   }

   private static void reach(PoseFrame frame, int arm, Vector3f onHead, float weight) {
      ClientBridge.skinArmPoseReach(frame, arm, onHead, 9.4F, arm == 2 ? RIGHT_ELBOW : LEFT_ELBOW, weight);
   }

   private static void head(PoseFrame frame) {
      int headIndex = 0;
      HEAD.translation(frame.x[headIndex], frame.y[headIndex], frame.z[headIndex])
         .rotateZYX(frame.zRot[headIndex], frame.yRot[headIndex], frame.xRot[headIndex])
         .scale(frame.xScale[headIndex], frame.yScale[headIndex], frame.zScale[headIndex]);
      HEAD_TURN.rotationZYX(frame.zRot[headIndex], frame.yRot[headIndex], frame.xRot[headIndex]);
   }

   private static Vector3f onHead(Vector3f vector3f, float drop, float zOffset, Vector3f out) {
      return onHead(vector3f, drop, zOffset, out, true);
   }

   private static Vector3f onHead(Vector3f vector3f, float drop, float zOffset, Vector3f out, boolean lifted) {
      out.set(vector3f.x, vector3f.y - (lifted ? 1.0F : 0.0F) - drop, vector3f.z + zOffset);
      return HEAD.transformPosition(out);
   }

   private static Vector3f shellPoint(Vector3f edge, float drop, float zShift, float scaleXZ, float scaleY, Vector3f out) {
      out.set(GRIP_POINT.x + (edge.x - GRIP_POINT.x) * scaleXZ, GRIP_POINT.y + (edge.y - GRIP_POINT.y) * scaleY, GRIP_POINT.z + (edge.z - GRIP_POINT.z) * scaleXZ);
      out.y -= 1.0F + drop;
      out.z += zShift;
      return HEAD.transformPosition(out);
   }

   private static void place(SpiderMaskPose.MaskPoseState poseState, Vector3f grip, Vector3f position, Quaternionf quaternionf, float scaleX, float scaleY, float scaleZ) {
      M.translation(position).rotate(quaternionf).scale(scaleX, scaleY, scaleZ).translate(-grip.x, -grip.y, -grip.z);
      M.mulLocal(HEAD.invert(new Matrix4f()));
      M.getTranslation(V);
      M.getScale(S);
      ClientBridge.skinArmPoseAngles(M.getNormalizedRotation(R2), E);
      poseState.shown = true;
      poseState.x = V.x;
      poseState.y = V.y;
      poseState.z = V.z;
      poseState.xRot = E.x;
      poseState.yRot = E.y;
      poseState.zRot = E.z;
      poseState.xScale = S.x;
      poseState.yScale = S.y;
      poseState.zScale = S.z;
   }

   public static final class MaskPoseState {
      public boolean shown;
      public boolean folded;
      public float x;
      public float y;
      public float z;
      public float xRot;
      public float yRot;
      public float zRot;
      public float xScale = 1.0F;
      public float yScale = 1.0F;
      public float zScale = 1.0F;
   }
}
