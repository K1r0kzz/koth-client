package dev.koth.visuals.render;

import java.util.List;

public final class MistPalette {
   public static final MistPalette AUTUMN = new MistPalette("Autumn", 14077904, 16771272, 16759928, 922140, 16756832);
   public static final MistPalette LILAC = new MistPalette("Lilac", 13221350, 16510719, 16756944, 1183522, 16754376);
   public static final MistPalette PEARL = new MistPalette("Pearl", 13884130, 16776696, 16769206, 856861, 16761466);
   public static final MistPalette ROSE = new MistPalette("Rose", 14468300, 16772582, 16755342, 1510936, 16752762);
   static final List<MistPalette> ALL = List.of(AUTUMN, LILAC, PEARL, ROSE);
   public final String name;
   public final int shade;
   public final int sun;
   public final int lowSun;
   public final int night;
   public final int lantern;

   private MistPalette(String name, int shade, int sun, int lowSun, int night, int lantern) {
      this.name = name;
      this.shade = shade;
      this.sun = sun;
      this.lowSun = lowSun;
      this.night = night;
      this.lantern = lantern;
   }

   public static String[] names() {
      return ALL.stream().map(mistPalette -> mistPalette.name).toArray(String[]::new);
   }

   public static MistPalette byName(String text) {
      for (MistPalette mistPalette : ALL) {
         if (mistPalette.name.equals(text)) {
            return mistPalette;
         }
      }

      return AUTUMN;
   }

   public static float channel(int color, int j) {
      return (color >> 16 - 8 * j & 0xFF) / 255.0F;
   }
}
