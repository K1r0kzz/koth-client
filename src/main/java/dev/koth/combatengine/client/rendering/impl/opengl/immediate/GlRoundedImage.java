package dev.koth.combatengine.client.rendering.impl.opengl.immediate;

public final class GlRoundedImage {
   private static final int CORNER_SEGMENTS = 6;

   private GlRoundedImage() {
   }

   public static float[] vertices(float x, float y, float width, float height, float radius) {
      float r = Math.max(0.0F, Math.min(Math.min(width, height) * 0.5F, radius));
      float centerX = x + width * 0.5F;
      float centerY = y + height * 0.5F;
      int points = 28;
      float[] out = new float[(points + 2) * 2];
      out[0] = centerX;
      out[1] = centerY;
      int cursor = 2;
      float[][] corners = new float[][]{
         {x + width - r, y + r, -90.0F}, {x + width - r, y + height - r, 0.0F}, {x + r, y + height - r, 90.0F}, {x + r, y + r, 180.0F}
      };

      for (float[] corner : corners) {
         for (int step = 0; step <= 6; step++) {
            double angle = Math.toRadians(corner[2] + step * 15.0);
            out[cursor++] = corner[0] + (float)Math.cos(angle) * r;
            out[cursor++] = corner[1] + (float)Math.sin(angle) * r;
         }
      }

      return out;
   }

   public static int triangleCount(float radius) {
      return radius <= 0.0F ? 2 : 28;
   }
}
