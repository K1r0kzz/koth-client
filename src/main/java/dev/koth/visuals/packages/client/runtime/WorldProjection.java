package dev.koth.visuals.packages.client.runtime;

import dev.koth.visuals.render.Renderer;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.joml.Vector4f;

public final class WorldProjection {
   public static final float DEFAULT_FOCAL = 1.428148F;
   private static final Matrix4f viewProj = new Matrix4f();
   private static final Vector4f clip = new Vector4f();
   private static double camX;
   private static double camY;
   private static double camZ;
   private static float rightX = 1.0F;
   private static float rightZ;
   private static float focal = 1.428148F;
   private static float partialTick;
   private static long frame = -4611686018427387904L;

   private WorldProjection() {
   }

   public static void beginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      viewProj.set(projectionMatrix).mul(viewMatrix);
      focal = Math.abs(projectionMatrix.m11());
      Vec3d cameraPos = camera.getCameraPos();
      camX = cameraPos.x;
      camY = cameraPos.y;
      camZ = cameraPos.z;
      Vector3fc diagonalPlane = camera.getDiagonalPlane();
      float length = (float)Math.sqrt(diagonalPlane.x() * diagonalPlane.x() + diagonalPlane.z() * diagonalPlane.z());
      if (length > 1.0E-4F) {
         rightX = -diagonalPlane.x() / length;
         rightZ = -diagonalPlane.z() / length;
      }

      partialTick = camera.getLastTickProgress();
      frame = Renderer.get().frame();
   }

   public static boolean fresh() {
      return Renderer.get().frame() - frame <= 1L;
   }

   public static boolean project(double dummyPosX, double dummyPosY, double dummyPosZ, float width, float height, float[] screen) {
      clip.set((float)(dummyPosX - camX), (float)(dummyPosY - camY), (float)(dummyPosZ - camZ), 1.0F);
      viewProj.transform(clip);
      if (clip.w <= 0.05F) {
         return false;
      } else {
         screen[0] = (clip.x / clip.w * 0.5F + 0.5F) * width;
         screen[1] = (0.5F - clip.y / clip.w * 0.5F) * height;
         return true;
      }
   }

   public static float distance(double x, double y, double z) {
      double endCamX = x - camX;
      double endCamY = y - camY;
      double endCamZ = z - camZ;
      return (float)Math.sqrt(endCamX * endCamX + endCamY * endCamY + endCamZ * endCamZ);
   }

   public static void across(double x, double z, float[] out) {
      float endCamX = (float)(x - camX);
      float endCamZ = (float)(z - camZ);
      float length = (float)Math.sqrt(endCamX * endCamX + endCamZ * endCamZ);
      if (length < 0.001F) {
         out[0] = rightX;
         out[1] = rightZ;
      } else {
         float thirdCamZ = -endCamZ / length;
         float thirdCamX = endCamX / length;
         boolean negativeCamZ = thirdCamZ * rightX + thirdCamX * rightZ < 0.0F;
         out[0] = negativeCamZ ? -thirdCamZ : thirdCamZ;
         out[1] = negativeCamZ ? -thirdCamX : thirdCamX;
      }
   }

   public static float focal() {
      return focal;
   }

   public static float partialTick() {
      return partialTick;
   }
}
