package dev.koth.combatengine.client.ui;

import java.awt.Color;

public class ColorTheme {
   public static float PANEL_WIDTH = 120.0F;
   public static float PANEL_HEADER_HEIGHT = 18.0F;
   public static float PANEL_SPACING = 8.0F;
   public static float SCREEN_PADDING = 15.0F;
   public static float PREFERRED_PANEL_HEIGHT = 100.0F;
   public static float PANEL_BORDER_WIDTH = 3.0F;
   public static float PANEL_CORNER_RADIUS = 6.0F;
   public static Color primaryColor = new Color(0, 150, 255, 255);
   public static Color secondaryColor = new Color(10, 40, 120, 255);
   public static float LABEL_TEXT_SIZE = 12.0F;
   public static float FEATURE_ROW_HEIGHT = 16.0F;
   public static float CATEGORY_ROW_GAP = 2.0F;
   public static float ROW_HEIGHT = 16.0F;
   public static float SLIDER_ROW_HEIGHT = 24.0F;
   public static float SEARCH_GAP = 2.0F;
   public static float CONTENT_PADDING = 5.0F;
   public static float SLOT_RADIUS = 2.0F;
   public static float ROW_RADIUS = 4.0F;
   public static float CATEGORY_BODY_RADIUS = 6.0F;
   public static float TOGGLE_WIDTH = 18.0F;
   public static float TOGGLE_HEIGHT = 9.0F;
   public static float TOGGLE_KNOB_SIZE = 6.0F;
   public static float COLOR_PICKER_HEIGHT = 80.0F;
   public static float CONTROL_SPACING = 5.0F;
   public static float SHORT_TRANSITION_SECONDS = 0.15F;
   public static float LONG_TRANSITION_SECONDS = 0.2F;
   public static Color PANEL_SHADOW = new Color(0, 0, 0, 20);
   private static final Color BASE_SOFT_WHITE_170 = new Color(248, 248, 248, 170);
   private static final Color BASE_WHITE_120 = new Color(255, 255, 255, 120);
   private static final Color BASE_WHITE_180 = new Color(255, 255, 255, 180);
   private static final Color BASE_WHITE_220 = new Color(255, 255, 255, 220);
   private static final Color BASE_COOL_GRAY_200 = new Color(180, 180, 190, 200);
   private static final Color BASE_SOFT_WHITE_140 = new Color(248, 248, 248, 140);
   private static final Color BASE_WHITE_200 = new Color(255, 255, 255, 200);
   private static final Color BASE_NEUTRAL_GRAY_100 = new Color(174, 174, 178, 100);
   private static final Color BASE_WHITE_250 = new Color(255, 255, 255, 250);
   private static final Color BASE_WHITE_100 = new Color(255, 255, 255, 100);
   private static final Color BASE_NEUTRAL_GRAY_160 = new Color(174, 174, 178, 160);
   private static final Color BASE_WHITE_40 = new Color(255, 255, 255, 40);
   private static final Color BASE_WHITE_70 = new Color(255, 255, 255, 70);
   private static final Color BASE_WHITE_30 = new Color(255, 255, 255, 30);
   private static final Color BASE_INK_240 = new Color(32, 32, 48, 240);
   private static final Color BASE_INK_176 = new Color(48, 48, 64, 176);
   private static final Color BASE_INK_112 = new Color(80, 80, 96, 112);
   public static Color PANEL_FOREGROUND = BASE_SOFT_WHITE_170;
   public static Color TOOLTIP_BACKGROUND = BASE_SOFT_WHITE_140;
   public static Color DIM_FOREGROUND = BASE_WHITE_120;
   public static Color MEDIUM_FOREGROUND = BASE_WHITE_180;
   public static Color BRIGHT_FOREGROUND = BASE_WHITE_220;
   public static Color TOOLTIP_BORDER = BASE_COOL_GRAY_200;
   public static Color SLIDER_FILL = BASE_WHITE_200;
   public static Color SLOT_BACKGROUND = BASE_NEUTRAL_GRAY_100;
   public static Color TOGGLE_KNOB = BASE_WHITE_250;
   public static Color FAINT_FOREGROUND = BASE_WHITE_100;
   public static Color TOGGLE_OFF = BASE_NEUTRAL_GRAY_160;
   public static Color TOGGLE_ON = new Color(0, 122, 255, 180);
   public static Color KNOB_SHADOW = new Color(0, 0, 0, 40);
   public static Color ROW_BACKGROUND = BASE_WHITE_40;
   public static Color ROW_HOVER = BASE_WHITE_70;
   public static Color ROW_ACCENT = new Color(0, 122, 255, 120);
   public static Color REGISTRY_BACKGROUND = BASE_WHITE_30;
   public static Color REGISTRY_SURFACE = BASE_WHITE_30;
   public static Color FEATURE_CARD_BACKGROUND = BASE_WHITE_30;
   public static float ROW_INDENT = 4.0F;
   public static float MAX_PANEL_HEIGHT = 400.0F;
   public static float SCROLL_SPEED = 6.7F;
   public static float HALF_PIXEL = 0.5F;
   public static float VISIBLE_ANIMATION_THRESHOLD = 0.01F;
   public static float ANIMATION_EPSILON = 0.001F;
   public static float INPUT_ANIMATION_THRESHOLD = 0.9F;
   public static Color SELECTED_OPTION_TEXT = BASE_INK_240;
   public static Color PRIMARY_TEXT = BASE_INK_176;
   public static Color SECONDARY_TEXT = BASE_INK_112;
   public static Color TAB_ACTIVE_TEXT = new Color(255, 255, 255, 240);
   public static Color foregroundColor = new Color(0, 122, 255, 40);
   public static Object activeInteractionOwner = null;

   public static Color blend(Color from, Color to, float amount) {
      return new Color(
         (int)(from.getRed() + (to.getRed() - from.getRed()) * amount),
         (int)(from.getGreen() + (to.getGreen() - from.getGreen()) * amount),
         (int)(from.getBlue() + (to.getBlue() - from.getBlue()) * amount),
         (int)(from.getAlpha() + (to.getAlpha() - from.getAlpha()) * amount)
      );
   }

   public static int replaceAlpha(int argb, int alpha) {
      return argb & 16777215 | alpha << 24;
   }

   public static Color withAlpha(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
   }

   public static boolean contains(float x, float y, float width, float height, float mouseX, float mouseY) {
      return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
   }

   public static int multiplyAlpha(int argb, float opacity) {
      return (int)((argb >>> 24) * opacity) << 24 | argb & 16777215;
   }

   public static int toArgb(Color color) {
      return color.getRGB();
   }

   public static int multiplyAlpha(Color color, float opacity) {
      return multiplyAlpha(color.getRGB(), opacity);
   }

   public static Color bootstrapForegroundColor() {
      return foregroundColor;
   }

   public static Color bootstrapPrimaryColor() {
      return primaryColor;
   }

   public static Color bootstrapSecondaryColor() {
      return secondaryColor;
   }
}
