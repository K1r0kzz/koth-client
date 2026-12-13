// Adapted from the KOTH Sky implementation for Fabric 1.21.11.
package dev.koth.module.visual.sky;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.mojang.blaze3d.buffers.Std140Builder;
import java.util.Arrays;

public final class SkyAppearanceTransition {
   private static final float MIN_VISIBLE_CHROMA = 0.02F;
   private static final float MIN_BASE_CHROMA = 0.02F;
   private static final int COLOR_CACHE_SIZE = 64;
   private static final int CACHE_KEY_PRESENT_BIT = 0x01000000;
   private static final int RGB_COLOR_MASK = 0x00FFFFFF;
   private static final int ALPHA_MASK = 0xFF000000;

   private final float[] baseColorLab = new float[3];
   private final float[] targetColorLab = new float[3];
   private SkyColorVariation activeVariation;
   private float currentLightness;
   private float currentChroma;
   private float currentHueDegrees;
   private float transitionProgress;
   private boolean initialized;
   private float hueOffsetDegrees;
   private float chromaScale;
   private float lightnessOffset;
   private float hueSpread;
   private float neutralChroma;
   private float hueDegrees;
   private float hueCorrectionFactor;
   private int generationCount;
   private final int[] cachedColorKeys = new int[COLOR_CACHE_SIZE];
   private final int[] cachedTransformedColors = new int[COLOR_CACHE_SIZE];

   public void follow(SkyAppearancePreset preset, float delta) {
      KothSky.Colours colors = KothSky.colours(preset);
      SkyColorVariation variation = preset == SkyAppearancePreset.GALAXY
         ? SkyPresetCatalog.byName(KothSky.palette()).colorVariation
         : preset.colorVariation;
      update(variation, !colors.original(), colors.colour(), delta);
   }

   public void followPicture(SkyAppearancePreset preset, float delta) {
      KothSky.Colours colors = KothSky.colours(preset);
      SkyColorVariation variation = preset == SkyAppearancePreset.GALAXY
         ? SkyPresetCatalog.SIGNATURE.colorVariation
         : preset.colorVariation;
      update(variation, !colors.original(), colors.colour(), delta);
   }

   private void update(SkyColorVariation variation, boolean hasCustomColor, int targetArgb, float delta) {
      boolean variationChanged = variation != this.activeVariation;
      if (variationChanged) {
         this.activeVariation = variation;
         rgbToOklab(variation.key(), this.baseColorLab);
      }

      rgbToOklab(targetArgb, this.targetColorLab);
      float previousLightness = this.currentLightness;
      float previousChroma = this.currentChroma;
      float previousHueDegrees = this.currentHueDegrees;
      float previousProgress = this.transitionProgress;

      boolean animateTransition = this.initialized && delta < 1.0F && (!hasCustomColor || this.transitionProgress > 0.001F);
      if (!animateTransition) {
         this.currentLightness = this.targetColorLab[0];
         this.currentChroma = this.targetColorLab[1];
         if (this.targetColorLab[1] >= MIN_VISIBLE_CHROMA || !this.initialized) {
            this.currentHueDegrees = this.targetColorLab[2];
         }
      } else if (hasCustomColor) {
         this.currentLightness += (this.targetColorLab[0] - this.currentLightness) * delta;
         this.currentChroma += (this.targetColorLab[1] - this.currentChroma) * delta;
         if (this.targetColorLab[1] >= MIN_VISIBLE_CHROMA) {
            this.currentHueDegrees = previousChroma < MIN_VISIBLE_CHROMA
               ? this.targetColorLab[2]
               : normalizeHueDegrees(
                  this.currentHueDegrees + shortestHueDelta(this.targetColorLab[2] - this.currentHueDegrees) * delta
               );
         }

         if (Math.abs(this.targetColorLab[0] - this.currentLightness) < 1.0E-4F
            && Math.abs(this.targetColorLab[1] - this.currentChroma) < 1.0E-4F
            && Math.abs(shortestHueDelta(this.targetColorLab[2] - this.currentHueDegrees)) < 0.05F) {
            this.currentLightness = this.targetColorLab[0];
            this.currentChroma = this.targetColorLab[1];
            if (this.targetColorLab[1] >= MIN_VISIBLE_CHROMA) {
               this.currentHueDegrees = this.targetColorLab[2];
            }
         }
      }

      float targetProgress = hasCustomColor ? 1.0F : 0.0F;
      if (delta < 1.0F && Math.abs(targetProgress - this.transitionProgress) >= 1.0E-4F) {
         this.transitionProgress += (targetProgress - this.transitionProgress) * delta;
      } else {
         this.transitionProgress = targetProgress;
      }
      this.initialized = true;

      if (!variationChanged
         && previousLightness == this.currentLightness
         && previousChroma == this.currentChroma
         && previousHueDegrees == this.currentHueDegrees
         && previousProgress == this.transitionProgress) {
         return;
      }

      updateDerivedParameters();
   }

   private void updateDerivedParameters() {
      this.hueOffsetDegrees = shortestHueDelta(this.currentHueDegrees - this.baseColorLab[2]);
      float baseChroma = Math.max(this.baseColorLab[1], MIN_BASE_CHROMA);
      float minimumChromaScale = this.activeVariation.floor() * smoothstep(0.03F, 0.08F, this.currentChroma);
      this.chromaScale = Math.min(Math.max(this.currentChroma / baseChroma, minimumChromaScale), this.activeVariation.cap());
      this.lightnessOffset = Math.clamp(
         this.currentLightness - this.baseColorLab[0], -this.activeVariation.darker(), this.activeVariation.lighter()
      );
      this.hueSpread = 1.0F - (1.0F - this.activeVariation.spread())
         * smoothstep(15.0F, 75.0F, Math.abs(this.hueOffsetDegrees));
      this.neutralChroma = this.currentChroma * this.activeVariation.greys();
      this.hueDegrees = normalizeHueDegrees(this.currentHueDegrees);
      this.hueCorrectionFactor = hueCorrectionStrength(this.hueDegrees);
      this.generationCount++;
      Arrays.fill(this.cachedColorKeys, 0);
   }

   public boolean original() {
      return this.transitionProgress <= 0.0F;
   }

   public int generation() {
      return this.generationCount;
   }

   public void write(Std140Builder builder) {
      builder.putVec4((float)Math.toRadians(this.hueOffsetDegrees), this.chromaScale, this.lightnessOffset, this.hueSpread)
         .putVec4(
            this.neutralChroma,
            this.transitionProgress,
            (float)Math.toRadians(this.baseColorLab[2]),
            this.hueCorrectionFactor
         );
   }

   public int carry(int argbColor) {
      if (this.transitionProgress <= 0.0F) {
         return argbColor;
      }

      int rgbColor = argbColor & RGB_COLOR_MASK;
      int cacheIndex = rgbColor * -1640531535 >>> 26;
      if (this.cachedColorKeys[cacheIndex] == (rgbColor | CACHE_KEY_PRESENT_BIT)) {
         return argbColor & ALPHA_MASK | this.cachedTransformedColors[cacheIndex];
      }

      int transformedColor = transformColor(rgbColor);
      this.cachedTransformedColors[cacheIndex] = transformedColor;
      this.cachedColorKeys[cacheIndex] = rgbColor | CACHE_KEY_PRESENT_BIT;
      return argbColor & ALPHA_MASK | transformedColor;
   }

   private int transformColor(int rgbColor) {
      double[] lab = rgbToOklab(rgbColor);
      double sourceChroma = Math.hypot(lab[1], lab[2]);
      double baseHueRadians = Math.toRadians(this.baseColorLab[2]);
      double sourceHueRadians = sourceChroma > 1.0E-5 ? Math.atan2(lab[2], lab[1]) : baseHueRadians;
      double chromaPresence = smoothstep(0.02F, 0.08F, (float)sourceChroma);
      double upperChromaScale = Math.min(this.chromaScale, 1.15);
      double adjustedChromaScale = upperChromaScale + (this.chromaScale - upperChromaScale) * chromaPresence;
      double hueRotation = wrapRadians(sourceHueRadians - baseHueRadians) * this.hueSpread;
      if (hueRotation > 0.0) {
         hueRotation *= 1.0 - 0.75 * this.hueCorrectionFactor;
      }

      double targetHueRadians = baseHueRadians + Math.toRadians(this.hueOffsetDegrees);
      double neutralBlend = smoothstep(0.12F, 0.6F, (float)lab[0])
         * (1.0 - 0.55 * smoothstep(0.8F, 1.0F, (float)lab[0]));
      double transformedA = Math.cos(targetHueRadians + hueRotation) * sourceChroma * adjustedChromaScale
         + Math.cos(targetHueRadians) * this.neutralChroma * neutralBlend;
      double transformedB = Math.sin(targetHueRadians + hueRotation) * sourceChroma * adjustedChromaScale
         + Math.sin(targetHueRadians) * this.neutralChroma * neutralBlend;
      double transformedLightness = Math.clamp(
         lab[0] + this.lightnessOffset * smoothstep(0.25F, 0.5F, (float)lab[0]), 0.0, 1.0
      );
      double transformedChroma = Math.hypot(transformedA, transformedB);
      double transformedHueRadians = transformedChroma > 1.0E-5 ? Math.atan2(transformedB, transformedA) : targetHueRadians;
      double warmHueCorrection = Math.toRadians(30.0)
         * hueCorrectionStrength((float)Math.toDegrees(transformedHueRadians))
         * (1.0 - smoothstep(0.55F, 0.85F, (float)transformedLightness));
      transformedHueRadians -= warmHueCorrection;

      int transformedColor = oklabToRgb(transformedLightness, transformedChroma, transformedHueRadians);
      if (this.transitionProgress >= 1.0F) {
         return transformedColor;
      }

      return blendRgb(rgbColor, transformedColor, this.transitionProgress);
   }

   private static void rgbToOklab(int rgbColor, float[] output) {
      double[] lab = rgbToOklab(rgbColor);
      output[0] = (float)lab[0];
      output[1] = (float)Math.hypot(lab[1], lab[2]);
      double hueDegrees = Math.toDegrees(Math.atan2(lab[2], lab[1]));
      output[2] = (float)(hueDegrees < 0.0 ? hueDegrees + 360.0 : hueDegrees);
   }

   private static double[] rgbToOklab(int rgbColor) {
      double red = srgbToLinear((rgbColor >> 16 & 0xFF) / 255.0);
      double green = srgbToLinear((rgbColor >> 8 & 0xFF) / 255.0);
      double blue = srgbToLinear((rgbColor & 0xFF) / 255.0);
      double l = Math.cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue);
      double m = Math.cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue);
      double s = Math.cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue);
      return new double[] {
         0.2104542553 * l + 0.793617785 * m - 0.0040720468 * s,
         1.9779984951 * l - 2.428592205 * m + 0.4505937099 * s,
         0.0259040371 * l + 0.7827717662 * m - 0.808675766 * s
      };
   }

   private static int oklabToRgb(double lightness, double chroma, double hueRadians) {
      double cosHue = Math.cos(hueRadians);
      double sinHue = Math.sin(hueRadians);
      double a = chroma * cosHue;
      double b = chroma * sinHue;
      double[] linearRgb = new double[3];
      if (!writeLinearRgb(lightness, a, b, linearRgb)) {
         double minimumChroma = 0.0;
         double maximumChroma = chroma;
         for (int iteration = 0; iteration < 16; iteration++) {
            double testedChroma = (minimumChroma + maximumChroma) * 0.5;
            if (writeLinearRgb(lightness, testedChroma * cosHue, testedChroma * sinHue, linearRgb)) {
               minimumChroma = testedChroma;
            } else {
               maximumChroma = testedChroma;
            }
         }
         writeLinearRgb(lightness, minimumChroma * cosHue, minimumChroma * sinHue, linearRgb);
      }

      return linearToSrgbByte(linearRgb[0]) << 16
         | linearToSrgbByte(linearRgb[1]) << 8
         | linearToSrgbByte(linearRgb[2]);
   }

   private static boolean writeLinearRgb(double lightness, double a, double b, double[] output) {
      double l = lightness + 0.3963377774 * a + 0.2158037573 * b;
      double m = lightness - 0.1055613458 * a - 0.0638541728 * b;
      double s = lightness - 0.0894841775 * a - 1.291485548 * b;
      l *= l * l;
      m *= m * m;
      s *= s * s;
      output[0] = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s;
      output[1] = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s;
      output[2] = -0.0041960863 * l - 0.7034186147 * m + 1.707614701 * s;
      return isWithinDisplayGamut(output[0]) && isWithinDisplayGamut(output[1]) && isWithinDisplayGamut(output[2]);
   }

   private static boolean isWithinDisplayGamut(double linearChannel) {
      return linearChannel >= -1.0E-4 && linearChannel <= 1.0001;
   }

   private static int linearToSrgbByte(double linearChannel) {
      double clampedLinear = Math.clamp(linearChannel, 0.0, 1.0);
      double srgb = clampedLinear <= 0.0031308
         ? clampedLinear * 12.92
         : 1.055 * Math.pow(clampedLinear, 0.4166666666666667) - 0.055;
      return (int)Math.round(Math.clamp(srgb, 0.0, 1.0) * 255.0);
   }

   private static double srgbToLinear(double channel) {
      return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
   }

   private static float normalizeHueDegrees(float hueDegrees) {
      return (hueDegrees % 360.0F + 360.0F) % 360.0F;
   }

   private static float shortestHueDelta(float hueDelta) {
      return (hueDelta % 360.0F + 540.0F) % 360.0F - 180.0F;
   }

   private static double wrapRadians(double radians) {
      return radians - Math.PI * 2.0 * Math.floor((radians + Math.PI) / (Math.PI * 2.0));
   }

   private static float smoothstep(float edge0, float edge1, float value) {
      float amount = Math.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
      return amount * amount * (3.0F - 2.0F * amount);
   }

   private static float hueCorrectionStrength(float hueDegrees) {
      float normalizedHue = normalizeHueDegrees(hueDegrees);
      return smoothstep(50.0F, 80.0F, normalizedHue)
         * (1.0F - smoothstep(105.0F, 125.0F, normalizedHue));
   }

   private static int blendRgb(int fromRgb, int toRgb, float amount) {
      int blended = 0;
      for (int shift = 16; shift >= 0; shift -= 8) {
         float fromChannel = fromRgb >> shift & 0xFF;
         float toChannel = toRgb >> shift & 0xFF;
         blended |= Math.round(fromChannel + (toChannel - fromChannel) * amount) << shift;
      }
      return blended;
   }

   public record SkyColorVariation(
      int key, float spread, float floor, float cap, float greys, float darker, float lighter
   ) {
   }
}
