package dev.koth.visuals.module.impl.cosmetics.wings;

final class WingPalette {
   int root;
   int middle;
   int tip;
   int covert;
   int covertTip;
   int sheen;
   int glow;
   int bone;
   int claw;
   int spots;
   private int colour = 1;
   private WingDesign design;

   WingPalette of(WingDesign design, int colour) {
      int rgb = colour & 16777215;
      if (rgb == this.colour && design == this.design) {
         return this;
      } else {
         this.colour = rgb;
         this.design = design;
         float[] lab = new float[3];
         toLab(rgb, lab);
         float lightness = lab[0];
         float chroma = (float)Math.hypot(lab[1], lab[2]);
         float hue = (float)Math.atan2(lab[2], lab[1]);
         switch (design) {
            case SERAPH:
               this.covert = lch(lighter(lightness, 0.42F), chroma * 0.55F, hue);
               this.covertTip = lch(lighter(lightness, 0.22F), chroma * 0.78F, hue);
               this.root = lch(lighter(lightness, 0.3F), chroma * 0.7F, hue);
               this.middle = lch(lighter(lightness, 0.06F), chroma * 0.95F, hue);
               this.tip = lch(darker(lightness, 0.1F), chroma * 1.08F, hue);
               this.sheen = lch(lighter(lightness, 0.55F), chroma * 0.45F, hue);
               this.glow = lch(lighter(lightness, 0.4F), chroma * 1.05F + 0.02F, hue);
               this.bone = lch(lighter(lightness, 0.3F), chroma * 0.6F, hue);
               this.spots = this.glow;
               this.claw = this.covert;
               break;
            case RAVEN:
               float shade = 0.15F + 0.28F * lightness;
               this.root = lch(shade + 0.03F, chroma * 0.34F + 0.006F, hue);
               this.middle = lch(shade, chroma * 0.42F + 0.008F, hue);
               this.tip = lch(shade - 0.035F, chroma * 0.46F + 0.01F, hue + 0.12F);
               this.covert = lch(shade + 0.05F, chroma * 0.5F + 0.01F, hue + 0.18F);
               this.covertTip = lch(shade + 0.015F, chroma * 0.55F + 0.01F, hue + 0.25F);
               this.sheen = lch(0.36F + 0.42F * lightness, chroma * 0.95F + 0.035F, hue + 0.35F);
               this.glow = lch(0.55F + 0.35F * lightness, chroma * 0.9F + 0.03F, hue + 0.35F);
               this.bone = this.middle;
               this.spots = this.sheen;
               this.claw = this.covert;
               break;
            case PHOENIX:
               this.root = lch(lighter(lightness, 0.72F), chroma * 0.5F, hue + 0.45F);
               this.middle = lch(lightness, chroma, hue + 0.08F);
               this.tip = lch(darker(lightness, 0.22F), chroma * 1.18F, hue - 0.55F);
               this.covert = lch(lighter(lightness, 0.55F), chroma * 0.68F, hue + 0.35F);
               this.covertTip = lch(lighter(lightness, 0.18F), chroma * 0.95F, hue + 0.15F);
               this.sheen = lch(lighter(lightness, 0.85F), chroma * 0.35F, hue + 0.5F);
               this.glow = lch(lighter(lightness, 0.45F), chroma * 1.05F, hue + 0.2F);
               this.spots = lch(lighter(lightness, 0.8F), chroma * 0.8F, hue + 0.6F);
               this.bone = this.covert;
               this.claw = this.covert;
               break;
            case DRAGON:
               this.root = lch(darker(lightness, 0.12F), chroma * 0.92F, hue);
               this.middle = lch(darker(lightness, 0.28F), chroma, hue - 0.06F);
               this.tip = lch(darker(lightness, 0.52F), chroma * 1.02F, hue - 0.14F);
               this.bone = lch(0.17F + 0.24F * lightness, chroma * 0.45F, hue);
               this.covert = lch(darker(lightness, 0.4F), chroma * 0.8F, hue);
               this.covertTip = lch(darker(lightness, 0.55F), chroma * 0.75F, hue);
               this.claw = lch(0.86F, 0.022F, hue + 0.9F);
               this.sheen = lch(lighter(lightness, 0.2F), chroma * 0.8F, hue);
               this.glow = lch(lighter(lightness, 0.5F), chroma * 1.1F + 0.02F, hue + 0.1F);
               this.spots = this.glow;
               break;
            case BUTTERFLY:
               this.root = lch(lighter(lightness, 0.4F), chroma * 0.68F, hue - 0.3F);
               this.middle = lch(lightness, chroma, hue);
               this.tip = lch(darker(lightness, 0.06F), chroma * 1.15F, hue + 0.35F);
               this.bone = lch(0.12F + 0.1F * lightness, chroma * 0.25F, hue);
               this.spots = lch(0.97F, 0.012F, hue);
               this.covert = lch(lighter(lightness, 0.15F), chroma * 1.05F, hue + (float) Math.PI);
               this.covertTip = this.covert;
               this.sheen = lch(lighter(lightness, 0.5F), chroma * 0.6F, hue);
               this.glow = lch(lighter(lightness, 0.55F), chroma * 0.95F, hue);
               this.claw = this.bone;
         }

         return this;
      }
   }

   private static float lighter(float base, float mix) {
      return base + (1.0F - base) * mix * (0.35F + 0.65F * base);
   }

   private static float darker(float base, float mix) {
      return base * (1.0F - mix);
   }

   static void toLab(int colour, float[] lab) {
      double r = linear(colour >> 16 & 0xFF);
      double g = linear(colour >> 8 & 0xFF);
      double linear = linear(colour & 0xFF);
      double cbrt = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * linear);
      double toLabCbrt = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * linear);
      double otherCbrt = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * linear);
      lab[0] = (float)(0.2104542553 * cbrt + 0.793617785 * toLabCbrt - 0.0040720468 * otherCbrt);
      lab[1] = (float)(1.9779984951 * cbrt - 2.428592205 * toLabCbrt + 0.4505937099 * otherCbrt);
      lab[2] = (float)(0.0259040371 * cbrt + 0.7827717662 * toLabCbrt - 0.808675766 * otherCbrt);
   }

   static int lch(float lightness, float chroma, float hue) {
      float lchLightness = Math.max(0.0F, Math.min(1.0F, lightness));
      float lchChroma = Math.max(0.0F, chroma);
      double cosHue = Math.cos(hue);
      double sinHue = Math.sin(hue);
      double[] channels = new double[3];
      if (!rgb(lchLightness, lchChroma * cosHue, lchChroma * sinHue, channels)) {
         double low = 0.0;
         double high = lchChroma;

         for (int i = 0; i < 14; i++) {
            double mid = (low + high) / 2.0;
            if (rgb(lchLightness, mid * cosHue, mid * sinHue, channels)) {
               low = mid;
            } else {
               high = mid;
            }
         }

         rgb(lchLightness, low * cosHue, low * sinHue, channels);
      }

      return 0xFF000000 | encode(channels[0]) << 16 | encode(channels[1]) << 8 | encode(channels[2]);
   }

   private static boolean rgb(double lightness, double a, double z, double[] out) {
      double rgbLightness = lightness + 0.3963377774 * a + 0.2158037573 * z;
      double otherLightness = lightness - 0.1055613458 * a - 0.0638541728 * z;
      double nextLightness = lightness - 0.0894841775 * a - 1.291485548 * z;
      rgbLightness = rgbLightness * rgbLightness * rgbLightness;
      otherLightness = otherLightness * otherLightness * otherLightness;
      nextLightness = nextLightness * nextLightness * nextLightness;
      out[0] = 4.0767416621 * rgbLightness - 3.3077115913 * otherLightness + 0.2309699292 * nextLightness;
      out[1] = -1.2684380046 * rgbLightness + 2.6097574011 * otherLightness - 0.3413193965 * nextLightness;
      out[2] = -0.0041960863 * rgbLightness - 0.7034186147 * otherLightness + 1.707614701 * nextLightness;
      double epsilon = 5.0E-4;
      return out[0] >= -epsilon && out[0] <= 1.0 + epsilon && out[1] >= -epsilon && out[1] <= 1.0 + epsilon && out[2] >= -epsilon && out[2] <= 1.0 + epsilon;
   }

   private static double linear(int channel) {
      double linearChannel = channel / 255.0;
      return linearChannel <= 0.04045 ? linearChannel / 12.92 : Math.pow((linearChannel + 0.055) / 1.055, 2.4);
   }

   private static int encode(double channel) {
      double clamped = Math.max(0.0, Math.min(1.0, channel));
      clamped = clamped <= 0.0031308 ? clamped * 12.92 : 1.055 * Math.pow(clamped, 0.4166666666666667) - 0.055;
      return (int)Math.round(clamped * 255.0);
   }

   static int scale(int colour, float factor) {
      int r = Math.min(255, Math.round((colour >> 16 & 0xFF) * factor));
      int g = Math.min(255, Math.round((colour >> 8 & 0xFF) * factor));
      int scale = Math.min(255, Math.round((colour & 0xFF) * factor));
      return colour & 0xFF000000 | r << 16 | g << 8 | scale;
   }

   static int mix(int from, int to, float progress) {
      progress = Math.max(0.0F, Math.min(1.0F, progress));
      int fromR = from >> 16 & 0xFF;
      int fromG = from >> 8 & 0xFF;
      int fromB = from & 0xFF;
      int fromA = from >>> 24;
      int toR = to >> 16 & 0xFF;
      int toG = to >> 8 & 0xFF;
      int toB = to & 0xFF;
      int toA = to >>> 24;
      return Math.round(fromA + (toA - fromA) * progress) << 24
         | Math.round(fromR + (toR - fromR) * progress) << 16
         | Math.round(fromG + (toG - fromG) * progress) << 8
         | Math.round(fromB + (toB - fromB) * progress);
   }

   static int along(int first, int second, int third, float radial) {
      return radial < 0.5F ? mix(first, second, radial * 2.0F) : mix(second, third, radial * 2.0F - 1.0F);
   }
}
