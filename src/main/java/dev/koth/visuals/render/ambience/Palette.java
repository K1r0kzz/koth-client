package dev.koth.visuals.render.ambience;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.gui.HsvColorPicker;
import java.util.List;
import java.util.Map;

public final class Palette {
   public static final String ACCENT = "Accent";
   public static final Map<String, String> RENAMED = Map.of("Lilac", "Accent");
   static final Palette LILAC = new Palette("Accent", 13481727, 11306751, 15442687);
   static final Palette KOTH = new Palette("KOTH", 9854207, 12607999, 16740054);
   static final Palette DREAM = new Palette("Dream", 16758499, 12890367, 10404095);
   public static final String CUSTOM = "Custom";
   static final List<Palette> ALL = List.of(LILAC, KOTH, DREAM);
   private static int tintedFor = Integer.MIN_VALUE;
   private static Palette lilacNow = LILAC;
   private static Palette kothgfxNow = KOTH;
   final String name;
   public final int first;
   public final int second;
   public final int accent;

   private Palette(String name, int first, int second, int accent) {
      this.name = name;
      this.first = first;
      this.second = second;
      this.accent = accent;
   }

   public static String[] names() {
      String[] names = new String[ALL.size() + 1];

      for (int i = 0; i < ALL.size(); i++) {
         names[i] = ALL.get(i).name;
      }

      names[ALL.size()] = "Custom";
      return names;
   }

   public static Palette resolve(String text, int argb) {
      text = RENAMED.getOrDefault(text, text);
      if (!text.equals(LILAC.name) && !text.equals(KOTH.name)) {
         for (Palette palette : ALL) {
            if (palette.name.equals(text)) {
               return palette;
            }
         }

         return custom(argb);
      } else {
         if (tintedFor != ClientBridge.themeGeneration()) {
            tintedFor = ClientBridge.themeGeneration();
            lilacNow = tinted(LILAC);
            kothgfxNow = tinted(KOTH);
         }

         return text.equals(LILAC.name) ? lilacNow : kothgfxNow;
      }
   }

   private static Palette tinted(Palette palette) {
      return new Palette(
         palette.name, ClientBridge.themeTint(0xFF000000 | palette.first) & 16777215, ClientBridge.themeTint(0xFF000000 | palette.second) & 16777215, ClientBridge.themeTint(0xFF000000 | palette.accent) & 16777215
      );
   }

   private static Palette custom(int argb) {
      float[] rgbToHsv = HsvColorPicker.rgbToHsv(argb);
      int first = hsv(rgbToHsv[0] - 0.035F, rgbToHsv[1] * 0.72F, Math.min(1.0F, rgbToHsv[2] * 1.08F));
      int accent = hsv(rgbToHsv[0] + 0.06F, rgbToHsv[1] * 0.9F, rgbToHsv[2]);
      return new Palette("Custom", first, argb & 16777215, accent);
   }

   private static int hsv(float hue, float sat, float val) {
      return HsvColorPicker.hsvToRgb(hue - (float)Math.floor(hue), sat, val) & 16777215;
   }
}
