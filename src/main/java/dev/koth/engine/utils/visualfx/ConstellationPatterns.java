package dev.koth.engine.utils.visualfx;

import java.util.Random;

public final class ConstellationPatterns {
   private static final double[][][] DESIGNS = new double[][][]{
      {{-0.9, 0.4}, {-0.55, 0.5}, {-0.2, 0.35}, {0.05, 0.1}, {0.6, 0.2}, {0.7, -0.4}, {0.1, -0.45}},
      {{-0.9, 0.25}, {-0.5, -0.3}, {0.0, 0.35}, {0.45, -0.2}, {0.9, 0.4}},
      {{-0.6, 0.8}, {0.55, 0.7}, {0.2, 0.05}, {0.0, 0.0}, {-0.2, -0.05}, {-0.6, -0.8}, {0.6, -0.75}},
      {{0.0, 0.9}, {0.0, 0.2}, {-0.65, 0.15}, {0.0, 0.2}, {0.65, 0.15}, {0.0, 0.2}, {0.0, -0.8}}
   };

   public static ConstellationPatterns.Appearance appearance(int pattern, int star) {
      double phase = pattern * 1.72 + star * 2.39;
      double sin = Math.sin(phase);
      double cos = Math.cos(phase);
      return new ConstellationPatterns.Appearance(phase, 0.65 + 0.25 * sin * sin, 0.75 + 0.25 * cos * cos, 0.95 + 0.05 * sin);
   }

   public static ConstellationPatterns.Point[] pattern(int index, boolean custom) {
      if (custom && index % 2 == 1) {
         Random r = new Random(9341L + index);
         ConstellationPatterns.Point[] result = new ConstellationPatterns.Point[6 + index % 3];

         for (int i = 0; i < result.length; i++) {
            double a = i * 2.399963;
            double radius = 0.3 + r.nextDouble() * 0.6;
            result[i] = new ConstellationPatterns.Point(Math.cos(a) * radius, Math.sin(a) * radius);
         }

         return result;
      } else {
         double[][] points = DESIGNS[Math.floorMod(index, DESIGNS.length)];
         ConstellationPatterns.Point[] out = new ConstellationPatterns.Point[points.length];

         for (int i = 0; i < out.length; i++) {
            out[i] = new ConstellationPatterns.Point(points[i][0], points[i][1]);
         }

         return out;
      }
   }

   public static double night(long time) {
      double t = Math.floorMod(time, 24000);
      return smooth((t - 12000.0) / 1800.0) * (1.0 - smooth((t - 22200.0) / 1800.0));
   }

   private static double smooth(double t) {
      t = Math.clamp(t, 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   private ConstellationPatterns() {
   }

   public record Appearance(double phase, double brightness, double size, double warmth) {
   }

   public record Point(double x, double y) {
   }
}
