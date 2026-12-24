package dev.koth.visuals.render.sky;

import com.mojang.blaze3d.buffers.Std140Builder;
import java.util.Arrays;

import dev.koth.visuals.module.impl.render.SkyModule;
public final class SkyTint {
   private static final float GREY = 0.02F;
   private final float[] key = new float[3];
   private final float[] to = new float[3];
   private SkyTint.Design design;
   private float l;
   private float c;
   private float h;
   private float amount;
   private boolean started;
   private float hueTurn;
   private float chromaScale;
   private float lightShift;
   private float spread;
   private float greyChroma;
   private float yellow;
   private int generation;
   private final int[] cacheKeys = new int[64];
   private final int[] cacheValues = new int[64];

   public void follow(SkyModule skyModule, SkyStyle skyStyle, float blend) {
      SkyModule.Colour colour = skyModule.colours.get(skyStyle.ordinal());
      SkyTint.Design design = skyStyle == SkyStyle.GALAXY ? SkyPalette.byName(skyModule.palette.get()).tint : skyStyle.tint;
      this.follow(design, !colour.original(), colour.colour(), blend);
   }

   public void followPicture(SkyModule module, SkyStyle skyStyle, float blend) {
      SkyModule.Colour colour = module.colours.get(skyStyle.ordinal());
      this.follow(skyStyle == SkyStyle.GALAXY ? SkyPalette.KOTH.tint : skyStyle.tint, !colour.original(), colour.colour(), blend);
   }

   private void follow(SkyTint.Design design, boolean tinted, int colour, float blend) {
      boolean changed = false;
      if (design != this.design) {
         this.design = design;
         lch(design.key, this.key);
         changed = true;
      }

      lch(colour, this.to);
      float lastL = this.l;
      float lastC = this.c;
      float lastH = this.h;
      float lastAmount = this.amount;
      if (!this.started || blend >= 1.0F || tinted && this.amount <= 0.001F) {
         this.l = this.to[0];
         this.c = this.to[1];
         if (this.to[1] >= 0.02F || !this.started) {
            this.h = this.to[2];
         }

         this.started = true;
      } else if (tinted) {
         this.l = this.l + (this.to[0] - this.l) * blend;
         this.c = this.c + (this.to[1] - this.c) * blend;
         if (this.to[1] >= 0.02F) {
            this.h = lastC < 0.02F ? this.to[2] : wrap360(this.h + wrap(this.to[2] - this.h) * blend);
         }

         if (Math.abs(this.to[0] - this.l) < 1.0E-4F && Math.abs(this.to[1] - this.c) < 1.0E-4F && Math.abs(wrap(this.to[2] - this.h)) < 0.05F) {
            this.l = this.to[0];
            this.c = this.to[1];
            if (this.to[1] >= 0.02F) {
               this.h = this.to[2];
            }
         }
      }

      float targetAmount = tinted ? 1.0F : 0.0F;
      this.amount = !(blend >= 1.0F) && !(Math.abs(targetAmount - this.amount) < 1.0E-4F) ? this.amount + (targetAmount - this.amount) * blend : targetAmount;
      if (changed || lastL != this.l || lastC != this.c || lastH != this.h || lastAmount != this.amount) {
         this.turn();
      }
   }

   private void turn() {
      SkyTint.Design design = this.design;
      this.hueTurn = wrap(this.h - this.key[2]);
      float chroma = this.c / Math.max(this.key[1], 0.02F);
      this.chromaScale = Math.min(Math.max(chroma, design.floor * smoothstep(0.03F, 0.08F, this.c)), design.cap);
      this.lightShift = Math.clamp(this.l - this.key[0], -design.darker, design.lighter);
      this.spread = 1.0F - (1.0F - design.spread) * smoothstep(15.0F, 75.0F, Math.abs(this.hueTurn));
      this.greyChroma = this.c * design.greys;
      this.yellow = yellow(this.h);
      this.generation++;
      Arrays.fill(this.cacheKeys, 0);
   }

   public boolean original() {
      return this.amount <= 0.0F;
   }

   public int generation() {
      return this.generation;
   }

   void write(Std140Builder putVec) {
      putVec.putVec4((float)Math.toRadians(this.hueTurn), this.chromaScale, this.lightShift, this.spread)
         .putVec4(this.greyChroma, this.amount, (float)Math.toRadians(this.key[2]), this.yellow);
   }

   public int carry(int colour) {
      if (this.amount <= 0.0F) {
         return colour;
      } else {
         int rgb = colour & 16777215;
         int slot = rgb * -1640531535 >>> 26;
         if (this.cacheKeys[slot] == (rgb | 16777216)) {
            return colour & 0xFF000000 | this.cacheValues[slot];
         } else {
            int tinted = this.move(rgb);
            this.cacheValues[slot] = tinted;
            this.cacheKeys[slot] = rgb | 16777216;
            return colour & 0xFF000000 | tinted;
         }
      }
   }

   private int move(int colour) {
      double[] lab = oklab(colour);
      double chroma = Math.hypot(lab[1], lab[2]);
      double baseHue = Math.toRadians(this.key[2]);
      double hue = chroma > 1.0E-5 ? Math.atan2(lab[2], lab[1]) : baseHue;
      double chromaWeight = smoothstep(0.02F, 0.08F, (float)chroma);
      double limitedScale = Math.min((double)this.chromaScale, 1.15);
      double scale = limitedScale + (this.chromaScale - limitedScale) * chromaWeight;
      double hueOffset = wrapRadians(hue - baseHue) * this.spread;
      if (hueOffset > 0.0) {
         hueOffset *= 1.0 - 0.75 * this.yellow;
      }

      double targetHue = baseHue + Math.toRadians(this.hueTurn);
      double greyInfluence = smoothstep(0.12F, 0.6F, (float)lab[0]) * (1.0 - 0.55 * smoothstep(0.8F, 1.0F, (float)lab[0]));
      double outA = Math.cos(targetHue + hueOffset) * chroma * scale + Math.cos(targetHue) * this.greyChroma * greyInfluence;
      double outB = Math.sin(targetHue + hueOffset) * chroma * scale + Math.sin(targetHue) * this.greyChroma * greyInfluence;
      double lightness = Math.clamp(lab[0] + this.lightShift * smoothstep(0.25F, 0.5F, (float)lab[0]), 0.0, 1.0);
      double outChroma = Math.hypot(outA, outB);
      double outHue = outChroma > 1.0E-5 ? Math.atan2(outB, outA) : targetHue;
      outHue -= Math.toRadians(30.0) * yellow((float)Math.toDegrees(outHue)) * (1.0 - smoothstep(0.55F, 0.85F, (float)lightness));
      int tinted = fromLab(lightness, outChroma, outHue);
      if (this.amount >= 1.0F) {
         return tinted;
      } else {
         int result = 0;

         for (int shift = 16; shift >= 0; shift -= 8) {
            float inputChannel = colour >> shift & 0xFF;
            float tintedChannel = tinted >> shift & 0xFF;
            result |= Math.round(inputChannel + (tintedChannel - inputChannel) * this.amount) << shift;
         }

         return result;
      }
   }

   private static void lch(int colour, float[] out) {
      double[] lab = oklab(colour);
      double hue = Math.toDegrees(Math.atan2(lab[2], lab[1]));
      out[0] = (float)lab[0];
      out[1] = (float)Math.hypot(lab[1], lab[2]);
      out[2] = (float)(hue < 0.0 ? hue + 360.0 : hue);
   }

   private static double[] oklab(int colour) {
      double r = linear(colour >> 16 & 0xFF);
      double g = linear(colour >> 8 & 0xFF);
      double linear = linear(colour & 0xFF);
      double cbrt = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * linear);
      double oklabCbrt = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * linear);
      double otherCbrt = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * linear);
      return new double[]{
         0.2104542553 * cbrt + 0.793617785 * oklabCbrt - 0.0040720468 * otherCbrt,
         1.9779984951 * cbrt - 2.428592205 * oklabCbrt + 0.4505937099 * otherCbrt,
         0.0259040371 * cbrt + 0.7827717662 * oklabCbrt - 0.808675766 * otherCbrt
      };
   }

   private static int fromLab(double lightness, double chroma, double hue) {
      double cosHue = Math.cos(hue);
      double sinHue = Math.sin(hue);
      double[] rgb = new double[3];
      if (!linear(lightness, chroma * cosHue, chroma * sinHue, rgb)) {
         double low = 0.0;
         double high = chroma;

         for (int i = 0; i < 16; i++) {
            double mid = (low + high) * 0.5;
            if (linear(lightness, mid * cosHue, mid * sinHue, rgb)) {
               low = mid;
            } else {
               high = mid;
            }
         }

         linear(lightness, low * cosHue, low * sinHue, rgb);
      }

      return encode(rgb[0]) << 16 | encode(rgb[1]) << 8 | encode(rgb[2]);
   }

   private static boolean linear(double lightness, double a, double z, double[] rgb) {
      double linearLightness = lightness + 0.3963377774 * a + 0.2158037573 * z;
      double otherLightness = lightness - 0.1055613458 * a - 0.0638541728 * z;
      double nextLightness = lightness - 0.0894841775 * a - 1.291485548 * z;
      linearLightness = linearLightness * linearLightness * linearLightness;
      otherLightness = otherLightness * otherLightness * otherLightness;
      nextLightness = nextLightness * nextLightness * nextLightness;
      rgb[0] = 4.0767416621 * linearLightness - 3.3077115913 * otherLightness + 0.2309699292 * nextLightness;
      rgb[1] = -1.2684380046 * linearLightness + 2.6097574011 * otherLightness - 0.3413193965 * nextLightness;
      rgb[2] = -0.0041960863 * linearLightness - 0.7034186147 * otherLightness + 1.707614701 * nextLightness;
      double epsilon = 1.0E-4;
      return rgb[0] >= -epsilon && rgb[0] <= 1.0 + epsilon && rgb[1] >= -epsilon && rgb[1] <= 1.0 + epsilon && rgb[2] >= -epsilon && rgb[2] <= 1.0 + epsilon;
   }

   private static double linear(int channel) {
      double linearChannel = channel / 255.0;
      return linearChannel <= 0.04045 ? linearChannel / 12.92 : Math.pow((linearChannel + 0.055) / 1.055, 2.4);
   }

   private static int encode(double linear) {
      double encodeLinear = Math.clamp(linear, 0.0, 1.0);
      encodeLinear = encodeLinear <= 0.0031308 ? 12.92 * encodeLinear : 1.055 * Math.pow(encodeLinear, 0.4166666666666667) - 0.055;
      return (int)Math.round(Math.clamp(encodeLinear, 0.0, 1.0) * 255.0);
   }

   private static float yellow(float hue) {
      float wrapped = wrap360(hue);
      return smoothstep(50.0F, 80.0F, wrapped) * (1.0F - smoothstep(105.0F, 125.0F, wrapped));
   }

   private static float wrap(float angle) {
      return (angle % 360.0F + 540.0F) % 360.0F - 180.0F;
   }

   private static float wrap360(float angle) {
      return (angle % 360.0F + 360.0F) % 360.0F;
   }

   private static double wrapRadians(double angle) {
      return angle - (Math.PI * 2) * Math.floor((angle + Math.PI) / (Math.PI * 2));
   }

   private static float smoothstep(float lowerEdge, float upperEdge, float x) {
      float edge = Math.clamp((x - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return edge * edge * (3.0F - 2.0F * edge);
   }

   public record Design(int key, float spread, float floor, float cap, float greys, float darker, float lighter) {
   }
}
