package dev.koth.visuals.module.impl.cosmetics.knives;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class KnifeRig {
   private static final float TILT = 0.1F;
   private static final Matrix3f VANILLA = new Matrix3f(
      new Matrix4f().rotateY(rad(45.0F)).rotateZ(rad(120.0F)).rotateX(rad(200.0F)).rotateY(rad(-135.0F)).rotateZ(0.1F)
   );
   final Vector3f fist = new Vector3f(0.45F, -0.42F, -0.85F);
   float yaw = 30.0F;
   float pitch = 30.0F;
   float twist;
   float reach = 0.9F;
   float lean = 30.0F;
   float tilt = 25.0F;
   float face;
   final Vector3f hold = new Vector3f();
   final Vector3f grip = new Vector3f();
   final Vector3f along = new Vector3f(0.0F, 1.0F, 0.0F);
   final Vector3f flat = new Vector3f(0.0F, 0.0F, 1.0F);
   float scale = 1.0F;
   final Vector3f spinAt = new Vector3f();
   final Vector3f tumbleAt = new Vector3f();
   final Vector3f rollAt = new Vector3f();
   float springHz = 7.5F;
   float springZeta = 0.62F;
   final Vector3f elbow = new Vector3f();
   float elbowHz = 4.5F;
   float elbowZeta = 0.8F;
   final float[] rest = new float[18];
   KnifeAssembly assembly = KnifeAssembly.RIGID;
   private final Vector3f along0 = new Vector3f();
   private final Vector3f shoulder = new Vector3f();
   private final Matrix3f armRest = new Matrix3f();
   private final Matrix3f wrist = new Matrix3f();
   private final Matrix4f canon = new Matrix4f();
   private final Vector3f spinC = new Vector3f();
   private final Vector3f tumbleC = new Vector3f();
   private final Vector3f rollC = new Vector3f();

   private static float rad(float degrees) {
      return (float)Math.toRadians(degrees);
   }

   static Vector3f direction(float degrees, float pitch, Vector3f along) {
      float rad = rad(degrees);
      float directionRad = rad(pitch);
      return along.set(-Math.sin(rad) * Math.cos(directionRad), Math.sin(directionRad), -Math.cos(rad) * Math.cos(directionRad));
   }

   void prepare() {
      direction(this.yaw, this.pitch, this.along0);
      this.shoulder.set(this.along0).mul(-this.reach).add(this.fist);
      Vector3f normalize = VANILLA.getColumn(1, new Vector3f()).normalize();
      Quaternionf mul = new Quaternionf().rotationAxis(rad(this.twist), this.along0).mul(new Quaternionf().rotationTo(normalize, this.along0));
      this.armRest.set(mul).mul(VANILLA);
      float rad = rad(this.lean);
      float prepareRad = rad(this.tilt);
      float otherRad = rad(this.face);
      Vector3f vector3f = new Vector3f((float)(-Math.sin(rad) * Math.cos(prepareRad)), (float)(Math.cos(rad) * Math.cos(prepareRad)), (float)(-Math.sin(prepareRad))).normalize();
      Vector3f prepareNormalize = new Vector3f(0.0F, 0.0F, 1.0F).sub(new Vector3f(vector3f).mul(vector3f.z)).normalize();
      Vector3f cross = new Vector3f(vector3f).cross(prepareNormalize);
      prepareNormalize.mul((float)Math.cos(otherRad)).add(cross.mul((float)Math.sin(otherRad)));
      cross = new Vector3f(vector3f).cross(prepareNormalize);
      Matrix3f matrix3f = new Matrix3f(cross, vector3f, prepareNormalize);
      this.wrist.set(this.armRest).transpose().mul(matrix3f);
      Vector3f otherNormalize = new Vector3f(this.along).normalize();
      Vector3f nextNormalize = new Vector3f(this.flat).normalize();
      Vector3f prepareCross = new Vector3f(otherNormalize).cross(nextNormalize);
      Matrix3f transpose = new Matrix3f(prepareCross, otherNormalize, nextNormalize).transpose();
      this.canon.identity().scale(this.scale).mul(new Matrix4f().set(transpose)).translate(-this.hold.x, -this.hold.y, -this.hold.z);
      this.canon.transformPosition(this.spinAt, this.spinC);
      this.canon.transformPosition(this.tumbleAt, this.tumbleC);
      this.canon.transformPosition(this.rollAt, this.rollC);
   }

   private static Vector3f fistOnPart(boolean slim, Vector3f vector3f) {
      return vector3f.set((slim ? -0.5F : -1.0F) / 16.0F, 0.5F, 0.0F);
   }

   public KnifeRig.HandRig solve(float[] rest, boolean slim, float size, KnifeRig.HandRig handRig) {
      return this.solve(rest, slim, size, handRig, null, null, 0.0F, null, null);
   }

   public KnifeRig.HandRig solve(float[] out, boolean slim, float size, KnifeRig.HandRig handRig, Vector3f elbow, KnifeClip.Keyframe flying, float progress, float[] released, float[] caught) {
      Vector3f vector3f = new Vector3f(out[0], out[1], out[2]).add(this.fist);
      Matrix3f forearm = this.forearm(out, vector3f, null, new Matrix3f());
      Matrix3f matrix3f = elbow == null ? forearm : this.forearm(out, vector3f, elbow, new Matrix3f());
      Vector3f transform = matrix3f.transform(fistOnPart(slim, new Vector3f()));
      Matrix4f setTranslation = new Matrix4f().set(matrix3f).setTranslation(new Vector3f(vector3f).sub(transform));
      handRig.arm.set(setTranslation).rotateZ(-0.1F).translate(0.3125F, -(slim ? 2.5F : 2.0F) / 16.0F, 0.0F);
      handRig.fist.set(matrix3f).setTranslation(vector3f);
      Matrix4f matrix4f = this.hand(out, vector3f, forearm, handRig.canon);
      float[] clone = out;
      if (flying != null && released != null && caught != null) {
         this.fly(this.hand(released, null, null, new Matrix4f()), this.hand(caught, null, null, new Matrix4f()), flying, progress, size, matrix4f);
         clone = out.clone();

         for (int i = 9; i <= 14; i++) {
            clone[i] = released[i] + (caught[i] - released[i]) * progress;
         }
      }

      matrix4f.translate(clone[9], clone[10], clone[11]).scale(size);
      about(matrix4f, this.spinC, 2, clone[12]);
      about(matrix4f, this.tumbleC, 0, clone[13]);
      about(matrix4f, this.rollC, 1, clone[14]);
      handRig.held.set(matrix4f).mul(this.canon);
      handRig.root.set(handRig.held).mul(this.assembly.root(out, new Matrix4f()));
      return handRig;
   }

   private Matrix3f forearm(float[] out, Vector3f vector3f, Vector3f elbow, Matrix3f matrix3f) {
      Vector3f vector = new Vector3f(out[6], out[7], out[8]).add(this.shoulder);
      if (elbow != null) {
         vector.add(elbow);
      }

      Vector3f normalize = new Vector3f(vector3f).sub(vector).normalize();
      Quaternionf mul = new Quaternionf().rotationAxis(rad(out[3]), normalize).mul(new Quaternionf().rotationTo(this.along0, normalize));
      return matrix3f.set(mul).mul(this.armRest);
   }

   private Matrix4f hand(float[] out, Vector3f vector3f, Matrix3f forearm, Matrix4f matrix4f) {
      if (vector3f == null) {
         vector3f = new Vector3f(out[0], out[1], out[2]).add(this.fist);
      }

      if (forearm == null) {
         forearm = this.forearm(out, vector3f, null, new Matrix3f());
      }

      return matrix4f.set(forearm).setTranslation(vector3f).mul(new Matrix4f().set(this.wrist)).rotateX(rad(out[4])).rotateZ(rad(out[5])).translate(this.grip);
   }

   private void fly(Matrix4f hand, Matrix4f matrix4f, KnifeClip.Keyframe flying, float progress, float size, Matrix4f flyHand) {
      Vector3f mul = (flying.at() == null ? new Vector3f(this.tumbleC) : this.canon.transformPosition(flying.at(), new Vector3f())).mul(size);
      Vector3f transformPosition = hand.transformPosition(mul, new Vector3f());
      Vector3f vector3f = matrix4f.transformPosition(mul, new Vector3f());
      float deltaVector3fY = vector3f.y - transformPosition.y;
      float flyDeltaVector3fY = Math.max(flying.height(), Math.max(deltaVector3fY, 0.0F) + 0.01F);
      float length = (float)(Math.sqrt(2.0F * flyDeltaVector3fY) + Math.sqrt(2.0F * (flyDeltaVector3fY - deltaVector3fY)));
      float deltaTransformPositionY = transformPosition.y + (float)Math.sqrt(2.0F * flyDeltaVector3fY) * length * progress - 0.5F * length * length * progress * progress;
      Vector3f flyProgress = new Vector3f(transformPosition).lerp(vector3f, progress);
      flyProgress.y = deltaTransformPositionY;
      Quaternionf normalizedRotation = hand.getNormalizedRotation(new Quaternionf());
      Quaternionf quaternionf = matrix4f.getNormalizedRotation(new Quaternionf());
      Quaternionf slerp = normalizedRotation.slerp(quaternionf, progress, new Quaternionf());
      float angle = (float)((Math.PI * 2) * progress);
      slerp.rotateX(angle * flying.tumble()).rotateZ(angle * flying.spin()).rotateY(angle * flying.roll());
      flyHand.translation(flyProgress).rotate(slerp).translate(-mul.x, -mul.y, -mul.z);
   }

   public Matrix4f local(float[] stage, Matrix4f matrix4f) {
      Matrix4f translate = new Matrix4f()
         .translation(-this.grip.x, -this.grip.y, -this.grip.z)
         .rotateX(rad(stage[4]))
         .rotateZ(rad(stage[5]))
         .translate(this.grip)
         .translate(stage[9], stage[10], stage[11]);
      about(translate, this.spinC, 2, stage[12]);
      about(translate, this.tumbleC, 0, stage[13]);
      about(translate, this.rollC, 1, stage[14]);
      return matrix4f.set(this.canon).invertAffine().mul(translate).mul(this.canon).mul(this.assembly.root(stage, new Matrix4f()));
   }

   private static void about(Matrix4f matrix4f, Vector3f vector3f, int axis, float degrees) {
      if (degrees != 0.0F) {
         float rad = rad(degrees);
         matrix4f.translate(vector3f);
         switch (axis) {
            case 0:
               matrix4f.rotateX(rad);
               break;
            case 1:
               matrix4f.rotateY(rad);
               break;
            default:
               matrix4f.rotateZ(rad);
         }

         matrix4f.translate(-vector3f.x, -vector3f.y, -vector3f.z);
      }
   }

   public KnifeAssembly assembly() {
      return this.assembly;
   }

   public float[] rest() {
      return this.rest;
   }

   public static final class HandRig {
      public final Matrix4f arm = new Matrix4f();
      public final Matrix4f fist = new Matrix4f();
      public final Matrix4f canon = new Matrix4f();
      public final Matrix4f held = new Matrix4f();
      public final Matrix4f root = new Matrix4f();
   }
}
