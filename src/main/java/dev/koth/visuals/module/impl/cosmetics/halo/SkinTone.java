package dev.koth.visuals.module.impl.cosmetics.halo;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.cosmetics.skins3d.SkinPreset;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import dev.koth.visuals.annotations.Nullable;

final class SkinTone {
   private static final Map<Identifier, Integer> TONES = new ConcurrentHashMap<>();
   private static final int NONE = 0;
   private static final int READING = 1;
   private static final int[][] REGIONS = new int[][]{
      {8, 0, 16, 8, 15},
      {0, 8, 8, 12, 10},
      {16, 8, 24, 12, 10},
      {24, 8, 32, 16, 12},
      {8, 8, 16, 10, 8},
      {32, 0, 64, 16, 16},
      {20, 20, 28, 32, 12},
      {20, 36, 28, 48, 12},
      {44, 20, 48, 32, 6},
      {44, 36, 48, 48, 6},
      {36, 52, 40, 64, 6},
      {52, 52, 56, 64, 6},
      {4, 20, 8, 32, 5},
      {4, 36, 8, 48, 5},
      {20, 52, 24, 64, 5},
      {4, 52, 8, 64, 5}
   };
   private static final boolean[] BARE = new boolean[]{
      false, false, false, false, true, false, false, false, true, false, true, false, false, false, false, false
   };

   private SkinTone() {
   }

   static int of(Identifier texturePath) {
      SkinPreset preset = ModuleManager.SKINS_3D.enabled() ? ModuleManager.SKINS_3D.preset() : SkinPreset.OWN;
      if (preset != SkinPreset.OWN) {
         return soften(preset.accent);
      } else {
         Integer number = TONES.get(texturePath);
         if (number != null) {
            return number == 1 ? 0 : number;
         } else {
            TONES.put(texturePath, 1);
            start(texturePath);
            return 0;
         }
      }
   }

   private static void start(Identifier texturePath) {
      AbstractTexture texture;
      try {
         texture = MinecraftClient.getInstance().getTextureManager().getTexture(texturePath);
      } catch (RuntimeException exception) {
         TONES.put(texturePath, 0);
         return;
      }

      int[] copyPixelsArgb = null;
      if (texture instanceof NativeImageBackedTexture nativeImageBackedTexture) {
         NativeImage image = nativeImageBackedTexture.getImage();
         if (image != null && image.getWidth() == 64 && image.getHeight() == 64) {
            copyPixelsArgb = image.copyPixelsArgb();
         }
      }

      int[] startCopyPixelsArgb = copyPixelsArgb;
      CompletableFuture.<Integer>supplyAsync(() -> analyse(startCopyPixelsArgb != null ? startCopyPixelsArgb : read(texturePath)), Util.getMainWorkerExecutor()).whenComplete((number, error) -> {
         if (error != null) {
            KothBase.LOGGER.debug("Halo: no colour from skin {}: {}", texturePath, error.toString());
         }

         TONES.put(texturePath, number == null ? 0 : number);
      });
   }

   @Nullable
   private static int[] read(Identifier texturePath) {
      Optional optional = MinecraftClient.getInstance().getResourceManager().getResource(texturePath);
      if (optional.isEmpty()) {
         return null;
      } else {
         try {
            int[] copyPixelsArgb;
            try (InputStream inputStream = ((Resource)optional.get()).getInputStream()) {
               NativeImage nativeImage = NativeImage.read(inputStream);

               try {
                  copyPixelsArgb = nativeImage.getWidth() == 64 && nativeImage.getHeight() == 64 ? nativeImage.copyPixelsArgb() : null;
               } catch (Throwable error) {
                  if (nativeImage != null) {
                     try {
                        nativeImage.close();
                     } catch (Throwable readError) {
                        error.addSuppressed(readError);
                     }
                  }

                  throw error;
               }

               if (nativeImage != null) {
                  nativeImage.close();
               }
            }

            return copyPixelsArgb;
         } catch (IOException exception) {
            return null;
         }
      }
   }

   static int analyse(@Nullable int[] copyPixelsArgb) {
      if (copyPixelsArgb != null && copyPixelsArgb.length >= 4096) {
         int binCount = 36;
         float[] weights = new float[binCount];
         float[] sumA = new float[binCount];
         float[] sumB = new float[binCount];
         float[] sumChroma = new float[binCount];
         float[] lab = new float[3];

         for (int i = 0; i < REGIONS.length; i++) {
            int[] region = REGIONS[i];
            float importance = region[4] / 10.0F;

            for (int k = region[1]; k < region[3]; k++) {
               for (int index = region[0]; index < region[2]; index++) {
                  int accent = copyPixelsArgb[k * 64 + index];
                  if (accent >>> 24 >= 128) {
                     oklab(accent, lab);
                     float distance = (float)Math.hypot(lab[1], lab[2]);
                     if (!(distance < 0.035F) && !(lab[0] < 0.2F)) {
                        float degrees = (float)Math.toDegrees(Math.atan2(lab[2], lab[1]));
                        if (degrees < 0.0F) {
                           degrees += 360.0F;
                        }

                        float progress = importance * Math.min(1.0F, (distance - 0.035F) / 0.07F) * (lab[0] > 0.97F ? 0.4F : 1.0F);
                        if (BARE[i] && degrees > 35.0F && degrees < 85.0F && distance < 0.13F) {
                           progress *= 0.15F;
                        }

                        int analyseDegrees = Math.min(binCount - 1, (int)(degrees / (360.0F / binCount)));
                        weights[analyseDegrees] += progress;
                        sumA[analyseDegrees] += lab[1] * progress;
                        sumB[analyseDegrees] += lab[2] * progress;
                        sumChroma[analyseDegrees] += distance * progress;
                     }
                  }
               }
            }
         }

         int best = -1;
         float bestScore = 0.0F;
         float totalWeight = 0.0F;

         for (int j = 0; j < binCount; j++) {
            totalWeight += weights[j];
            float score = weights[j] + 0.6F * (weights[(j + 1) % binCount] + weights[(j + binCount - 1) % binCount]);
            if (score > bestScore) {
               bestScore = score;
               best = j;
            }
         }

         if (best >= 0 && !(totalWeight < 6.0F)) {
            float peakA = 0.0F;
            float peakB = 0.0F;
            float peakChroma = 0.0F;
            float peakWeight = 0.0F;

            for (int analyseValue = -1; analyseValue <= 1; analyseValue++) {
               int otherValue = (best + analyseValue + binCount) % binCount;
               peakA += sumA[otherValue];
               peakB += sumB[otherValue];
               peakChroma += sumChroma[otherValue];
               peakWeight += weights[otherValue];
            }

            float angle = (float)Math.atan2(peakB / peakWeight, peakA / peakWeight);
            float distance = Math.clamp(peakChroma / peakWeight * 0.85F, 0.075F, 0.15F);
            return fromOklch(0.8F, distance, angle);
         } else {
            return 0;
         }
      } else {
         return 0;
      }
   }

   static int soften(int accent) {
      float[] lab = new float[3];
      oklab(accent, lab);
      float distance = (float)Math.hypot(lab[1], lab[2]);
      if (distance < 0.03F) {
         return accent | 0xFF000000;
      } else {
         float angle = (float)Math.atan2(lab[2], lab[1]);
         return fromOklch(Math.clamp(lab[0], 0.74F, 0.84F), Math.clamp(distance * 0.8F, 0.08F, 0.16F), angle);
      }
   }

   private static void oklab(int accent, float[] lab) {
      double linear = linear((accent >>> 16 & 0xFF) / 255.0);
      double oklabLinear = linear((accent >>> 8 & 0xFF) / 255.0);
      double otherLinear = linear((accent & 0xFF) / 255.0);
      double cbrt = Math.cbrt(0.4122214708 * linear + 0.5363325363 * oklabLinear + 0.0514459929 * otherLinear);
      double oklabCbrt = Math.cbrt(0.2119034982 * linear + 0.6806995451 * oklabLinear + 0.1073969566 * otherLinear);
      double otherCbrt = Math.cbrt(0.0883024619 * linear + 0.2817188376 * oklabLinear + 0.6299787005 * otherLinear);
      lab[0] = (float)(0.2104542553 * cbrt + 0.793617785 * oklabCbrt - 0.0040720468 * otherCbrt);
      lab[1] = (float)(1.9779984951 * cbrt - 2.428592205 * oklabCbrt + 0.4505937099 * otherCbrt);
      lab[2] = (float)(0.0259040371 * cbrt + 0.7827717662 * oklabCbrt - 0.808675766 * otherCbrt);
   }

   private static int fromOklch(float lightness, float distance, float atan) {
      for (int i = 0; i < 24; i++) {
         double fromOklchDistance = distance * Math.cos(atan);
         double otherDistance = distance * Math.sin(atan);
         double longCube = lightness + 0.3963377774 * fromOklchDistance + 0.2158037573 * otherDistance;
         double deltaDeltaValue = lightness - 0.1055613458 * fromOklchDistance - 0.0638541728 * otherDistance;
         double deltaDeltaAmount = lightness - 0.0894841775 * fromOklchDistance - 1.291485548 * otherDistance;
         longCube = longCube * longCube * longCube;
         deltaDeltaValue = deltaDeltaValue * deltaDeltaValue * deltaDeltaValue;
         deltaDeltaAmount = deltaDeltaAmount * deltaDeltaAmount * deltaDeltaAmount;
         double fromOklchDeltaDeltaValue = 4.0767416621 * longCube - 3.3077115913 * deltaDeltaValue + 0.2309699292 * deltaDeltaAmount;
         double otherDeltaDeltaValue = -1.2684380046 * longCube + 2.6097574011 * deltaDeltaValue - 0.3413193965 * deltaDeltaAmount;
         double nextDeltaDeltaValue = -0.0041960863 * longCube - 0.7034186147 * deltaDeltaValue + 1.707614701 * deltaDeltaAmount;
         if (fromOklchDeltaDeltaValue >= -1.0E-4 && fromOklchDeltaDeltaValue <= 1.0001 && otherDeltaDeltaValue >= -1.0E-4 && otherDeltaDeltaValue <= 1.0001 && nextDeltaDeltaValue >= -1.0E-4 && nextDeltaDeltaValue <= 1.0001 || i == 23) {
            return 0xFF000000 | channel(fromOklchDeltaDeltaValue) << 16 | channel(otherDeltaDeltaValue) << 8 | channel(nextDeltaDeltaValue);
         }

         distance *= 0.9F;
      }

      return -1;
   }

   private static double linear(double channelValue) {
      return channelValue <= 0.04045 ? channelValue / 12.92 : Math.pow((channelValue + 0.055) / 1.055, 2.4);
   }

   private static int channel(double deltaDeltaValue) {
      double clamped = Math.clamp(deltaDeltaValue, 0.0, 1.0);
      double channelDeltaDeltaValue = clamped <= 0.0031308 ? clamped * 12.92 : 1.055 * Math.pow(clamped, 0.4166666666666667) - 0.055;
      return (int)Math.round(Math.clamp(channelDeltaDeltaValue, 0.0, 1.0) * 255.0);
   }
}
