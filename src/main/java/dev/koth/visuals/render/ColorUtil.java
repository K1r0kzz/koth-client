package dev.koth.visuals.render;

public final class ColorUtil {
   public static final int WHITE = -1;
   public static final int BLACK = -16777216;
   public static final int TRANSPARENT = 0;

   private ColorUtil() {
   }

   public static int argb(int alpha, int red, int green, int blue) {
      return clamp8(alpha) << 24 | clamp8(red) << 16 | clamp8(green) << 8 | clamp8(blue);
   }

   public static int argb(float alpha, float red, float green, float blue) {
      return argb(Math.round(alpha * 255.0F), Math.round(red * 255.0F), Math.round(green * 255.0F), Math.round(blue * 255.0F));
   }

   public static int rgb(int rgb) {
      return 0xFF000000 | rgb;
   }

   public static int alpha(int alpha) {
      return alpha >>> 24;
   }

   public static int red(int color) {
      return color >> 16 & 0xFF;
   }

   public static int green(int color) {
      return color >> 8 & 0xFF;
   }

   public static int blue(int blue) {
      return blue & 0xFF;
   }

   public static int withAlpha(int color, float alpha) {
      return clamp8(Math.round(alpha * 255.0F)) << 24 | color & 16777215;
   }

   public static int fade(int color, float alpha) {
      if (alpha >= 1.0F) {
         return color;
      } else {
         int fadeAlpha = Math.round((color >>> 24) * Math.max(0.0F, alpha));
         return fadeAlpha << 24 | color & 16777215;
      }
   }

   public static int lerp(int from, int to, float progress) {
      if (progress <= 0.0F) {
         return from;
      } else if (progress >= 1.0F) {
         return to;
      } else {
         int alpha = Math.round(alpha(from) + (alpha(to) - alpha(from)) * progress);
         int red = Math.round(red(from) + (red(to) - red(from)) * progress);
         int green = Math.round(green(from) + (green(to) - green(from)) * progress);
         int blue = Math.round(blue(from) + (blue(to) - blue(from)) * progress);
         return argb(alpha, red, green, blue);
      }
   }

   public static int shade(int from, float progress) {
      return progress >= 0.0F ? lerp(from, from | 16777215, progress) : lerp(from, from & 0xFF000000, -progress);
   }

   static int toAbgr(int argbColor) {
      return argbColor & -16711936 | argbColor >> 16 & 0xFF | (argbColor & 0xFF) << 16;
   }

   private static int clamp8(int channel) {
      return channel < 0 ? 0 : Math.min(channel, 255);
   }
}
