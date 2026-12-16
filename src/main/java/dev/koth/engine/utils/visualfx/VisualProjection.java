package dev.koth.engine.utils.visualfx;

import org.joml.Matrix4f;

public final class VisualProjection {
   private static final Matrix4f WORLD = new Matrix4f();
   private static boolean captured;

   public static void beginFrame() {
      captured = false;
   }

   public static void capture(Matrix4f view, Matrix4f perspective) {
      WORLD.set(perspective).mul(view);
      captured = true;
   }

   public static boolean copyWorldMatrix(Matrix4f target) {
      if (!captured) {
         return false;
      } else {
         target.set(WORLD);
         return true;
      }
   }

   private VisualProjection() {
   }
}
