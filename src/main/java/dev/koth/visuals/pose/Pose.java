package dev.koth.visuals.pose;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Pose {
   public float headX;
   public float headY;
   public float headZ;
   public float rightArmX;
   public float rightArmY;
   public float rightArmZ;
   public float leftArmX;
   public float leftArmY;
   public float leftArmZ;
   public float rightLegX;
   public float rightLegY;
   public float rightLegZ;
   public float leftLegX;
   public float leftLegY;
   public float leftLegZ;
   public float rightElbow;
   public float leftElbow;
   public float rightKnee;
   public float leftKnee;
   public float lean;
   public float twist;
   public float bend;
   public float hips;
   public float bob;
   public float shiftX;
   public float shiftZ;
   public float turn;
   public float roll;
   public float pitch;
   private static final Quaternionf QA = new Quaternionf();
   private static final Quaternionf QB = new Quaternionf();
   private static final Vector3f E = new Vector3f();

   public Pose zero() {
      this.headX = this.headY = this.headZ = 0.0F;
      this.rightArmX = this.rightArmY = this.rightArmZ = this.leftArmX = this.leftArmY = this.leftArmZ = 0.0F;
      this.rightLegX = this.rightLegY = this.rightLegZ = this.leftLegX = this.leftLegY = this.leftLegZ = 0.0F;
      this.rightElbow = this.leftElbow = this.rightKnee = this.leftKnee = 0.0F;
      this.lean = this.twist = this.bend = this.hips = 0.0F;
      this.bob = this.shiftX = this.shiftZ = this.turn = this.roll = this.pitch = 0.0F;
      return this;
   }

   public Pose set(Pose base) {
      this.headX = base.headX;
      this.headY = base.headY;
      this.headZ = base.headZ;
      this.rightArmX = base.rightArmX;
      this.rightArmY = base.rightArmY;
      this.rightArmZ = base.rightArmZ;
      this.leftArmX = base.leftArmX;
      this.leftArmY = base.leftArmY;
      this.leftArmZ = base.leftArmZ;
      this.rightLegX = base.rightLegX;
      this.rightLegY = base.rightLegY;
      this.rightLegZ = base.rightLegZ;
      this.leftLegX = base.leftLegX;
      this.leftLegY = base.leftLegY;
      this.leftLegZ = base.leftLegZ;
      this.rightElbow = base.rightElbow;
      this.leftElbow = base.leftElbow;
      this.rightKnee = base.rightKnee;
      this.leftKnee = base.leftKnee;
      this.lean = base.lean;
      this.twist = base.twist;
      this.bend = base.bend;
      this.hips = base.hips;
      this.bob = base.bob;
      this.shiftX = base.shiftX;
      this.shiftZ = base.shiftZ;
      this.turn = base.turn;
      this.roll = base.roll;
      this.pitch = base.pitch;
      return this;
   }

   public Pose lerp(Pose base, float alpha) {
      if (alpha <= 0.0F) {
         return this;
      } else if (alpha >= 1.0F) {
         return this.set(base);
      } else {
         slerp(this.headX, this.headY, this.headZ, base.headX, base.headY, base.headZ, alpha);
         this.headX = E.x;
         this.headY = E.y;
         this.headZ = E.z;
         slerp(this.rightArmX, this.rightArmY, this.rightArmZ, base.rightArmX, base.rightArmY, base.rightArmZ, alpha);
         this.rightArmX = E.x;
         this.rightArmY = E.y;
         this.rightArmZ = E.z;
         slerp(this.leftArmX, this.leftArmY, this.leftArmZ, base.leftArmX, base.leftArmY, base.leftArmZ, alpha);
         this.leftArmX = E.x;
         this.leftArmY = E.y;
         this.leftArmZ = E.z;
         slerp(this.rightLegX, this.rightLegY, this.rightLegZ, base.rightLegX, base.rightLegY, base.rightLegZ, alpha);
         this.rightLegX = E.x;
         this.rightLegY = E.y;
         this.rightLegZ = E.z;
         slerp(this.leftLegX, this.leftLegY, this.leftLegZ, base.leftLegX, base.leftLegY, base.leftLegZ, alpha);
         this.leftLegX = E.x;
         this.leftLegY = E.y;
         this.leftLegZ = E.z;
         this.rightElbow = this.rightElbow + (base.rightElbow - this.rightElbow) * alpha;
         this.leftElbow = this.leftElbow + (base.leftElbow - this.leftElbow) * alpha;
         this.rightKnee = this.rightKnee + (base.rightKnee - this.rightKnee) * alpha;
         this.leftKnee = this.leftKnee + (base.leftKnee - this.leftKnee) * alpha;
         this.lean = this.lean + (base.lean - this.lean) * alpha;
         this.twist = this.twist + (base.twist - this.twist) * alpha;
         this.bend = this.bend + (base.bend - this.bend) * alpha;
         this.hips = this.hips + (base.hips - this.hips) * alpha;
         this.bob = this.bob + (base.bob - this.bob) * alpha;
         this.shiftX = this.shiftX + (base.shiftX - this.shiftX) * alpha;
         this.shiftZ = this.shiftZ + (base.shiftZ - this.shiftZ) * alpha;
         this.turn = this.turn + (float)Math.IEEEremainder(base.turn - this.turn, Math.PI * 2) * alpha;
         this.roll = this.roll + (base.roll - this.roll) * alpha;
         this.pitch = this.pitch + (base.pitch - this.pitch) * alpha;
         return this;
      }
   }

   private static void slerp(float fromX, float fromY, float fromZ, float toX, float toY, float toZ, float alpha) {
      if (fromX == toX && fromY == toY && fromZ == toZ) {
         E.set(fromX, fromY, fromZ);
      } else {
         QA.rotationZYX(fromZ, fromY, fromX);
         QB.rotationZYX(toZ, toY, toX);
         QA.slerp(QB, alpha).getEulerAnglesZYX(E);
      }
   }

   public Pose mirror() {
      float armX = this.rightArmX;
      float armY = this.rightArmY;
      float armZ = this.rightArmZ;
      this.rightArmX = this.leftArmX;
      this.rightArmY = -this.leftArmY;
      this.rightArmZ = -this.leftArmZ;
      this.leftArmX = armX;
      this.leftArmY = -armY;
      this.leftArmZ = -armZ;
      float legX = this.rightLegX;
      float legY = this.rightLegY;
      float legZ = this.rightLegZ;
      this.rightLegX = this.leftLegX;
      this.rightLegY = -this.leftLegY;
      this.rightLegZ = -this.leftLegZ;
      this.leftLegX = legX;
      this.leftLegY = -legY;
      this.leftLegZ = -legZ;
      float elbow = this.rightElbow;
      this.rightElbow = this.leftElbow;
      this.leftElbow = elbow;
      float knee = this.rightKnee;
      this.rightKnee = this.leftKnee;
      this.leftKnee = knee;
      this.headY = -this.headY;
      this.headZ = -this.headZ;
      this.twist = -this.twist;
      this.bend = -this.bend;
      this.hips = -this.hips;
      this.shiftX = -this.shiftX;
      this.turn = -this.turn;
      this.roll = -this.roll;
      return this;
   }
}
