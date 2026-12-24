package dev.koth.visuals.module.impl.cosmetics.wings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.stream.IntStream;

final class WingAtlas {
   static final int WIDTH = 2048;
   static final int HEIGHT = 1024;
   static final int GLOW_WIDTH = 1024;
   static final int GLOW_HEIGHT = 512;
   static final int GLOW_EDGE = 0;
   static final int GLOW_FLAME = 1;
   static final int GLOW_TIP = 2;
   static final int GLOW_SOFT = 3;
   static final WingAtlas.AtlasSprite SERAPH_PRIMARY = new WingAtlas.AtlasSprite(0, 0, 128, 512);
   static final WingAtlas.AtlasSprite SERAPH_SECONDARY = new WingAtlas.AtlasSprite(128, 0, 128, 512);
   static final WingAtlas.AtlasSprite SERAPH_COVERT = new WingAtlas.AtlasSprite(256, 0, 128, 256);
   static final WingAtlas.AtlasSprite SERAPH_DOWN = new WingAtlas.AtlasSprite(256, 256, 128, 256);
   static final WingAtlas.AtlasSprite RAVEN_PRIMARY = new WingAtlas.AtlasSprite(384, 0, 128, 512);
   static final WingAtlas.AtlasSprite RAVEN_SECONDARY = new WingAtlas.AtlasSprite(512, 0, 128, 512);
   static final WingAtlas.AtlasSprite RAVEN_COVERT = new WingAtlas.AtlasSprite(640, 0, 128, 256);
   static final WingAtlas.AtlasSprite RAVEN_DOWN = new WingAtlas.AtlasSprite(640, 256, 128, 256);
   static final WingAtlas.AtlasSprite PHOENIX_PRIMARY = new WingAtlas.AtlasSprite(768, 0, 128, 512);
   static final WingAtlas.AtlasSprite PHOENIX_SECONDARY = new WingAtlas.AtlasSprite(896, 0, 128, 512);
   static final WingAtlas.AtlasSprite PHOENIX_COVERT = new WingAtlas.AtlasSprite(1024, 0, 128, 256);
   static final WingAtlas.AtlasSprite PHOENIX_DOWN = new WingAtlas.AtlasSprite(1024, 256, 128, 256);
   static final WingAtlas.AtlasSprite CLAW = new WingAtlas.AtlasSprite(1152, 0, 128, 256);
   static final WingAtlas.AtlasSprite EMBER = new WingAtlas.AtlasSprite(1152, 256, 128, 128);
   static final WingAtlas.AtlasSprite DRAGON_SCALE = new WingAtlas.AtlasSprite(1152, 384, 128, 128);
   static final WingAtlas.AtlasSprite SERAPH_TERTIAL = new WingAtlas.AtlasSprite(1280, 0, 128, 512);
   static final WingAtlas.AtlasSprite RAVEN_TERTIAL = new WingAtlas.AtlasSprite(1408, 0, 128, 512);
   static final WingAtlas.AtlasSprite PHOENIX_TERTIAL = new WingAtlas.AtlasSprite(1536, 0, 128, 512);
   static final WingAtlas.AtlasSprite ALULA = new WingAtlas.AtlasSprite(1664, 0, 128, 256);
   static final WingAtlas.AtlasSprite MEMBRANE = new WingAtlas.AtlasSprite(0, 512, 512, 512);
   static final WingAtlas.AtlasSprite FORE = new WingAtlas.AtlasSprite(512, 512, 512, 512);
   static final WingAtlas.AtlasSprite HIND = new WingAtlas.AtlasSprite(1024, 512, 512, 512);
   static final WingAtlas.AtlasSprite FORE_SPOTS = new WingAtlas.AtlasSprite(1536, 512, 256, 256);
   static final WingAtlas.AtlasSprite HIND_SPOTS = new WingAtlas.AtlasSprite(1792, 512, 256, 256);
   static final WingAtlas.AtlasSprite LIMB = new WingAtlas.AtlasSprite(1536, 768, 512, 64);
   static final WingAtlas.AtlasSprite BLANKET = new WingAtlas.AtlasSprite(1536, 832, 512, 128);
   static final WingAtlas.AtlasSprite BONE = new WingAtlas.AtlasSprite(1536, 960, 512, 64);
   static final WingAtlas.AtlasData SERAPH_P = new WingAtlas.AtlasData(
      0.4F, 0.25F, 0.5F, 0.07F, 0.13F, 0.1F, 0.3F, 2.1F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.05F, 0.35F, 0.05F, 0, 11
   );
   static final WingAtlas.AtlasData SERAPH_S = new WingAtlas.AtlasData(
      0.44F, 0.36F, 0.5F, 0.06F, 0.12F, 0.03F, 0.22F, 2.6F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.05F, 0.3F, 0.05F, 0, 23
   );
   static final WingAtlas.AtlasData SERAPH_T = new WingAtlas.AtlasData(
      0.47F, 0.4F, 0.48F, 0.06F, 0.14F, 0.02F, 0.3F, 2.2F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.04F, 0.3F, 0.08F, 0, 37
   );
   static final WingAtlas.AtlasData SERAPH_C = new WingAtlas.AtlasData(
      0.48F, 0.41F, 0.44F, 0.05F, 0.2F, 0.04F, 0.48F, 2.3F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.02F, 0.25F, 0.12F, 0, 41
   );
   static final WingAtlas.AtlasData SERAPH_D = new WingAtlas.AtlasData(
      0.5F, 0.42F, 0.42F, 0.04F, 0.24F, 0.0F, 0.55F, 2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.3F, 0.45F, 0.45F, 3, 53
   );
   static final WingAtlas.AtlasData RAVEN_P = new WingAtlas.AtlasData(
      0.4F, 0.26F, 0.5F, 0.07F, 0.11F, 0.08F, 0.2F, 1.7F, 0.56F, 0.55F, 0.4F, 0.0F, 0.0F, 0.07F, 0.35F, 0.04F, 2, 61
   );
   static final WingAtlas.AtlasData RAVEN_S = new WingAtlas.AtlasData(
      0.44F, 0.36F, 0.5F, 0.06F, 0.12F, 0.04F, 0.24F, 1.8F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.07F, 0.35F, 0.05F, 2, 67
   );
   static final WingAtlas.AtlasData RAVEN_T = new WingAtlas.AtlasData(
      0.46F, 0.4F, 0.48F, 0.06F, 0.13F, 0.04F, 0.3F, 1.8F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.06F, 0.3F, 0.08F, 2, 71
   );
   static final WingAtlas.AtlasData RAVEN_C = new WingAtlas.AtlasData(
      0.48F, 0.41F, 0.44F, 0.05F, 0.2F, 0.06F, 0.45F, 1.9F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.03F, 0.25F, 0.12F, 2, 73
   );
   static final WingAtlas.AtlasData RAVEN_D = new WingAtlas.AtlasData(
      0.5F, 0.42F, 0.42F, 0.04F, 0.24F, 0.0F, 0.55F, 1.9F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.3F, 0.45F, 0.45F, 3, 79
   );
   static final WingAtlas.AtlasData PHOENIX_P = new WingAtlas.AtlasData(
      0.46F, 0.34F, 0.42F, 0.05F, 0.2F, 0.5F, 0.5F, 1.25F, 0.0F, 0.0F, 0.0F, 0.12F, 0.12F, 0.3F, 0.75F, 0.08F, 1, 83
   );
   static final WingAtlas.AtlasData PHOENIX_S = new WingAtlas.AtlasData(
      0.46F, 0.38F, 0.44F, 0.05F, 0.18F, 0.4F, 0.45F, 1.35F, 0.0F, 0.0F, 0.0F, 0.14F, 0.1F, 0.3F, 0.7F, 0.08F, 1, 89
   );
   static final WingAtlas.AtlasData PHOENIX_T = new WingAtlas.AtlasData(
      0.47F, 0.4F, 0.44F, 0.05F, 0.2F, 0.4F, 0.5F, 1.3F, 0.0F, 0.0F, 0.0F, 0.16F, -0.08F, 0.28F, 0.7F, 0.1F, 1, 97
   );
   static final WingAtlas.AtlasData PHOENIX_C = new WingAtlas.AtlasData(
      0.48F, 0.4F, 0.44F, 0.05F, 0.22F, 0.35F, 0.6F, 1.3F, 0.0F, 0.0F, 0.0F, 0.12F, 0.06F, 0.25F, 0.65F, 0.12F, 1, 101
   );
   static final WingAtlas.AtlasData PHOENIX_D = new WingAtlas.AtlasData(
      0.5F, 0.4F, 0.4F, 0.04F, 0.25F, 0.3F, 0.6F, 1.3F, 0.0F, 0.0F, 0.0F, 0.15F, 0.08F, 0.4F, 0.7F, 0.4F, 1, 103
   );
   static final WingAtlas.AtlasData ALULA_F = new WingAtlas.AtlasData(
      0.42F, 0.3F, 0.46F, 0.06F, 0.16F, 0.12F, 0.35F, 1.9F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.3F, 0.06F, 0, 107
   );
   static final float[] D_SHOULDER = new float[]{0.0F, 0.0F};
   static final float[] D_ELBOW = new float[]{7.5F, -1.2F};
   static final float[] D_WRIST = new float[]{16.5F, -3.6F};
   static final float[] D_BODY = new float[]{1.2F, 15.0F};
   static final float[][] D_TIPS = new float[][]{{33.5F, -1.2F}, {30.8F, 10.2F}, {23.8F, 17.6F}, {13.8F, 20.6F}};
   static final float D_MIN_A = -2.5F;
   static final float D_MIN_B = -9.5F;
   static final float D_SIZE = 38.5F;
   static final float D_SCALLOP = 0.17F;
   static final float[][] FORE_POINTS = new float[][]{
      {0.0F, 0.7F},
      {0.2F, -0.9F},
      {2.5F, -3.7F},
      {6.0F, -7.5F},
      {10.0F, -10.7F},
      {12.9F, -12.1F},
      {14.7F, -11.3F},
      {15.1F, -8.7F},
      {14.1F, -4.9F},
      {12.7F, -1.5F},
      {10.9F, 1.2F},
      {7.0F, 2.3F},
      {3.2F, 2.1F},
      {1.0F, 1.5F}
   };
   static final float[][] HIND_POINTS = new float[][]{
      {0.2F, 0.9F},
      {3.8F, 1.6F},
      {8.2F, 2.8F},
      {11.2F, 5.0F},
      {11.9F, 8.2F},
      {10.7F, 11.1F},
      {8.3F, 13.3F},
      {5.2F, 13.7F},
      {3.0F, 11.7F},
      {1.6F, 8.4F},
      {0.6F, 4.6F},
      {0.0F, 2.3F}
   };
   static final float FORE_MIN_A = -1.0F;
   static final float FORE_MIN_B = -13.2F;
   static final float FORE_SIZE = 17.4F;
   static final float HIND_MIN_A = -1.0F;
   static final float HIND_MIN_B = -0.6F;
   static final float HIND_SIZE = 15.4F;
   static final float[] EYE = new float[]{7.4F, 8.4F};
   static final float[][] APEX_SPOTS = new float[][]{{11.3F, -9.4F, 0.62F}, {12.5F, -7.7F, 0.72F}, {12.9F, -5.7F, 0.6F}};
   private static final float[][] FORE_OUTLINE = spline(FORE_POINTS, 96);
   private static final float[][] HIND_OUTLINE = spline(HIND_POINTS, 96);
   private static final float[][] FORE_DOTS = dots(FORE_OUTLINE, 0.3F, 0.8F, 13);
   private static final float[][] HIND_DOTS = dots(HIND_OUTLINE, 0.08F, 0.86F, 11);

   private WingAtlas() {
   }

   static int[][] paint() {
      int[] colorPixels = new int[2097152];
      int[] glowPixels = new int[524288];
      Arrays.fill(colorPixels, 14211288);
      Arrays.fill(glowPixels, 16777215);
      Runnable[] runnables = new Runnable[]{
         () -> feather(colorPixels, glowPixels, SERAPH_PRIMARY, SERAPH_P),
         () -> feather(colorPixels, glowPixels, SERAPH_SECONDARY, SERAPH_S),
         () -> feather(colorPixels, glowPixels, SERAPH_TERTIAL, SERAPH_T),
         () -> feather(colorPixels, glowPixels, SERAPH_COVERT, SERAPH_C),
         () -> feather(colorPixels, glowPixels, SERAPH_DOWN, SERAPH_D),
         () -> feather(colorPixels, glowPixels, RAVEN_PRIMARY, RAVEN_P),
         () -> feather(colorPixels, glowPixels, RAVEN_SECONDARY, RAVEN_S),
         () -> feather(colorPixels, glowPixels, RAVEN_TERTIAL, RAVEN_T),
         () -> feather(colorPixels, glowPixels, RAVEN_COVERT, RAVEN_C),
         () -> feather(colorPixels, glowPixels, RAVEN_DOWN, RAVEN_D),
         () -> feather(colorPixels, glowPixels, PHOENIX_PRIMARY, PHOENIX_P),
         () -> feather(colorPixels, glowPixels, PHOENIX_SECONDARY, PHOENIX_S),
         () -> feather(colorPixels, glowPixels, PHOENIX_TERTIAL, PHOENIX_T),
         () -> feather(colorPixels, glowPixels, PHOENIX_COVERT, PHOENIX_C),
         () -> feather(colorPixels, glowPixels, PHOENIX_DOWN, PHOENIX_D),
         () -> feather(colorPixels, glowPixels, ALULA, ALULA_F),
         () -> claw(colorPixels, glowPixels),
         () -> ember(glowPixels),
         () -> scales(colorPixels, glowPixels, DRAGON_SCALE, 3.2F, 1.0F, false),
         () -> limb(colorPixels, glowPixels),
         () -> scales(colorPixels, glowPixels, BLANKET, 7.5F, 0.9F, true),
         () -> bone(colorPixels, glowPixels),
         () -> membrane(colorPixels, glowPixels),
         () -> butterfly(colorPixels, glowPixels, true),
         () -> butterfly(colorPixels, glowPixels, false)
      };
      IntStream.range(0, runnables.length).parallel().forEach(index -> runnables[index].run());
      return new int[][]{colorPixels, glowPixels};
   }

   private static void vane(WingAtlas.AtlasData params, float rowT, float[] out) {
      float width = 0.0F;
      if (rowT > params.base) {
         float progress = clamp01((rowT - params.base) / params.rise);
         width = (float)Math.sqrt(progress * (2.0F - progress));
         width *= 1.0F - params.taper * smooth(0.1F, 1.0F, rowT);
         float capStart = 1.0F - params.cap;
         if (rowT > capStart) {
            float capT = clamp01((rowT - capStart) / params.cap);
            width *= (float)Math.pow(Math.max(0.0, 1.0 - Math.pow(capT, params.round)), 1.0F / params.round);
         }
      }

      float wave = params.wave == 0.0F ? 0.0F : params.wave * (float)Math.sin(rowT * 19.0F + params.seed) * smooth(0.15F, 0.45F, rowT);
      float outer = params.outer * width * (1.0F + wave);
      float inner = params.inner * width * (1.0F - wave * 0.8F);
      if (params.notch > 0.0F) {
         outer *= 1.0F - params.notchOuter * smooth(params.notch - 0.02F, params.notch + 0.07F, rowT);
         inner *= 1.0F - params.notchInner * smooth(params.notch - 0.08F, params.notch + 0.05F, rowT);
      }

      out[0] = outer;
      out[1] = inner;
      out[2] = params.shaft + params.bend * rowT * rowT;
   }

   private static float barb(float sampleT, float offset, float width, float height, float scale) {
      return (sampleT * height - Math.abs(offset) * width * 1.05F) / scale;
   }

   private static boolean inFeather(WingAtlas.AtlasData params, float sub, float sampleT, float[] widths, float width, float height) {
      if (!(sampleT < 0.012F) && !(sampleT > 0.997F)) {
         float offset = sub - widths[2];
         float shaftHalf = 0.018F * (1.0F - 0.6F * sampleT);
         if (sampleT < params.base + 0.12F && Math.abs(offset) < shaftHalf) {
            return true;
         } else {
            float halfWidth = offset < 0.0F ? widths[0] : widths[1];
            float dist = Math.abs(offset);
            if (dist >= halfWidth) {
               return false;
            } else {
               float norm = dist / halfWidth;
               float scale = height / 64.0F;
               float ridge = barb(sampleT, offset, width, height, scale);
               if (params.splits > 0.0F && sampleT > params.base + 0.08F) {
                  int barbIndex = (int)Math.floor(ridge);
                  int side = offset < 0.0F ? 0 : 1;
                  if (hash(barbIndex * 2 + side, params.seed) < params.splits) {
                     float splitLimit = 1.0F - params.splitDepth * (0.35F + 0.65F * hash(barbIndex * 2 + side, params.seed + 7));
                     if (norm > splitLimit) {
                        float ridgeFrac = Math.abs(fract(ridge) - 0.5F);
                        float splitT = (norm - splitLimit) / Math.max(0.05F, 1.0F - splitLimit);
                        if (ridgeFrac < 0.05F + 0.2F * splitT) {
                           return false;
                        }
                     }
                  }
               }

               if (params.fluff > 0.0F && sampleT < params.base + params.fluff) {
                  float fluffT = (sampleT - params.base) / params.fluff;
                  float grain = hash((int)Math.floor(ridge * 2.3F) * 2 + (offset < 0.0F ? 0 : 1), params.seed + 13);
                  if (norm > 0.45F + 0.55F * fluffT + 0.25F * grain) {
                     return false;
                  }
               }

               return true;
            }
         }
      } else {
         return false;
      }
   }

   private static void feather(int[] colorPixels, int[] glowPixels, WingAtlas.AtlasSprite atlasSprite, WingAtlas.AtlasData params) {
      int width = atlasSprite.w;
      int height = atlasSprite.h;
      float[][] vanes = new float[height * 3][3];

      for (int i = 0; i < vanes.length; i++) {
         float featherHeight = 1.0F - (i + 0.5F) / (height * 3.0F);
         vane(params, featherHeight, vanes[i]);
      }

      float[] vaneMid = new float[3];
      float[] vaneHigh = new float[3];
      float[] vaneLow = new float[3];

      for (int j = 0; j < height; j++) {
         float rowT = 1.0F - (j + 0.5F) / height;
         vane(params, rowT, vaneMid);
         vane(params, Math.min(1.0F, rowT + 0.004F), vaneHigh);
         vane(params, Math.max(0.0F, rowT - 0.004F), vaneLow);

         for (int k = 0; k < width; k++) {
            float featherWidth = (k + 0.5F) / width;
            int hits = 0;

            for (int index = 0; index < 3; index++) {
               float[] vaneSample = vanes[j * 3 + index];
               float sampleT = 1.0F - (j * 3 + index + 0.5F) / (height * 3.0F);

               for (int sub = 0; sub < 3; sub++) {
                  if (inFeather(params, (k + (sub + 0.5F) / 3.0F) / width, sampleT, vaneSample, width, height)) {
                     hits++;
                  }
               }
            }

            float coverage = hits / 9.0F;
            float offset = featherWidth - vaneMid[2];
            float halfWidth = Math.max(1.0E-4F, offset < 0.0F ? vaneMid[0] : vaneMid[1]);
            float dist = Math.abs(offset);
            float edgeT = Math.min(1.0F, dist / halfWidth);
            int side = offset < 0.0F ? 0 : 1;
            float slope = (vaneHigh[side] - vaneLow[side]) / 0.008F * width / height;
            float edgeDist = (halfWidth - dist) * width / (float)Math.sqrt(1.0F + slope * slope);
            float ridge = barb(rowT, offset, width, height, height / 64.0F);
            float scallop = 0.5F + 0.5F * (float)Math.cos((Math.PI * 2) * ridge);
            scallop *= scallop;
            scallop *= scallop;
            float shade = 0.93F + 0.045F * (float)Math.sin(Math.PI * edgeT) - 0.07F * edgeT * edgeT * edgeT - 0.05F * scallop;
            shade -= 0.075F * (1.0F - smooth(0.0F, 2.4F, edgeDist));
            float shaftHalf = 0.024F - 0.016F * rowT;
            boolean inShaft = dist < shaftHalf && rowT > 0.01F;
            if (inShaft) {
               float shaftT = dist / shaftHalf;
               shade = 0.99F - 0.22F * shaftT * shaftT;
            }

            if (rowT < params.base + params.fluff) {
               shade = lerp(shade, 0.97F, 0.5F * (1.0F - clamp01((rowT - params.base) / Math.max(0.01F, params.fluff))));
            }

            shade -= 0.035F * smooth(0.86F, 1.0F, rowT);
            put(colorPixels, 2048, atlasSprite.x + k, atlasSprite.y + j, coverage > 0.0F ? shade : 0.85F, coverage);
         }
      }

      int glowWidth = width / 2;
      int glowHeight = height / 2;
      int glowX = atlasSprite.x / 2;
      int glowY = atlasSprite.y / 2;
      float[] glowVane = new float[3];

      for (int row = 0; row < glowHeight; row++) {
         for (int col = 0; col < glowWidth; col++) {
            int glowHits = 0;
            float glowSum = 0.0F;

            for (int subRow = 0; subRow < 2; subRow++) {
               float glowT = 1.0F - (row * 2 + subRow + 0.5F) / height;
               vane(params, glowT, glowVane);

               for (int subCol = 0; subCol < 2; subCol++) {
                  float glowU = (col * 2 + subCol + 0.5F) / width;
                  if (inFeather(params, glowU, glowT, glowVane, width, height)) {
                     glowHits++;
                     float glowOffset = glowU - glowVane[2];
                     float glowHalfWidth = Math.max(1.0E-4F, glowOffset < 0.0F ? glowVane[0] : glowVane[1]);
                     float glowEdgeT = Math.min(1.0F, Math.abs(glowOffset) / glowHalfWidth);
                     float core = Math.abs(glowOffset) < 0.03F ? 1.0F - Math.abs(glowOffset) / 0.03F : 0.0F;

                     float glowValue = switch (params.glow) {
                        case 0 -> 0.18F + 0.95F * (float)Math.pow(smooth(0.45F, 1.0F, glowEdgeT), 1.3) + 0.35F * core;
                        case 1 -> 0.55F + 0.45F * smooth(0.2F, 1.0F, glowEdgeT) + 0.08F * (float)Math.sin(glowT * 40.0F + params.seed);
                        case 2 -> 0.75F * smooth(0.55F, 1.0F, glowEdgeT) * smooth(0.45F, 0.95F, glowT) + 0.15F * core;
                        default -> 0.3F * smooth(0.2F, 1.0F, glowEdgeT);
                     };
                     glowSum += clamp01(glowValue);
                  }
               }
            }

            float glowAlpha = glowHits == 0 ? 0.0F : glowSum / 4.0F;
            put(glowPixels, 1024, glowX + col, glowY + row, 1.0F, glowAlpha);
         }
      }
   }

   private static void scales(int[] colorPixels, int[] glowPixels, WingAtlas.AtlasSprite atlasSprite, float cellW, float cellH, boolean fade) {
      for (int i = 0; i < atlasSprite.h; i++) {
         for (int j = 0; j < atlasSprite.w; j++) {
            float down = (i + 0.5F) / atlasSprite.h;
            float[] cell = scale(j + 0.5F, i + 0.5F, cellW * (fade ? 1.0F + 0.6F * down : 1.0F), cellH);
            float alpha = 1.0F;
            if (fade) {
               float stripeH = cellW * 1.6F * 0.75F;
               float fadeStart = atlasSprite.h - stripeH * 0.55F - stripeH * 0.45F * cell[2];
               alpha = clamp01(fadeStart - i + 0.5F);
            }

            put(colorPixels, 2048, atlasSprite.x + j, atlasSprite.y + i, cell[0], alpha);
         }
      }

      for (int k = 0; k < atlasSprite.h / 2; k++) {
         for (int index = 0; index < atlasSprite.w / 2; index++) {
            float[] glowCell = scale(index * 2 + 1, k * 2 + 1, cellW, cellH);
            put(glowPixels, 1024, atlasSprite.x / 2 + index, atlasSprite.y / 2 + k, 1.0F, 0.08F + 0.5F * glowCell[1]);
         }
      }
   }

   private static float[] scale(float x, float y, float width, float height) {
      float periodX = width * 2.0F * height;
      float periodY = width * 1.6F * 0.75F;
      float row = (float)Math.floor(y / periodY);
      float staggeredX = x / periodX + (((int)row & 1) == 0 ? 0.0F : 0.5F);
      float cellX = fract(staggeredX) - 0.5F;
      float cellY = fract(y / periodY);
      float profile = 1.0F - 4.0F * cellX * cellX;
      float scaleProfile = 0.62F + 0.38F * profile;
      float endCellY = cellY / Math.max(0.2F, scaleProfile);
      float shade = 0.94F - 0.1F * smooth(0.55F, 1.0F, endCellY) + 0.03F * (1.0F - Math.abs(cellX) * 2.0F) - 0.05F * (1.0F - smooth(0.0F, 0.2F, cellY));
      float edge = smooth(0.75F, 1.0F, endCellY) * (endCellY < 1.08F ? 1 : 0);
      return new float[]{shade, edge, profile};
   }

   private static void limb(int[] colorPixels, int[] glowPixels) {
      WingAtlas.AtlasSprite atlasSprite = LIMB;

      for (int i = 0; i < atlasSprite.h; i++) {
         float down = (i + 0.5F) / atlasSprite.h;

         for (int j = 0; j < atlasSprite.w; j++) {
            float[] cell = scale(j + 0.5F, i + 0.5F, 3.6F, 1.0F);
            float shade = cell[0] * (0.92F + 0.08F * (float)Math.sin(Math.PI * down));
            put(colorPixels, 2048, atlasSprite.x + j, atlasSprite.y + i, shade, 1.0F);
         }
      }

      for (int k = 0; k < atlasSprite.h / 2; k++) {
         for (int index = 0; index < atlasSprite.w / 2; index++) {
            float glowV = (k * 2 + 1.0F) / atlasSprite.h;
            put(glowPixels, 1024, atlasSprite.x / 2 + index, atlasSprite.y / 2 + k, 1.0F, 0.25F + 0.45F * (1.0F - Math.abs(glowV - 0.5F) * 2.0F));
         }
      }
   }

   private static void bone(int[] colorPixels, int[] glowPixels) {
      WingAtlas.AtlasSprite atlasSprite = BONE;

      for (int i = 0; i < atlasSprite.h; i++) {
         float down = (i + 0.5F) / atlasSprite.h;

         for (int j = 0; j < atlasSprite.w; j++) {
            float across = (j + 0.5F) / atlasSprite.w;
            float ridge = 0.0F;

            for (float stripe : new float[]{0.22F, 0.5F, 0.74F}) {
               float dist = Math.abs(across - stripe) * 40.0F;
               ridge = Math.max(ridge, (float)Math.exp(-dist * dist));
            }

            float shade = 0.62F + 0.36F * (float)Math.sin(Math.PI * down) - 0.16F * ridge + 0.04F * (noise(j * 0.08F, i * 0.3F, 5) - 0.5F);
            put(colorPixels, 2048, atlasSprite.x + j, atlasSprite.y + i, shade, 1.0F);
         }
      }

      for (int k = 0; k < atlasSprite.h / 2; k++) {
         for (int index = 0; index < atlasSprite.w / 2; index++) {
            put(glowPixels, 1024, atlasSprite.x / 2 + index, atlasSprite.y / 2 + k, 1.0F, 0.0F);
         }
      }
   }

   private static void claw(int[] colorPixels, int[] glowPixels) {
      WingAtlas.AtlasSprite atlasSprite = CLAW;

      for (int i = 0; i < atlasSprite.h; i++) {
         for (int j = 0; j < atlasSprite.w; j++) {
            int hits = 0;

            for (int k = 0; k < 3; k++) {
               for (int index = 0; index < 3; index++) {
                  float sampleV = 1.0F - (i + (k + 0.5F) / 3.0F) / atlasSprite.h;
                  float sampleU = (j + (index + 0.5F) / 3.0F) / atlasSprite.w;
                  float sampleHalf = 0.42F * (float)Math.pow(Math.max(0.0F, 1.0F - sampleV), 0.85);
                  float center = 0.38F + 0.3F * sampleV * sampleV;
                  if (sampleV > 0.02F && Math.abs(sampleU - center) < sampleHalf / 2.0F) {
                     hits++;
                  }
               }
            }

            float x = 1.0F - (i + 0.5F) / atlasSprite.h;
            float across = (j + 0.5F) / atlasSprite.w;
            float halfWidth = Math.max(0.01F, 0.42F * (float)Math.pow(Math.max(0.0F, 1.0F - x), 0.85));
            float offsetT = (across - (0.38F + 0.3F * x * x)) / (halfWidth / 2.0F);
            float shade = 0.97F - 0.25F * offsetT * offsetT - 0.18F * (1.0F - smooth(0.0F, 0.3F, x)) - 0.05F * (0.5F + 0.5F * (float)Math.cos(x * 70.0F));
            put(colorPixels, 2048, atlasSprite.x + j, atlasSprite.y + i, shade, hits / 9.0F);
         }
      }

      for (int row = 0; row < atlasSprite.h / 2; row++) {
         for (int col = 0; col < atlasSprite.w / 2; col++) {
            put(glowPixels, 1024, atlasSprite.x / 2 + col, atlasSprite.y / 2 + row, 1.0F, 0.0F);
         }
      }
   }

   private static void ember(int[] glowPixels) {
      WingAtlas.AtlasSprite atlasSprite = EMBER;

      for (int i = 0; i < atlasSprite.h / 2; i++) {
         for (int j = 0; j < atlasSprite.w / 2; j++) {
            float x = (j + 0.5F) / (atlasSprite.w / 2.0F) * 2.0F - 1.0F;
            float y = (i + 0.5F) / (atlasSprite.h / 2.0F) * 2.0F - 1.0F;
            float dist = (float)Math.sqrt(x * x + y * y);
            float falloff = clamp01(1.0F - dist);
            put(glowPixels, 1024, atlasSprite.x / 2 + j, atlasSprite.y / 2 + i, 1.0F, falloff * falloff * (0.6F + 0.4F * falloff));
         }
      }
   }

   private static void membrane(int[] colorPixels, int[] glowPixels) {
      WingAtlas.AtlasSprite atlasSprite = MEMBRANE;
      float[][] outline = dragonOutline();
      float[][] veins = dragonVeins();

      for (int i = 0; i < 2; i++) {
         int width = i == 0 ? atlasSprite.w : atlasSprite.w / 2;
         int height = i == 0 ? atlasSprite.h : atlasSprite.h / 2;
         int rectX = i == 0 ? atlasSprite.x : atlasSprite.x / 2;
         int rectY = i == 0 ? atlasSprite.y : atlasSprite.y / 2;
         float step = 38.5F / width;

         for (int j = 0; j < height; j++) {
            for (int k = 0; k < width; k++) {
               float x = -2.5F + (k + 0.5F) * step;
               float y = -9.5F + (j + 0.5F) * step;
               float dist = dragonDistance(x, y, outline);
               float coverage = clamp01(0.5F + dist / step);
               if (coverage <= 0.0F) {
                  if (i == 0) {
                     put(colorPixels, 2048, rectX + k, rectY + j, 0.8F, 0.0F);
                  } else {
                     put(glowPixels, 1024, rectX + k, rectY + j, 1.0F, 0.0F);
                  }
               } else {
                  float veinDist = 99.0F;

                  for (float[] vein : veins) {
                     veinDist = Math.min(veinDist, segment(x, y, vein[0], vein[1], vein[2], vein[3]) - vein[4]);
                  }

                  float trailing = trailingDistance(x, y);
                  if (i == 0) {
                     float grain = noise(x * 1.4F, y * 1.4F, 3) * 0.6F + noise(x * 3.1F, y * 3.1F, 4) * 0.4F;
                     float shade = 0.86F + 0.08F * (grain - 0.5F);
                     shade -= 0.025F * (0.5F + 0.5F * (float)Math.sin(trailing * 9.0F));
                     shade -= 0.3F * (1.0F - smooth(0.0F, 0.16F, veinDist));
                     shade += 0.05F * (1.0F - smooth(0.0F, 0.5F, veinDist + 0.1F));
                     shade *= 0.78F + 0.22F * smooth(0.0F, 1.1F, trailing);
                     put(colorPixels, 2048, rectX + k, rectY + j, shade, coverage);
                  } else {
                     float glowShade = 0.9F * (1.0F - smooth(0.0F, 0.42F, veinDist)) + 0.25F * (1.0F - smooth(0.0F, 0.45F, trailing));
                     put(glowPixels, 1024, rectX + k, rectY + j, 1.0F, coverage * clamp01(glowShade));
                  }
               }
            }
         }
      }
   }

   static float[][] dragonOutline() {
      return new float[][]{D_SHOULDER, D_ELBOW, D_WRIST, D_TIPS[0], D_TIPS[1], D_TIPS[2], D_TIPS[3], D_BODY};
   }

   private static float dragonDistance(float x, float y, float[][] outline) {
      float dist = polygonDistance(x, y, outline);

      for (int i = 3; i < 7; i++) {
         float[] a = outline[i];
         float[] nextPoint = outline[(i + 1) % outline.length];
         float[] arc = scallop(a, nextPoint);
         float gap = arc[2] - (float)Math.hypot(x - arc[0], y - arc[1]);
         dist = Math.min(dist, -gap);
      }

      return dist;
   }

   private static float trailingDistance(float x, float y) {
      float best = 99.0F;
      float[][] outline = dragonOutline();

      for (int i = 3; i < 7; i++) {
         float[] arc = scallop(outline[i], outline[(i + 1) % outline.length]);
         best = Math.min(best, Math.abs((float)Math.hypot(x - arc[0], y - arc[1]) - arc[2]));
      }

      return best;
   }

   static float[] scallop(float[] a, float[] b) {
      float midX = (a[0] + b[0]) / 2.0F;
      float midY = (a[1] + b[1]) / 2.0F;
      float dx = b[0] - a[0];
      float dy = b[1] - a[1];
      float len = (float)Math.hypot(dx, dy);
      float bulge = 0.17F * len;
      float radius = (len * len / 4.0F + bulge * bulge) / (2.0F * bulge);
      float nx = dy / len;
      float ny = -dx / len;
      float[] center = new float[]{(D_WRIST[0] + D_SHOULDER[0] + D_TIPS[2][0]) / 3.0F, (D_WRIST[1] + D_SHOULDER[1] + D_TIPS[2][1]) / 3.0F};
      if ((center[0] - midX) * nx + (center[1] - midY) * ny > 0.0F) {
         nx = -nx;
         ny = -ny;
      }

      float offset = radius - bulge;
      return new float[]{midX + nx * offset, midY + ny * offset, radius};
   }

   private static float[][] dragonVeins() {
      ArrayList<float[]> results = new ArrayList<>();
      float[] wrist = D_WRIST;

      for (int i = 0; i < 3; i++) {
         float[] from = D_TIPS[i];
         float[] to = D_TIPS[i + 1];

         for (float along : new float[]{0.3F, 0.62F}) {
            float px = from[0] + (to[0] - from[0]) * along;
            float py = from[1] + (to[1] - from[1]) * along;
            float qx = wrist[0] + (px - wrist[0]) * 0.86F;
            float qy = wrist[1] + (py - wrist[1]) * 0.86F;
            results.add(new float[]{wrist[0] + (px - wrist[0]) * 0.12F, wrist[1] + (py - wrist[1]) * 0.12F, qx, qy, 0.05F});
         }
      }

      for (float alongBone : new float[]{0.25F, 0.5F, 0.75F}) {
         float ex = D_ELBOW[0] + (D_WRIST[0] - D_ELBOW[0]) * alongBone;
         float ey = D_ELBOW[1] + (D_WRIST[1] - D_ELBOW[1]) * alongBone;
         float bx = D_BODY[0] + (D_TIPS[3][0] - D_BODY[0]) * (0.35F + 0.5F * alongBone);
         float by = D_BODY[1] + (D_TIPS[3][1] - D_BODY[1]) * (0.35F + 0.5F * alongBone);
         results.add(new float[]{ex, ey + 0.6F, ex + (bx - ex) * 0.82F, ey + (by - ey) * 0.82F, 0.05F});
      }

      results.add(new float[]{D_SHOULDER[0] + 1.2F, D_SHOULDER[1] + 1.0F, D_BODY[0] + 3.0F, D_BODY[1] - 3.0F, 0.05F});
      return results.toArray(new float[0][]);
   }

   private static void butterfly(int[] colorPixels, int[] glowPixels, boolean fore) {
      WingAtlas.AtlasSprite wingRect = fore ? FORE : HIND;
      WingAtlas.AtlasSprite spotRect = fore ? FORE_SPOTS : HIND_SPOTS;
      float[][] outline = fore ? FORE_OUTLINE : HIND_OUTLINE;
      float minA = fore ? -1.0F : -1.0F;
      float minB = fore ? -13.2F : -0.6F;
      float size = fore ? 17.4F : 15.4F;
      float maxRadius = 0.0F;

      for (float[] point : outline) {
         maxRadius = Math.max(maxRadius, (float)Math.hypot(point[0], point[1]));
      }

      float[][] rayList = rays(outline, fore);

      for (int i = 0; i < 3; i++) {
         WingAtlas.AtlasSprite atlasSprite = i == 2 ? spotRect : wingRect;
         int width = i == 1 ? wingRect.w / 2 : atlasSprite.w;
         int height = i == 1 ? wingRect.h / 2 : atlasSprite.h;
         int wingRectX = i == 1 ? wingRect.x / 2 : atlasSprite.x;
         int wingRectY = i == 1 ? wingRect.y / 2 : atlasSprite.y;
         float step = size / width;

         for (int j = 0; j < height; j++) {
            for (int k = 0; k < width; k++) {
               float px = minA + (k + 0.5F) * step;
               float py = minB + (j + 0.5F) * step;
               float dist = polygonDistance(px, py, outline);
               float coverage = clamp01(0.5F + dist / step);
               float radial = smooth(0.42F, 0.62F, (float)Math.hypot(px, py) / maxRadius);
               float interior = radial * (1.0F - smooth(1.15F, 1.45F, dist));
               float rayDist = 99.0F;

               for (float[] ray : rayList) {
                  rayDist = Math.min(rayDist, segment(px, py, ray[0], ray[1], ray[2], ray[3]) - 0.07F);
               }

               float spotValue = spot(px, py, dist, radial, fore, outline);
               if (i == 0) {
                  float pattern = 0.5F + 0.5F * (float)Math.sin(px * 9.0F) * (float)Math.sin(py * 9.0F);
                  float shade = 0.95F + 0.03F * (pattern - 0.5F);
                  shade = lerp(shade, 0.3F, 1.0F - smooth(0.0F, 0.09F, rayDist));
                  shade = lerp(shade, 0.085F, interior);
                  if (!fore) {
                     float eyeDist = (float)Math.hypot(px - EYE[0], py - EYE[1]);
                     shade = lerp(shade, 0.07F, 1.0F - smooth(1.45F, 1.6F, eyeDist));
                  }

                  put(colorPixels, 2048, wingRectX + k, wingRectY + j, coverage > 0.0F ? shade : 0.9F, coverage);
               } else if (i == 1) {
                  float edge = 1.0F - smooth(0.05F, 0.35F, dist);
                  float glow = Math.max(spotValue, 0.55F * edge * radial) + 0.12F * (1.0F - smooth(0.0F, 0.12F, rayDist)) * (1.0F - interior);
                  put(glowPixels, 1024, wingRectX + k, wingRectY + j, 1.0F, coverage * clamp01(glow));
               } else {
                  put(colorPixels, 2048, wingRectX + k, wingRectY + j, 1.0F, coverage * spotValue);
               }
            }
         }
      }
   }

   private static float spot(float x, float y, float dist, float radial, boolean fore, float[][] outline) {
      float spot = 0.0F;
      float[][] dotList = fore ? FORE_DOTS : HIND_DOTS;

      for (float[] dot : dotList) {
         float dotDist = (float)Math.hypot(x - dot[0], y - dot[1]);
         spot = Math.max(spot, clamp01((dot[2] - dotDist) * 9.0F));
      }

      if (fore) {
         for (float[] apex : APEX_SPOTS) {
            float apexDist = (float)Math.hypot(x - apex[0], y - apex[1]);
            spot = Math.max(spot, clamp01((apex[2] - apexDist) * 10.0F));
         }
      } else {
         float eyeDist = (float)Math.hypot(x - EYE[0], y - EYE[1]);
         spot = Math.max(spot, clamp01((eyeDist - 1.5F) * 12.0F) * clamp01((2.05F - eyeDist) * 12.0F));
         spot = Math.max(spot, clamp01((0.42F - (float)Math.hypot(x - EYE[0] + 0.35F, y - EYE[1] + 0.35F)) * 12.0F));
      }

      return spot;
   }

   private static float[][] dots(float[][] outline, float start, float end, int count) {
      int length = outline.length;
      float centerX = 0.0F;
      float centerY = 0.0F;

      for (float[] point : outline) {
         centerX += point[0] / length;
         centerY += point[1] / length;
      }

      float[][] valuesList = new float[count][];

      for (int i = 0; i < count; i++) {
         float dotsStart = start + (end - start) * (i + 0.5F) / count;
         int index = Math.min(length - 1, Math.round(dotsStart * length));
         float[] basePoint = outline[index];
         float[] next = outline[(index + 1) % length];
         float[] prev = outline[(index - 1 + length) % length];
         float dx = next[0] - prev[0];
         float dy = next[1] - prev[1];
         float len = (float)Math.hypot(dx, dy);
         float nx = -dy / len;
         float ny = dx / len;
         if ((centerX - basePoint[0]) * nx + (centerY - basePoint[1]) * ny < 0.0F) {
            nx = -nx;
            ny = -ny;
         }

         float radius = 0.26F + 0.1F * (float)Math.sin(i * 2.4F);
         valuesList[i] = new float[]{basePoint[0] + nx * 0.72F, basePoint[1] + ny * 0.72F, radius};
      }

      return valuesList;
   }

   private static float[][] rays(float[][] outline, boolean fore) {
      int count = fore ? 9 : 7;
      float[][] valuesList = new float[count + 2][];
      int length = outline.length;
      int startIdx = fore ? length * 18 / 96 : length * 10 / 96;
      int endIdx = fore ? length * 70 / 96 : length * 82 / 96;

      for (int i = 0; i < count; i++) {
         float[] point = outline[startIdx + (endIdx - startIdx) * i / (count - 1)];
         float x = point[0] * 0.18F;
         float y = point[1] * 0.18F + (fore ? -0.1F : 1.4F);
         valuesList[i] = new float[]{x, y, point[0], point[1]};
      }

      float centerX = fore ? 6.5F : 5.0F;
      float centerY = fore ? -4.0F : 5.4F;
      valuesList[count] = new float[]{centerX - 1.3F, centerY - 1.4F, centerX + 1.4F, centerY + 0.9F};
      valuesList[count + 1] = new float[]{fore ? 0.6F : 0.5F, fore ? -0.2F : 1.8F, centerX, centerY};
      return valuesList;
   }

   private static float[][] spline(float[][] points, int count) {
      int length = points.length;
      float[][] valuesList = new float[count][2];

      for (int i = 0; i < count; i++) {
         float pos = (float)(i * length) / count;
         int segmentIndex = (int)Math.floor(pos);
         float deltaPos = pos - segmentIndex;
         float[] point = points[(segmentIndex - 1 + length) % length];
         float[] splinePoint = points[segmentIndex % length];
         float[] otherPoint = points[(segmentIndex + 1) % length];
         float[] nextPoint = points[(segmentIndex + 2) % length];

         for (int j = 0; j < 2; j++) {
            valuesList[i][j] = 0.5F
               * (
                  2.0F * splinePoint[j]
                     + (-point[j] + otherPoint[j]) * deltaPos
                     + (2.0F * point[j] - 5.0F * splinePoint[j] + 4.0F * otherPoint[j] - nextPoint[j]) * deltaPos * deltaPos
                     + (-point[j] + 3.0F * splinePoint[j] - 3.0F * otherPoint[j] + nextPoint[j]) * deltaPos * deltaPos * deltaPos
               );
         }
      }

      return valuesList;
   }

   static float polygonDistance(float x, float y, float[][] polygon) {
      float minDist = Float.MAX_VALUE;
      boolean inside = false;
      int length = polygon.length;
      int current = 0;

      for (int previous = length - 1; current < length; previous = current++) {
         float[] a = polygon[current];
         float[] vertex = polygon[previous];
         minDist = Math.min(minDist, segment(x, y, a[0], a[1], vertex[0], vertex[1]));
         if (a[1] > y != vertex[1] > y && x < (vertex[0] - a[0]) * (y - a[1]) / (vertex[1] - a[1]) + a[0]) {
            inside = !inside;
         }
      }

      return inside ? minDist : -minDist;
   }

   static float segment(float px, float py, float ax, float ay, float bx, float by) {
      float abx = bx - ax;
      float aby = by - ay;
      float lenSq = abx * abx + aby * aby;
      float progress = lenSq == 0.0F ? 0.0F : clamp01(((px - ax) * abx + (py - ay) * aby) / lenSq);
      return (float)Math.hypot(px - ax - abx * progress, py - ay - aby * progress);
   }

   private static void put(int[] pixels, int width, int x, int y, float shade, float alpha) {
      int lum = Math.round(clamp01(shade) * 255.0F);
      int a = Math.round(clamp01(alpha) * 255.0F);
      pixels[y * width + x] = a << 24 | lum << 16 | lum << 8 | lum;
   }

   static int[] halve(int[] src, int width, int height) {
      int halfWidth = Math.max(1, width / 2);
      int halfHeight = Math.max(1, height / 2);
      int[] dest = new int[halfWidth * halfHeight];

      for (int i = 0; i < halfHeight; i++) {
         for (int j = 0; j < halfWidth; j++) {
            int alphaSum = 0;
            int rWeighted = 0;
            int gWeighted = 0;
            int bWeighted = 0;
            int samples = 0;
            int rSum = 0;
            int gSum = 0;
            int bSum = 0;

            for (int k = 0; k < 4; k++) {
               int sx = Math.min(width - 1, j * 2 + (k & 1));
               int sy = Math.min(height - 1, i * 2 + (k >> 1));
               int pixel = src[sy * width + sx];
               int alpha = pixel >>> 24;
               alphaSum += alpha;
               rWeighted += (pixel >> 16 & 0xFF) * alpha;
               gWeighted += (pixel >> 8 & 0xFF) * alpha;
               bWeighted += (pixel & 0xFF) * alpha;
               rSum += pixel >> 16 & 0xFF;
               gSum += pixel >> 8 & 0xFF;
               bSum += pixel & 0xFF;
               samples++;
            }

            int outAlpha = (alphaSum + 2) / 4;
            int outR = alphaSum > 0 ? rWeighted / alphaSum : rSum / samples;
            int outG = alphaSum > 0 ? gWeighted / alphaSum : gSum / samples;
            int outB = alphaSum > 0 ? bWeighted / alphaSum : bSum / samples;
            dest[i * halfWidth + j] = outAlpha << 24 | outR << 16 | outG << 8 | outB;
         }
      }

      return dest;
   }

   static float noise(float x, float y, int seed) {
      int cellX = (int)Math.floor(x);
      int cellY = (int)Math.floor(y);
      float fx = x - cellX;
      float fy = y - cellY;
      fx = fx * fx * (3.0F - 2.0F * fx);
      fy = fy * fy * (3.0F - 2.0F * fy);
      float hash = hash(cellX + cellY * 7919, seed);
      float noiseHash = hash(cellX + 1 + cellY * 7919, seed);
      float otherHash = hash(cellX + (cellY + 1) * 7919, seed);
      float nextHash = hash(cellX + 1 + (cellY + 1) * 7919, seed);
      return lerp(lerp(hash, noiseHash, fx), lerp(otherHash, nextHash, fx), fy);
   }

   static float hash(int x, int seed) {
      int h = x * 668265261 ^ seed * 374761393;
      h ^= h >>> 15;
      h *= -2048144789;
      h ^= h >>> 13;
      h *= -1028477387;
      h ^= h >>> 16;
      return (h & 16777215) / 1.6777216E7F;
   }

   static float fract(float fract) {
      return fract - (float)Math.floor(fract);
   }

   static float clamp01(float progress) {
      return progress < 0.0F ? 0.0F : Math.min(progress, 1.0F);
   }

   static float smooth(float lowerEdge, float upperEdge, float x) {
      float progress = clamp01((x - lowerEdge) / (upperEdge - lowerEdge));
      return progress * progress * (3.0F - 2.0F * progress);
   }

   static float lerp(float a, float hash, float progress) {
      return a + (hash - a) * progress;
   }

   record AtlasData(
      float shaft,
      float outer,
      float inner,
      float base,
      float rise,
      float taper,
      float cap,
      float round,
      float notch,
      float notchOuter,
      float notchInner,
      float wave,
      float bend,
      float splits,
      float splitDepth,
      float fluff,
      int glow,
      int seed
   ) {
   }

   static final class AtlasSprite {
      final int x;
      final int y;
      final int w;
      final int h;
      final float u0;
      final float v0;
      final float u1;
      final float v1;

      AtlasSprite(int x, int y, int width, int height) {
         this.x = x;
         this.y = y;
         this.w = width;
         this.h = height;
         this.u0 = x / 2048.0F;
         this.v0 = y / 1024.0F;
         this.u1 = (x + width) / 2048.0F;
         this.v1 = (y + height) / 1024.0F;
      }

      float u(float fraction) {
         return this.u0 + (this.u1 - this.u0) * fraction;
      }

      float v(float radial) {
         return this.v1 + (this.v0 - this.v1) * radial;
      }

      float vDown(float fraction) {
         return this.v0 + (this.v1 - this.v0) * fraction;
      }
   }
}
