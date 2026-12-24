package dev.koth.visuals.packages.client.bokeh;


final class BokehMath {
   static final float REFERENCE_FOCAL = 1.428F;

   private BokehMath() {
   }

   static float maxBlur(int textureHeight) {
      return 0.036F * textureHeight;
   }

   static float focalPixels(int textureHeight, float focal) {
      return textureHeight * 0.5F * 1.428F * (float)Math.sqrt(Math.max(focal, 0.05F) / 1.428F);
   }

   static float aperture(float blur) {
      return 0.03F + 0.3F * (float)Math.pow(Math.max(blur, 0.0F), 1.6);
   }

   static float autoScale(float blur, int textureHeight, float focal) {
      return 0.5F * aperture(blur) * focalPixels(textureHeight, focal);
   }

   static float distanceBlur(float blur, int textureHeight) {
      return maxBlur(textureHeight) * (0.15F + 0.55F * blur);
   }

   static float tiltBlur(float blur, int textureHeight) {
      return maxBlur(textureHeight) * (0.35F + 0.65F * blur);
   }

   static int gridFactor(int textureHeight) {
      return Math.clamp((long)Math.round(textureHeight / 520.0F), 2, 4);
   }

   static float coc(float aperture, float focalLength, float distance, float scale, float coc) {
      float otherCoc = aperture * (focalLength - 1.0F / distance);
      if (otherCoc < 0.0F) {
         otherCoc *= scale;
      }

      return Math.clamp(otherCoc, -coc, coc);
   }
}
