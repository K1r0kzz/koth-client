package dev.koth.engine.utils.visualfx;

import java.util.ArrayList;
import java.util.List;

public final class AngelWingGeometry {
   public static final List<AngelWingGeometry.Feather> FEATHERS = create();
   public static final int SEGMENTS = 8;

   private static List<AngelWingGeometry.Feather> create() {
      ArrayList<AngelWingGeometry.Feather> feathers = new ArrayList<>();

      for (int i = 0; i < 13; i++) {
         double t = i / 12.0;
         add(feathers, 0.48 + 0.62 * t, -0.3 - 0.43 * t, 0.025, 0.94 - 0.28 * t, 0.098 - 0.018 * t, -0.12 - 0.95 * t, 0);
      }

      for (int i = 0; i < 12; i++) {
         double t = i / 11.0;
         add(feathers, 0.055 + 0.79 * t, -0.06 - 0.49 * t, 0.073, 0.63 + 0.1 * Math.sin(t * Math.PI), 0.107 - 0.012 * t, -0.06 - 0.48 * t, 1);
      }

      for (int i = 0; i < 14; i++) {
         double t = i / 13.0;
         add(feathers, 0.025 + 1.07 * t, -0.08 - 0.64 * t, 0.122, 0.27 + 0.08 * Math.sin(t * Math.PI), 0.084, -0.1 - 0.91 * t, 2);
      }

      return List.copyOf(feathers);
   }

   private static void add(List<AngelWingGeometry.Feather> list, double x, double y, double z, double length, double width, double angle, int row) {
      list.add(new AngelWingGeometry.Feather((float)x, (float)y, (float)z, (float)length, (float)width, (float)angle, row));
   }

   public static float width(AngelWingGeometry.Feather f, float t) {
      return (float)(f.width() * Math.pow(Math.sin(Math.PI * (0.025 + 0.975 * Math.clamp(t, 0.0F, 1.0F))), 0.58));
   }

   private AngelWingGeometry() {
   }

   public record Feather(float x, float y, float z, float length, float width, float angle, int row) {
   }
}
