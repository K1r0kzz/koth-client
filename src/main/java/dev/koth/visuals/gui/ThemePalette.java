package dev.koth.visuals.gui;

import dev.koth.visuals.loader.api.winter.ClientBridge;

public final class ThemePalette {
   public static int INDIGO = -10550037;
   public static int VIOLET = -7860231;
   public static int PURPLE = -4907020;
   public static int MAGENTA = -3069451;
   public static int PINK = -42279;
   public static int BG_0 = -16448502;
   public static int BG_1 = -16053995;
   public static int BG_2 = -15527900;
   public static int SURFACE = -15133395;
   public static int SURFACE_HI = -14541764;
   public static int TEXT = -592897;
   public static int TEXT_2 = -4936494;
   public static int TEXT_3 = -8620647;
   public static int GLASS_TINT = -1609692388;
   public static final int STROKE = 520093695;
   public static final int STROKE_HI = 872415231;

   private ThemePalette() {
   }

   public static void follow() {
      INDIGO = ClientBridge.themeTint(-10550037);
      VIOLET = ClientBridge.themeTint(-7860231);
      PURPLE = ClientBridge.themeTint(-4907020);
      MAGENTA = ClientBridge.themeTint(-3069451);
      PINK = ClientBridge.themeTint(-42279);
      BG_0 = ClientBridge.themeTint(-16448502);
      BG_1 = ClientBridge.themeTint(-16053995);
      BG_2 = ClientBridge.themeTint(-15527900);
      SURFACE = ClientBridge.themeTint(-15133395);
      SURFACE_HI = ClientBridge.themeTint(-14541764);
      TEXT = ClientBridge.themeTint(-592897);
      TEXT_2 = ClientBridge.themeTint(-4936494);
      TEXT_3 = ClientBridge.themeTint(-8620647);
      GLASS_TINT = ClientBridge.themeTint(-1609692388);
   }

   public static final class Palette {
      public static final int INDIGO = -10550037;
      public static final int VIOLET = -7860231;
      public static final int PURPLE = -4907020;
      public static final int MAGENTA = -3069451;
      public static final int PINK = -42279;
      public static final int BG_0 = -16448502;
      public static final int BG_1 = -16053995;
      public static final int BG_2 = -15527900;
      public static final int SURFACE = -15133395;
      public static final int SURFACE_HI = -14541764;
      public static final int TEXT = -592897;
      public static final int TEXT_2 = -4936494;
      public static final int TEXT_3 = -8620647;
      public static final int GLASS_TINT = -1609692388;

      private Palette() {
      }
   }
}
