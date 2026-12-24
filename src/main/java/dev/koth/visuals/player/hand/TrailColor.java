package dev.koth.visuals.player.hand;

import dev.koth.visuals.render.SpriteContentsAccess;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;

final class TrailColor {
   static final int UNKNOWN = 0;
   private static final Map<SpriteContents, Integer> CACHE = new WeakHashMap<>();

   private TrailColor() {
   }

   static int of(Sprite sprite) {
      SpriteContents contents = sprite.getContents();
      Integer of = CACHE.get(contents);
      if (of == null) {
         of = measure(contents);
         CACHE.put(contents, of);
      }

      return of;
   }

   private static int measure(SpriteContents contents) {
      NativeImage[] kothv$images = contents instanceof SpriteContentsAccess spriteContentsAccess ? spriteContentsAccess.kothv$images() : null;
      if (kothv$images != null && kothv$images.length != 0 && kothv$images[0] != null) {
         NativeImage kothv$image = kothv$images[0];
         int width = Math.min(contents.getWidth(), kothv$image.getWidth());
         int height = Math.min(contents.getHeight(), kothv$image.getHeight());
         double sumRed = 0.0;
         double sumGreen = 0.0;
         double sumBlue = 0.0;
         double sumWeight = 0.0;
         double max = 0.0;

         try {
            for (int i = 0; i < height; i++) {
               for (int j = 0; j < width; j++) {
                  int colorArgb = kothv$image.getColorArgb(j, i);
                  double alpha = (colorArgb >>> 24) / 255.0;
                  if (!(alpha < 0.1)) {
                     max = Math.max(max, luma(colorArgb));
                  }
               }
            }

            for (int k = 0; k < height; k++) {
               for (int index = 0; index < width; index++) {
                  int colorArgb = kothv$image.getColorArgb(index, k);
                  double texelAlpha = (colorArgb >>> 24) / 255.0;
                  if (!(texelAlpha < 0.1)) {
                     double luma = luma(colorArgb);
                     double weight = texelAlpha * (0.15 + Math.pow(luma / Math.max(max, 0.001), 2.0));
                     sumRed += (colorArgb >> 16 & 0xFF) * weight;
                     sumGreen += (colorArgb >> 8 & 0xFF) * weight;
                     sumBlue += (colorArgb & 0xFF) * weight;
                     sumWeight += weight;
                  }
               }
            }
         } catch (RuntimeException exception) {
            return 0;
         }

         if (sumWeight <= 0.0) {
            return 0;
         } else {
            int red = (int)Math.round(sumRed / sumWeight);
            int green = (int)Math.round(sumGreen / sumWeight);
            int blue = (int)Math.round(sumBlue / sumWeight);
            return 0xFF000000 | Math.min(255, red) << 16 | Math.min(255, green) << 8 | Math.min(255, blue);
         }
      } else {
         return 0;
      }
   }

   private static double luma(int colorArgb) {
      return 0.299 * (colorArgb >> 16 & 0xFF) + 0.587 * (colorArgb >> 8 & 0xFF) + 0.114 * (colorArgb & 0xFF);
   }

   static int multiply(int color, int tintLayer) {
      int red = (color >> 16 & 0xFF) * (tintLayer >> 16 & 0xFF) / 255;
      int green = (color >> 8 & 0xFF) * (tintLayer >> 8 & 0xFF) / 255;
      int multiply = (color & 0xFF) * (tintLayer & 0xFF) / 255;
      return color & 0xFF000000 | red << 16 | green << 8 | multiply;
   }
}
