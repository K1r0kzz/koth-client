package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.pose.Pose;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PoseBridge {
   private static final Vector3f P = new Vector3f();
   private static final Vector3f H = new Vector3f();
   private static final Vector3f E = new Vector3f();
   private static final Quaternionf Q = new Quaternionf();
   private static final Quaternionf T = new Quaternionf();
   private static final Quaternionf R = new Quaternionf();

   private PoseBridge() {
   }

   public static Pose read(PoseFrame frame, Pose pose) {
      pose.zero();
      pose.headX = frame.xRot[0];
      pose.headY = frame.yRot[0];
      pose.headZ = frame.zRot[0];
      pose.rightArmX = frame.xRot[2];
      pose.rightArmY = frame.yRot[2];
      pose.rightArmZ = frame.zRot[2];
      pose.leftArmX = frame.xRot[3];
      pose.leftArmY = frame.yRot[3];
      pose.leftArmZ = frame.zRot[3];
      pose.rightLegX = frame.xRot[4];
      pose.rightLegY = frame.yRot[4];
      pose.rightLegZ = frame.zRot[4];
      pose.leftLegX = frame.xRot[5];
      pose.leftLegY = frame.yRot[5];
      pose.leftLegZ = frame.zRot[5];
      return pose;
   }

   public static void write(PoseFrame frame, Pose pose, PoseBridge.LegPose legPose, float air) {
      frame.xRot[4] = pose.rightLegX;
      frame.yRot[4] = pose.rightLegY;
      frame.zRot[4] = pose.rightLegZ;
      frame.xRot[5] = pose.leftLegX;
      frame.yRot[5] = pose.leftLegY;
      frame.zRot[5] = pose.leftLegZ;
      frame.bend[2] = Math.max(0.0F, pose.rightElbow);
      frame.bend[3] = Math.max(0.0F, pose.leftElbow);
      frame.bend[4] = Math.max(0.0F, pose.rightKnee);
      frame.bend[5] = Math.max(0.0F, pose.leftKnee);
      if (pose.hips != 0.0F) {
         hips(frame, pose.hips, legPose);
      }

      torso(frame, pose, legPose);
      float writeAir = air > 0.0F ? air * sink(frame, legPose) : 0.0F;
      body(frame, pose, legPose, writeAir);
   }

   private static void hips(PoseFrame frame, float hips, PoseBridge.LegPose legPose) {
      float asin = (float)(-Math.asin(Math.max(-0.9F, Math.min(0.9F, hips / legPose.hips()))));
      frame.zRot[1] = frame.zRot[1] + asin;
      float otherHips = legPose.hips() * (1.0F - (float)Math.cos(asin));
      frame.x[4] = frame.x[4] + hips;
      frame.x[5] = frame.x[5] + hips;
      frame.y[4] = frame.y[4] - otherHips;
      frame.y[5] = frame.y[5] - otherHips;
   }

   private static void torso(PoseFrame frame, Pose pose, PoseBridge.LegPose legPose) {
      int zRotIndex = 1;
      Q.rotationZYX(frame.zRot[zRotIndex], frame.yRot[zRotIndex], frame.xRot[zRotIndex]).transform(H.set(0.0F, legPose.hips(), 0.0F)).add(frame.x[zRotIndex], frame.y[zRotIndex], frame.z[zRotIndex]);
      T.rotationZ(pose.bend).rotateX(pose.lean).rotateY(pose.twist);
      boolean otherLean = pose.lean != 0.0F || pose.bend != 0.0F || pose.twist != 0.0F;
      if (otherLean) {
         turnAbout(frame, zRotIndex, H);
         turnAbout(frame, 0, H);
         turnAbout(frame, 2, H);
         turnAbout(frame, 3, H);
         set(frame, zRotIndex, true, frame.xRot[zRotIndex], frame.yRot[zRotIndex], frame.zRot[zRotIndex]);
      }

      if (legPose.rigidHead()) {
         frame.xRot[0] = frame.xRot[zRotIndex];
         frame.yRot[0] = frame.yRot[zRotIndex];
         frame.zRot[0] = frame.zRot[zRotIndex];
      } else {
         set(frame, 0, otherLean, pose.headX, pose.headY, pose.headZ);
      }

      set(frame, 2, otherLean, pose.rightArmX, pose.rightArmY, pose.rightArmZ);
      set(frame, 3, otherLean, pose.leftArmX, pose.leftArmY, pose.leftArmZ);
   }

   private static void set(PoseFrame frame, int xRotIndex, boolean otherLean, float pitch, float amount, float roll) {
      if (!otherLean) {
         frame.xRot[xRotIndex] = pitch;
         frame.yRot[xRotIndex] = amount;
         frame.zRot[xRotIndex] = roll;
      } else {
         ClientBridge.skinArmPoseAngles(R.set(T).mul(Q.rotationZYX(roll, amount, pitch)), E);
         frame.xRot[xRotIndex] = E.x;
         frame.yRot[xRotIndex] = E.y;
         frame.zRot[xRotIndex] = E.z;
      }
   }

   private static void turnAbout(PoseFrame frame, int frameXIndex, Vector3f vector3f) {
      T.transform(P.set(frame.x[frameXIndex] - vector3f.x, frame.y[frameXIndex] - vector3f.y, frame.z[frameXIndex] - vector3f.z));
      frame.x[frameXIndex] = vector3f.x + P.x;
      frame.y[frameXIndex] = vector3f.y + P.y;
      frame.z[frameXIndex] = vector3f.z + P.z;
   }

   static float sink(PoseFrame frame, PoseBridge.LegPose legPose) {
      return legPose.ground() - Math.max(lowest(frame, 4, legPose), lowest(frame, 5, legPose));
   }

   static float lowest(PoseFrame frame, int bendIndex, PoseBridge.LegPose legPose) {
      float bend = frame.bend[bendIndex];
      float cos = (float)Math.cos(bend);
      float sin = (float)Math.sin(bend);
      Q.rotationZYX(frame.zRot[bendIndex], frame.yRot[bendIndex], frame.xRot[bendIndex]);
      float max = Float.NEGATIVE_INFINITY;

      for (int i = 0; i < 2; i++) {
         float toe = i == 0 ? legPose.toe() : legPose.heel();
         Q.transform(P.set(0.0F, legPose.thigh() - toe * sin + legPose.shin() * cos, toe * cos + legPose.shin() * sin));
         max = Math.max(max, P.y);
      }

      return max + frame.y[bendIndex];
   }

   private static void body(PoseFrame frame, Pose pose, PoseBridge.LegPose legPose, float air) {
      int frameXIndex = 6;
      frame.x[frameXIndex] = frame.x[frameXIndex] + pose.shiftX;
      frame.y[frameXIndex] = frame.y[frameXIndex] + (air - pose.bob);
      frame.z[frameXIndex] = frame.z[frameXIndex] + pose.shiftZ;
      if (pose.turn != 0.0F || pose.roll != 0.0F || pose.pitch != 0.0F) {
         frame.xRot[frameXIndex] = frame.xRot[frameXIndex] + pose.pitch;
         frame.yRot[frameXIndex] = frame.yRot[frameXIndex] + pose.turn;
         frame.zRot[frameXIndex] = frame.zRot[frameXIndex] + pose.roll;
         float ground = legPose.ground();
         Q.rotationZYX(frame.zRot[frameXIndex], frame.yRot[frameXIndex], frame.xRot[frameXIndex]).transform(P.set(0.0F, ground, 0.0F));
         frame.x[frameXIndex] = frame.x[frameXIndex] + (0.0F - P.x);
         frame.y[frameXIndex] = frame.y[frameXIndex] + (ground - P.y);
         frame.z[frameXIndex] = frame.z[frameXIndex] + (0.0F - P.z);
      }
   }

   public record LegPose(float hips, float ground, float thigh, float shin, float toe, float heel, boolean rigidHead) {
      public float leg() {
         return this.thigh + this.shin;
      }

      public static PoseBridge.LegPose of(float[][] pivots, VoxelModel.PartQuads layer, boolean rigidHead) {
         float maxY = Float.isNaN(layer.joint) ? layer.maxY / 2.0F : layer.joint;
         float min = 0.0F;
         float max = 0.0F;

         for (int i = 0; i < layer.quads; i++) {
            for (int j = 0; j < 4; j++) {
               if (layer.coordinate(i, j, 1, 0.0F) > layer.maxY - 1.5F) {
                  float coordinate = layer.coordinate(i, j, 2, 0.0F);
                  min = Math.min(min, coordinate);
                  max = Math.max(max, coordinate);
               }
            }
         }

         return new PoseBridge.LegPose(pivots[4][1], 24.0F, maxY, layer.maxY - maxY, min, max, rigidHead);
      }
   }
}
