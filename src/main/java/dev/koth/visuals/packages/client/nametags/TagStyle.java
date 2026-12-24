package dev.koth.visuals.packages.client.nametags;

import dev.koth.visuals.render.ColorUtil;
import java.util.Arrays;

public final class TagStyle {
   public static final float DEFAULT_FOCAL = 1.428148F;
   public static final float REFERENCE_DISTANCE = 10.0F;
   public static final float MIN_SCALE = 0.6F;
   public static final float MAX_SCALE = 1.5F;
   public static final double PILE_RADIUS = 1.25;
   public static final float MIN_LIGHTNESS = 0.46F;

   private TagStyle() {
   }

   public static float scale(float dist, float focal, float floatValue) {
      float scaleFocal = focal / 1.428148F * 10.0F / Math.max(0.05F, dist);
      float otherFocal = 1.0F + (scaleFocal - 1.0F) * clamp01(floatValue);
      return Math.max(0.6F, Math.min(1.5F, otherFocal));
   }

   public static int readable(int color, int background) {
      int readableColor = color | 0xFF000000;
      if (lightness(readableColor) < 0.46F) {
         float[] hsl = hsl(readableColor);
         float saturation = hsl[1] * 0.9F;
         float low = hsl[2];
         float high = 1.0F;

         for (int i = 0; i < 16; i++) {
            float middle = (low + high) / 2.0F;
            if (lightness(fromHsl(hsl[0], saturation, middle)) < 0.46F) {
               low = middle;
            } else {
               high = middle;
            }
         }

         readableColor = fromHsl(hsl[0], saturation, high);
      }

      readableColor = ColorUtil.lerp(readableColor, background, 0.12F);
      return color & 0xFF000000 | readableColor & 16777215;
   }

   static float[] hsl(int color) {
      float red = ColorUtil.red(color) / 255.0F;
      float green = ColorUtil.green(color) / 255.0F;
      float blue = ColorUtil.blue(color) / 255.0F;
      float hslBlue = Math.max(red, Math.max(green, blue));
      float otherBlue = Math.min(red, Math.min(green, blue));
      float nextBlue = (hslBlue + otherBlue) / 2.0F;
      float deltaGreen = 0.0F;
      float deltaBlue = 0.0F;
      float hslDeltaBlue = hslBlue - otherBlue;
      if (hslDeltaBlue > 1.0E-6F) {
         deltaBlue = nextBlue > 0.5F ? hslDeltaBlue / (2.0F - hslBlue - otherBlue) : hslDeltaBlue / (hslBlue + otherBlue);
         if (hslBlue == red) {
            deltaGreen = (green - blue) / hslDeltaBlue + (green < blue ? 6 : 0);
         } else if (hslBlue == green) {
            deltaGreen = (blue - red) / hslDeltaBlue + 2.0F;
         } else {
            deltaGreen = (red - green) / hslDeltaBlue + 4.0F;
         }

         deltaGreen /= 6.0F;
      }

      return new float[]{deltaGreen, deltaBlue, nextBlue};
   }

   static int fromHsl(float hueValue, float saturation, float lightnessValue) {
      if (saturation <= 1.0E-6F) {
         return ColorUtil.argb(1.0F, lightnessValue, lightnessValue, lightnessValue);
      } else {
         float hue = lightnessValue < 0.5F ? lightnessValue * (1.0F + saturation) : lightnessValue + saturation - lightnessValue * saturation;
         float fromHslHue = 2.0F * lightnessValue - hue;
         return ColorUtil.argb(1.0F, hue(fromHslHue, hue, hueValue + 0.33333334F), hue(fromHslHue, hue, hueValue), hue(fromHslHue, hue, hueValue - 0.33333334F));
      }
   }

   private static float hue(float hue, float otherHue, float shifted) {
      shifted = shifted < 0.0F ? shifted + 1.0F : (shifted > 1.0F ? shifted - 1.0F : shifted);
      if (shifted < 0.16666667F) {
         return hue + (otherHue - hue) * 6.0F * shifted;
      } else if (shifted < 0.5F) {
         return otherHue;
      } else {
         return shifted < 0.6666667F ? hue + (otherHue - hue) * (0.6666667F - shifted) * 6.0F : hue;
      }
   }

   public static float lightness(int color) {
      return (0.299F * ColorUtil.red(color) + 0.587F * ColorUtil.green(color) + 0.114F * ColorUtil.blue(color)) / 255.0F;
   }

   public static float contrast(int blue, int contrastBlue) {
      float luminance = luminance(blue);
      float contrastLuminance = luminance(contrastBlue);
      return (Math.max(luminance, contrastLuminance) + 0.05F) / (Math.min(luminance, contrastLuminance) + 0.05F);
   }

   private static float luminance(int blue) {
      return 0.2126F * linear(ColorUtil.red(blue)) + 0.7152F * linear(ColorUtil.green(blue)) + 0.0722F * linear(ColorUtil.blue(blue));
   }

   private static float linear(int channel) {
      float scaled = channel / 255.0F;
      return scaled <= 0.04045F ? scaled / 12.92F : (float)Math.pow((scaled + 0.055F) / 1.055F, 2.4F);
   }

   public static int cluster(double[] xs, double[] ys, double[] zs, int count, double radius, int[] clusterOf) {
      int[] parents = new int[count];
      int minCount = 0;

      while (minCount < count) {
         parents[minCount] = minCount++;
      }

      double radiusSq = radius * radius;

      for (int i = 0; i < count; i++) {
         for (int k = i + 1; k < count; k++) {
            double deltaX = xs[i] - xs[k];
            double deltaZ = zs[i] - zs[k];
            if (deltaX * deltaX + deltaZ * deltaZ <= radiusSq && Math.abs(ys[i] - ys[k]) <= 1.0) {
               int root = root(parents, i);
               int clusterRoot = root(parents, k);
               if (root != clusterRoot) {
                  parents[Math.max(root, clusterRoot)] = Math.min(root, clusterRoot);
               }
            }
         }
      }

      int cluster = 0;
      int[] clusterIds = new int[count];
      Arrays.fill(clusterIds, -1);

      for (int j = 0; j < count; j++) {
         int root = root(parents, j);
         if (clusterIds[root] < 0) {
            clusterIds[root] = cluster++;
         }

         clusterOf[j] = clusterIds[root];
      }

      return cluster;
   }

   private static int root(int[] parents, int node) {
      while (parents[node] != node) {
         parents[node] = parents[parents[node]];
         node = parents[node];
      }

      return node;
   }

   public static String count(int count) {
      if (count < 1000) {
         return Integer.toString(count);
      } else if (count < 10000) {
         int otherCount = Math.round(count / 100.0F);
         return otherCount % 10 == 0 ? otherCount / 10 + "k" : otherCount / 10 + "." + otherCount % 10 + "k";
      } else {
         return Math.round(count / 1000.0F) + "k";
      }
   }

   public static String hearts(float health) {
      int heartsHealth = Math.max(0, Math.round(health));
      return heartsHealth % 2 == 0 ? Integer.toString(heartsHealth / 2) : heartsHealth / 2 + ".5";
   }

   public static float clamp01(float progress) {
      return progress < 0.0F ? 0.0F : Math.min(progress, 1.0F);
   }
}
