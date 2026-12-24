package dev.koth.visuals.packages.client.cute;

import java.util.List;

public final class CuteFacePainter {
   private CuteFacePainter() {
   }

   public static CuteFacePainter.Bitmap transform(CuteFacePainter.Bitmap bitmap, List<CuteFacePainter.FaceRegion> faces, CuteFacePainter.ExpressionStyle expressionStyle, boolean keepColor) {
      int scale = Math.max(1, Math.min(4, 256 / bitmap.width));
      int scaledWidth = bitmap.width * scale;
      int scaledHeight = bitmap.height * scale;
      int[] scaledPixels = new int[scaledWidth * scaledHeight];

      for (int i = 0; i < scaledHeight; i++) {
         for (int k = 0; k < scaledWidth; k++) {
            int pixel = bitmap.pixels[i / scale * bitmap.width + k / scale];
            scaledPixels[i * scaledWidth + k] = keepColor ? pixel : mix(pixel, -6161, expressionStyle.softness);
         }
      }

      CuteFacePainter.Bitmap scaled = new CuteFacePainter.Bitmap(scaledWidth, scaledHeight, scaledPixels);

      for (CuteFacePainter.FaceRegion layer : faces) {
         paint(scaled, bitmap, layer, expressionStyle);
      }

      return scaled;
   }

   private static void paint(CuteFacePainter.Bitmap bitmap, CuteFacePainter.Bitmap face, CuteFacePainter.FaceRegion layer, CuteFacePainter.ExpressionStyle expressionStyle) {
      int minX = (int)Math.round(layer.u0 * bitmap.width);
      int minY = (int)Math.round(layer.v0 * bitmap.height);
      int maxX = (int)Math.round(layer.u1 * bitmap.width);
      int maxY = (int)Math.round(layer.v1 * bitmap.height);
      if (minX >= 0 && minY >= 0 && maxX <= bitmap.width && maxY <= bitmap.height && maxX - minX >= 2 && maxY - minY >= 2) {
         boolean isPlayer = layer.kind == CuteFacePainter.RegionKind.PLAYER;
         int skinColor = skinTone(face, layer);
         if (isPlayer && !expressionStyle.adapt) {
            skinColor = -797507;
         }

         if (!isPlayer) {
            skinColor = mix(skinColor, -6161, expressionStyle.softness);
         }

         int irisColor = expressionStyle.adapt ? eyeTone(face, layer) : -4879397;
         int accentColor = mix(skinColor, -3863, 0.45);

         for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
               double fx = (x + 0.5 - minX) / (maxX - minX);
               double fy = (y + 0.5 - minY) / (maxY - minY);
               int index = y * bitmap.width + x;
               int pixel = bitmap.pixels[index];
               if (layer.kind == CuteFacePainter.RegionKind.HAT) {
                  if (fx >= 0.125 && fx < 0.875 && fy >= 0.375 && fy < 0.94) {
                     bitmap.pixels[index] = 0;
                  }
               } else if (pixel >>> 24 >= 16) {
                  int color = pixel;
                  if (layer.kind == CuteFacePainter.RegionKind.EYE) {
                     color = eye(fx, fy, 0.5, 0.5, 0.42, 0.46, skinColor, irisColor, accentColor, expressionStyle.expression);
                  } else {
                     if (layer.kind != CuteFacePainter.RegionKind.CHEEKS) {
                        boolean inFace = isPlayer ? fx >= 0.125 && fx < 0.875 && fy >= 0.375 && fy < 0.94 : fy >= 0.18;
                        if (inFace) {
                           color = mix(skinColor, pixel, isPlayer ? 0.0 : 0.055);
                        }

                        color = eye(fx, fy, 0.29, layer.eyeHeight, 0.097, 0.135, color, irisColor, accentColor, expressionStyle.expression);
                        color = eye(fx, fy, 0.71, layer.eyeHeight, 0.097, 0.135, color, irisColor, accentColor, expressionStyle.expression);
                        if (ellipse(fx, fy, 0.5, 0.814, 0.038, 0.035)) {
                           color = -1535062;
                        }

                        if (smile(fx, fy, 0.461) || smile(fx, fy, 0.539)) {
                           color = -11191728;
                        }
                     }

                     if (expressionStyle.blush) {
                        double blushAmount = Math.max(cheek(fx, fy, 0.18), cheek(fx, fy, 0.82));
                        color = mix(color, -28757, blushAmount * 0.8);
                        if (Math.abs(fy - 0.71) < 0.013 && (Math.abs(fx - 0.17) < 0.026 || Math.abs(fx - 0.81) < 0.026)) {
                           color = mix(color, -10270, 0.6);
                        }
                     }
                  }

                  bitmap.pixels[index] = pixel & 0xFF000000 | color & 16777215;
               }
            }
         }
      }
   }

   private static int eye(double x, double y, double centerX, double centerY, double radiusX, double radiusY, int color, int irisColor, int accentColor, String expression) {
      double dx = (x - centerX) / radiusX;
      double dy = (y - centerY) / radiusY;
      if (!expression.equals("Happy") && !expression.equals("Sleepy")) {
         if (dx * dx + dy * dy < 1.26) {
            color = accentColor;
         }

         if (dx * dx + dy * dy < 1.0) {
            color = -13622219;
         }

         if (dx * dx / 0.71 + (dy - 0.38) * (dy - 0.38) / 0.33 < 1.0) {
            color = mix(irisColor, -2246934, 0.32);
         }

         if ((dx + 0.27) * (dx + 0.27) + (dy + 0.4) * (dy + 0.4) < 0.14) {
            color = -1293;
         }

         if ((dx - 0.33) * (dx - 0.33) + (dy - 0.4) * (dy - 0.4) < 0.04) {
            color = -4360;
         }

         return color;
      } else {
         double curve = expression.equals("Happy") ? -0.22 + 0.67 * dx * dx : 0.24 - 0.37 * dx * dx;
         if (Math.abs(dx) < 1.05 && Math.abs(dy - curve) < 0.21) {
            return -13162178;
         } else {
            return Math.abs(dx) < 1.18 && Math.abs(dy - curve) < 0.35 ? accentColor : color;
         }
      }
   }

   private static boolean smile(double x, double y, double centerX) {
      double dx = (x - centerX) / 0.043;
      return Math.abs(dx) < 1.13 && Math.abs(y - (0.787 - 0.04 * dx * dx)) < 0.015;
   }

   private static boolean ellipse(double x, double y, double centerX, double centerY, double radiusX, double radiusY) {
      return (x - centerX) * (x - centerX) / (radiusX * radiusX) + (y - centerY) * (y - centerY) / (radiusY * radiusY) < 1.0;
   }

   private static double cheek(double x, double y, double centerX) {
      double dist = (x - centerX) * (x - centerX) / 0.009 + (y - 0.715) * (y - 0.715) / 0.0025;
      return Math.max(0.0, 1.0 - dist);
   }

   static int skinTone(CuteFacePainter.Bitmap face, CuteFacePainter.FaceRegion layer) {
      int[] samples = new int[64];
      int count = 0;

      for (int row = 3; row < 8; row++) {
         for (int i = 0; i < 8; i++) {
            if ((row >= 5 || i <= 0 || i >= 7) && (row < 5 || i < 3 || i > 4)) {
               int color = sample(face, layer, (i + 0.5) / 8.0, (row + 0.5) / 8.0);
               if (color >>> 24 > 127) {
                  samples[count++] = color;
               }
            }
         }
      }

      if (count == 0) {
         return -931111;
      } else {
         int mode = samples[0];
         int bestCount = -1;

         for (int j = 0; j < count; j++) {
            int votes = 0;

            for (int k = 0; k < count; k++) {
               if (distance(samples[j], samples[k]) < 2400) {
                  votes++;
               }
            }

            if (votes > bestCount || votes == bestCount && brightness(samples[j]) > brightness(mode)) {
               mode = samples[j];
               bestCount = votes;
            }
         }

         long sumR = 0L;
         long sumG = 0L;
         long sumB = 0L;
         long matched = 0L;

         for (int index = 0; index < count; index++) {
            if (distance(mode, samples[index]) < 2400) {
               sumR += samples[index] >> 16 & 0xFF;
               sumG += samples[index] >> 8 & 0xFF;
               sumB += samples[index] & 0xFF;
               matched++;
            }
         }

         return 0xFF000000 | (int)(sumR / matched) << 16 | (int)(sumG / matched) << 8 | (int)(sumB / matched);
      }
   }

   private static int eyeTone(CuteFacePainter.Bitmap face, CuteFacePainter.FaceRegion layer) {
      int best = -5602609;
      int bestSaturation = 25;

      for (int row = 3; row <= 4; row++) {
         for (int column : new int[]{1, 2, 5, 6}) {
            int color = sample(face, layer, (column + 0.5) / 8.0, (row + 0.5) / 8.0);
            int r = color >> 16 & 0xFF;
            int g = color >> 8 & 0xFF;
            int blue = color & 0xFF;
            int saturation = Math.max(r, Math.max(g, blue)) - Math.min(r, Math.min(g, blue));
            if (saturation > bestSaturation && Math.max(g, blue) > r * 1.06 && brightness(color) > 45) {
               best = color;
               bestSaturation = saturation;
            }
         }
      }

      return best;
   }

   private static int sample(CuteFacePainter.Bitmap face, CuteFacePainter.FaceRegion layer, double column, double row) {
      int x = Math.clamp((long)((int)((layer.u0 + (layer.u1 - layer.u0) * column) * face.width)), 0, face.width - 1);
      int y = Math.clamp((long)((int)((layer.v0 + (layer.v1 - layer.v0) * row) * face.height)), 0, face.height - 1);
      return face.pixels[y * face.width + x];
   }

   private static int brightness(int color) {
      return ((color >> 16 & 0xFF) * 3 + (color >> 8 & 0xFF) * 6 + (color & 0xFF)) / 10;
   }

   private static int distance(int a, int sample) {
      int dr = (a >> 16 & 0xFF) - (sample >> 16 & 0xFF);
      int dg = (a >> 8 & 0xFF) - (sample >> 8 & 0xFF);
      int db = (a & 0xFF) - (sample & 0xFF);
      return dr * dr + dg * dg + db * db;
   }

   public static int mix(int from, int to, double softness) {
      softness = Math.clamp(softness, 0.0, 1.0);
      int r = (int)Math.round((from >> 16 & 0xFF) * (1.0 - softness) + (to >> 16 & 0xFF) * softness);
      int g = (int)Math.round((from >> 8 & 0xFF) * (1.0 - softness) + (to >> 8 & 0xFF) * softness);
      int blue = (int)Math.round((from & 0xFF) * (1.0 - softness) + (to & 0xFF) * softness);
      return from & 0xFF000000 | r << 16 | g << 8 | blue;
   }

   public record FaceRegion(double u0, double v0, double u1, double v1, CuteFacePainter.RegionKind kind, double eyeHeight) {
      public FaceRegion(double startU, double startV, double endU, double endV, CuteFacePainter.RegionKind kind) {
         this(startU, startV, endU, endV, kind, 0.54);
      }
   }

   public static enum RegionKind {
      PLAYER,
      HAT,
      MOB,
      CHEEKS,
      EYE;
   }

   public record ExpressionStyle(String expression, boolean blush, boolean adapt, double softness) {
   }

   public record Bitmap(int width, int height, int[] pixels) {
   }
}
