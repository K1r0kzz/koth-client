package dev.koth.visuals.packages.client.skins.pose;

import dev.koth.visuals.module.impl.cosmetics.skins3d.PoseFrame;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SkinArmPose {
   public static final float ELBOW = 4.0F;
   private static final Vector3f TO = new Vector3f();
   private static final Vector3f LOCAL = new Vector3f();
   private static final Vector3f ELBOW_AT = new Vector3f();
   private static final Vector3f HINT = new Vector3f();
   private static final Vector3f A = new Vector3f();
   private static final Vector3f B = new Vector3f();
   private static final Vector3f E = new Vector3f();
   private static final Quaternionf Q = new Quaternionf();
   private static final Quaternionf TWIST = new Quaternionf();
   private static final Quaternionf OLD = new Quaternionf();

   private SkinArmPose() {
   }

   public static void reach(PoseFrame poseFrame, int index, Vector3f vector3f, float armLength, Vector3f hint, float weight) {
      if (!(weight <= 0.0F)) {
         float upperLength = 4.0F;
         float lowerLength = armLength - 4.0F;
         TO.set(vector3f).sub(poseFrame.x[index], poseFrame.y[index], poseFrame.z[index]);
         float distance = Math.max(Math.abs(upperLength - lowerLength) + 0.05F, Math.min(upperLength + lowerLength - 0.02F, TO.length()));
         float cosElbowAngle = (distance * distance - upperLength * upperLength - lowerLength * lowerLength) / (2.0F * upperLength * lowerLength);
         float elbowAngle = (float)Math.acos(Math.max(-1.0F, Math.min(1.0F, cosElbowAngle)));
         LOCAL.set(0.0F, upperLength + lowerLength * (float)Math.cos(elbowAngle), -lowerLength * (float)Math.sin(elbowAngle));
         Q.rotationTo(A.set(LOCAL).normalize(), B.set(TO).normalize());
         Q.transform(ELBOW_AT.set(0.0F, upperLength, 0.0F));
         Vector3f vector = B;
         ELBOW_AT.sub(A.set(vector).mul(ELBOW_AT.dot(vector)));
         HINT.set(hint).sub(E.set(vector).mul(hint.dot(vector)));
         if (ELBOW_AT.lengthSquared() > 1.0E-6F && HINT.lengthSquared() > 1.0E-6F) {
            ELBOW_AT.normalize();
            HINT.normalize();
            float twistAngle = (float)Math.atan2(A.set(ELBOW_AT).cross(HINT).dot(vector), ELBOW_AT.dot(HINT));
            Q.premul(TWIST.fromAxisAngleRad(vector, twistAngle));
         }

         if (weight < 1.0F) {
            OLD.rotationZYX(poseFrame.zRot[index], poseFrame.yRot[index], poseFrame.xRot[index]);
            OLD.slerp(Q, weight, Q);
            elbowAngle = poseFrame.bend[index] + (elbowAngle - poseFrame.bend[index]) * weight;
         }

         angles(Q, E);
         poseFrame.xRot[index] = E.x;
         poseFrame.yRot[index] = E.y;
         poseFrame.zRot[index] = E.z;
         poseFrame.bend[index] = elbowAngle;
      }
   }

   public static Vector3f angles(Quaternionf quaternionf, Vector3f vector3f) {
      float qx = quaternionf.x;
      float qy = quaternionf.y;
      float qz = quaternionf.z;
      float qw = quaternionf.w;
      float deltaQx = 2.0F * (qx * qz - qw * qy);
      float anglesQy = 2.0F * (qy * qz + qw * qx);
      float anglesQx = 1.0F - 2.0F * (qx * qx + qy * qy);
      float otherQx = 2.0F * (qx * qy + qw * qz);
      float otherQy = 1.0F - 2.0F * (qy * qy + qz * qz);
      float anglesDeltaQx = 2.0F * (qx * qy - qw * qz);
      float nextQx = 1.0F - 2.0F * (qx * qx + qz * qz);
      float sinPitch = Math.max(-1.0F, Math.min(1.0F, -deltaQx));
      float pitch = (float)Math.asin(sinPitch);
      return Math.abs(sinPitch) < 0.9999F
         ? vector3f.set((float)Math.atan2(anglesQy, anglesQx), pitch, (float)Math.atan2(otherQx, otherQy))
         : vector3f.set((float)Math.atan2(sinPitch > 0.0F ? anglesDeltaQx : -anglesDeltaQx, nextQx), pitch, 0.0F);
   }

   public static Vector3f palm(PoseFrame poseFrame, int index, float length, Vector3f vector3f) {
      float bend = poseFrame.bend[index];
      vector3f.set(0.0F, 4.0F + (length - 4.0F) * (float)Math.cos(bend), -(length - 4.0F) * (float)Math.sin(bend));
      Q.rotationZYX(poseFrame.zRot[index], poseFrame.yRot[index], poseFrame.xRot[index]).transform(vector3f);
      return vector3f.add(poseFrame.x[index], poseFrame.y[index], poseFrame.z[index]);
   }

   public static Quaternionf forearm(PoseFrame poseFrame, int index, Quaternionf quaternionf) {
      return quaternionf.rotationZYX(poseFrame.zRot[index], poseFrame.yRot[index], poseFrame.xRot[index]).rotateX(-poseFrame.bend[index]);
   }
}
