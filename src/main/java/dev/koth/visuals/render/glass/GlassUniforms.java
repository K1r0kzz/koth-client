package dev.koth.visuals.render.glass;

import org.joml.Matrix4f;
import org.joml.Vector3f;

final class GlassUniforms {
   boolean hand;
   final Matrix4f model = new Matrix4f();
   final Matrix4f clip = new Matrix4f();
   final Matrix4f inverse = new Matrix4f();
   final Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
   final Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F);
   final Vector3f key = new Vector3f();
   final Vector3f fill = new Vector3f();
   final Vector3f sun = new Vector3f(0.0F, 1.0F, 0.0F);
   float sunStrength;
   final float[] sunColor = new float[]{1.0F, 1.0F, 1.0F};
   final float[] sky = new float[3];
   final float[] horizon = new float[3];
   float daylight;
   float studio = 1.0F;
   float travel;
   float time;
   float sweep = -1.0F;
   final float[] tint = new float[]{1.0F, 1.0F, 1.0F};
   float frost;
   float glow;
   float shimmer;
   float[] bodies = new float[8];
   int bodyCount;

   void look(float[] tint, float frost, float glow, float shimmer) {
      System.arraycopy(tint, 0, this.tint, 0, 3);
      this.frost = frost;
      this.glow = glow;
      this.shimmer = shimmer;
   }
}
