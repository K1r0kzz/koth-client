package dev.koth.visuals.module.impl.cosmetics.knives;

import org.joml.Matrix4f;

public abstract class KnifeAssembly {
   public static final KnifeAssembly RIGID = new KnifeAssembly() {
      @Override
      public Matrix4f root(float[] values, Matrix4f matrix4f) {
         return matrix4f.identity();
      }

      @Override
      public int parts() {
         return 1;
      }

      @Override
      public Matrix4f part(int number, float[] matrix4f, Matrix4f matrix) {
         return matrix.identity();
      }
   };

   public abstract Matrix4f root(float[] out, Matrix4f matrix4f);

   public abstract int parts();

   public abstract Matrix4f part(int number, float[] matrix, Matrix4f matrix4f);

   public static KnifeAssembly folding(final int folding, final int number) {
      return new KnifeAssembly() {
         @Override
         public Matrix4f root(float[] values, Matrix4f matrix4f) {
            return matrix4f.identity();
         }

         @Override
         public int parts() {
            return folding;
         }

         @Override
         public Matrix4f part(int partNumber, float[] matrix4f, Matrix4f matrix) {
            return partNumber == number ? matrix.rotationZ((float)Math.toRadians(matrix4f[15])) : matrix.identity();
         }
      };
   }

   public static KnifeAssembly butterfly(final float leftX, final float leftY, final float rightX, final float rightY) {
      return new KnifeAssembly() {
         @Override
         public Matrix4f root(float[] pose, Matrix4f matrix4f) {
            boolean rightSide = pose[17] > 0.5F;
            return hinge(rightSide ? rightX : leftX, rightSide ? rightY : leftY, rightSide ? pose[16] : pose[15], matrix4f).invertAffine();
         }

         @Override
         public int parts() {
            return 3;
         }

         @Override
         public Matrix4f part(int number, float[] pose, Matrix4f matrix) {
            return switch (number) {
               case 1 -> hinge(leftX, leftY, pose[15], matrix);
               case 2 -> hinge(rightX, rightY, pose[16], matrix);
               default -> matrix.identity();
            };
         }

         private static Matrix4f hinge(float pivotX, float pivotY, float degrees, Matrix4f matrix) {
            return matrix.translation(pivotX, pivotY, 0.0F).rotateZ((float)Math.toRadians(degrees)).translate(-pivotX, -pivotY, 0.0F);
         }
      };
   }
}
