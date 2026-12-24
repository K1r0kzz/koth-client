package dev.koth.visuals.render.haze;

import java.util.List;
import dev.koth.visuals.annotations.Nullable;

public final class HazePalette {
   public static final HazePalette ROSE = new HazePalette(
      "Rose", 16753612, 13808895, 16761768, 0.55F, 16771312, 16757390, 2757936, "Soft pink, lilac far away and peach drifting through it"
   );
   public static final HazePalette LILAC = new HazePalette(
      "Lilac", 14066423, 12760575, 16758494, 0.55F, 16116991, 16758482, 1774901, "KOTH's own lilac, with a blush of pink"
   );
   public static final HazePalette PEACH = new HazePalette(
      "Peach", 16760474, 16766662, 16752824, 0.5F, 16773854, 16753766, 2824212, "Warm apricot and cream, like a summer evening"
   );
   public static final HazePalette SUNSET = new HazePalette(
      "Sunset", 16752318, 16762250, 16748166, 0.45F, 16770744, 16751196, 2888226, "Pink around you, gold towards the horizon"
   );
   public static final HazePalette MINT = new HazePalette(
      "Mint", 10154196, 10673407, 13828030, 0.5F, 15794168, 16771256, 861218, "Cool mint and aqua, fresh as the morning"
   );
   public static final HazePalette OCEAN = new HazePalette(
      "Ocean", 8830975, 9033721, 9235183, 0.5F, 15660287, 16765620, 988722, "Soft sky blue, turning to aqua in the distance"
   );
   public static final HazePalette AURORA = new HazePalette(
      "Aurora", 8843980, 12096255, 16750290, 0.9F, 15920383, 16762068, 924716, "Mint, violet and pink drifting through each other"
   );
   public static final String CUSTOM = "Custom";
   private static final String CUSTOM_LINE = "Your own colour; the rest of the haze is drawn from it";
   static final List<HazePalette> ALL = List.of(ROSE, LILAC, PEACH, SUNSET, MINT, OCEAN, AURORA);
   @Nullable
   private static volatile HazePalette lastCustom;
   private static volatile int lastRgb;
   public final String name;
   public final int low;
   public final int high;
   public final int pocket;
   public final float pocketShare;
   public final int sun;
   public final int lowSun;
   public final int night;
   public final String line;

   private HazePalette(String name, int low, int high, int pocket, float pocketShare, int sun, int lowSun, int night, String text) {
      this.name = name;
      this.low = low;
      this.high = high;
      this.pocket = pocket;
      this.pocketShare = pocketShare;
      this.sun = sun;
      this.lowSun = lowSun;
      this.night = night;
      this.line = text;
   }

   public static String[] names() {
      String[] names = new String[ALL.size() + 1];

      for (int i = 0; i < ALL.size(); i++) {
         names[i] = ALL.get(i).name;
      }

      names[ALL.size()] = "Custom";
      return names;
   }

   public static HazePalette byName(String text, int argb) {
      for (HazePalette hazePalette : ALL) {
         if (hazePalette.name.equals(text)) {
            return hazePalette;
         }
      }

      return "Custom".equals(text) ? from(argb) : ROSE;
   }

   public static HazePalette from(int argb) {
      HazePalette hazePalette = lastCustom;
      if (hazePalette != null && lastRgb == (argb & 16777215)) {
         return hazePalette;
      } else {
         HazePalette fromLastCustom = make(argb & 16777215);
         lastRgb = argb & 16777215;
         lastCustom = fromLastCustom;
         return fromLastCustom;
      }
   }

   private static HazePalette make(int fromLch) {
      float[] lch = lch(fromLch);
      float lightness = Math.clamp(lch[0], 0.62F, 0.9F);
      float chroma = Math.min(lch[1], 0.16F);
      float hue = lch[2];
      int low = fromLch(lightness, chroma, hue);
      int high = fromLch(Math.min(lightness + 0.03F, 0.92F), chroma * 0.85F, hue + 28.0F);
      int pocket = fromLch(Math.min(lightness + 0.02F, 0.92F), chroma * 0.9F, hue - 32.0F);
      int sun = fromLch(0.95F, chroma * 0.25F, hue);
      int lowSun = mix(fromLch(0.84F, chroma * 0.8F, hue), 16756848, 0.5F);
      int night = fromLch(0.2F, chroma * 0.45F, hue);
      return new HazePalette("Custom", low, high, pocket, 0.5F, sun, lowSun, night, "Your own colour; the rest of the haze is drawn from it");
   }

   static float channel(int colour, int j) {
      return (colour >> 16 - 8 * j & 0xFF) / 255.0F;
   }

   static int mix(int fromLch, int lowSun, float progress) {
      float[] oklab = oklab(fromLch);
      float[] mixOklab = oklab(lowSun);
      return fromOklab(oklab[0] + (mixOklab[0] - oklab[0]) * progress, oklab[1] + (mixOklab[1] - oklab[1]) * progress, oklab[2] + (mixOklab[2] - oklab[2]) * progress);
   }

   static float[] lch(int fromLch) {
      float[] oklab = oklab(fromLch);
      float degrees = (float)Math.toDegrees(Math.atan2(oklab[2], oklab[1]));
      return new float[]{oklab[0], (float)Math.hypot(oklab[1], oklab[2]), degrees < 0.0F ? degrees + 360.0F : degrees};
   }

   static int fromLch(float lightness, float chroma, float hue) {
      float cos = (float)Math.cos(Math.toRadians(hue));
      float sin = (float)Math.sin(Math.toRadians(hue));
      float low = 0.0F;
      float high = chroma;
      if (!fits(lightness, chroma * cos, chroma * sin)) {
         for (int i = 0; i < 14; i++) {
            float middle = (low + high) * 0.5F;
            if (fits(lightness, middle * cos, middle * sin)) {
               low = middle;
            } else {
               high = middle;
            }
         }

         chroma = low;
      }

      return fromOklab(lightness, chroma * cos, chroma * sin);
   }

   private static boolean fits(float lightness, float cos, float sin) {
      float[] linear = linear(lightness, cos, sin);

      for (float channel : linear) {
         if (channel < -1.0E-4F || channel > 1.0001F) {
            return false;
         }
      }

      return true;
   }

   private static float toLinear(int channel) {
      float scaled = channel / 255.0F;
      return scaled <= 0.04045F ? scaled / 12.92F : (float)Math.pow((scaled + 0.055F) / 1.055F, 2.4F);
   }

   private static int toSrgb(float linearValue) {
      float clamped = Math.clamp(linearValue, 0.0F, 1.0F);
      float encoded = clamped <= 0.0031308F ? clamped * 12.92F : 1.055F * (float)Math.pow(clamped, 0.41666666F) - 0.055F;
      return Math.round(Math.clamp(encoded, 0.0F, 1.0F) * 255.0F);
   }

   private static float[] oklab(int fromLch) {
      float linear = toLinear(fromLch >> 16 & 0xFF);
      float oklabLinear = toLinear(fromLch >> 8 & 0xFF);
      float otherLinear = toLinear(fromLch & 0xFF);
      float cbrt = (float)Math.cbrt(0.41222146F * linear + 0.53633255F * oklabLinear + 0.051445995F * otherLinear);
      float oklabCbrt = (float)Math.cbrt(0.2119035F * linear + 0.6806995F * oklabLinear + 0.10739696F * otherLinear);
      float otherCbrt = (float)Math.cbrt(0.08830246F * linear + 0.28171885F * oklabLinear + 0.6299787F * otherLinear);
      return new float[]{
         0.21045426F * cbrt + 0.7936178F * oklabCbrt - 0.004072047F * otherCbrt,
         1.9779985F * cbrt - 2.4285922F * oklabCbrt + 0.4505937F * otherCbrt,
         0.025904037F * cbrt + 0.78277177F * oklabCbrt - 0.80867577F * otherCbrt
      };
   }

   private static float[] linear(float lightness, float cos, float sin) {
      float linearCos = lightness + 0.39633778F * cos + 0.21580376F * sin;
      float m = lightness - 0.105561346F * cos - 0.06385417F * sin;
      float deltaDeltaAmount = lightness - 0.08948418F * cos - 1.2914855F * sin;
      linearCos = linearCos * linearCos * linearCos;
      m = m * m * m;
      deltaDeltaAmount = deltaDeltaAmount * deltaDeltaAmount * deltaDeltaAmount;
      return new float[]{
         4.0767417F * linearCos - 3.3077116F * m + 0.23096994F * deltaDeltaAmount,
         -1.268438F * linearCos + 2.6097574F * m - 0.34131938F * deltaDeltaAmount,
         -0.0041960864F * linearCos - 0.7034186F * m + 1.7076147F * deltaDeltaAmount
      };
   }

   private static int fromOklab(float progress, float cos, float sin) {
      float[] linear = linear(progress, cos, sin);
      return toSrgb(linear[0]) << 16 | toSrgb(linear[1]) << 8 | toSrgb(linear[2]);
   }
}
