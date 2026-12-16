package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.ModuleLiterals;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatSetting;

public class SkyShaders extends Module {
   private static final CharSequence AURORA_LABEL = ModuleLiterals.literal("Aurora");
   private static final CharSequence TWILIGHT_LABEL = ModuleLiterals.literal("Twilight");
   public static final int NEBULA = 0;
   public static final int AURORA = 1;
   public static final int TWILIGHT = 2;
   private static ChoiceSetting mode;
   private static BooleanSetting customColors;
   private static ColorSetting primaryColor;
   private static ColorSetting secondaryColor;
   private static FloatSetting speed;
   private static FloatSetting brightness;
   private static FloatSetting stars;
   private static BooleanSetting sunAndMoon;
   private static BooleanSetting endDimension;
   private static String customColorsTooltip;
   private static String colorTooltip;
   private static String speedTooltip;
   private static final float[][] PRIMARY_PALETTES = new float[][]{{0.27F, 0.75F, 0.59F}, {0.35F, 1.0F, 0.62F}, {0.24F, 0.2F, 0.58F}};
   private static final float[][] SECONDARY_PALETTES = new float[][]{{0.14F, 0.22F, 0.43F}, {0.55F, 0.3F, 1.0F}, {0.62F, 0.48F, 0.76F}};

   public SkyShaders() {
      super(new ModuleInfo(CatalogText.literal("Sky Shaders"), CatalogText.literal("Replaces the sky with a procedural shader"), ModuleCategory.RENDER));
   }

   @Override
   public void postInitialize() {
      primaryColor.setVisibilityPredicate(ignored -> customColors.getValue());
      secondaryColor.setVisibilityPredicate(ignored -> customColors.getValue());
      if (customColorsTooltip == null) {
         customColorsTooltip = "Appearance";
      }

      customColors.tooltip(customColorsTooltip);
      if (colorTooltip == null) {
         colorTooltip = "Appearance";
      }

      primaryColor.tooltip(colorTooltip);
      secondaryColor.tooltip(colorTooltip);
      if (speedTooltip == null) {
         speedTooltip = "Timing";
      }

      speed.tooltip(speedTooltip);
   }

   public static int getShaderMode() {
      if (mode.isSelected(AURORA_LABEL)) {
         return 1;
      } else {
         return mode.isSelected(TWILIGHT_LABEL) ? 2 : 0;
      }
   }

   public static float getPrimaryChannel(int channel) {
      return customColors.getValue() ? getColorChannel(primaryColor, channel) : PRIMARY_PALETTES[getShaderMode()][channel];
   }

   public static float getSecondaryChannel(int channel) {
      return customColors.getValue() ? getColorChannel(secondaryColor, channel) : SECONDARY_PALETTES[getShaderMode()][channel];
   }

   private static float getColorChannel(ColorSetting color, int channel) {
      int value = switch (channel) {
         case 0 -> color.getRed();
         case 1 -> color.getGreen();
         default -> color.getBlue();
      };
      return value / 255.0F;
   }

   public static float getSpeed() {
      return speed.getValue();
   }

   public static float getBrightness() {
      return brightness.getValue();
   }

   public static float getStars() {
      return stars.getValue();
   }

   public static boolean shouldRenderSunAndMoon() {
      return sunAndMoon.getValue();
   }

   public static boolean shouldRenderInEnd() {
      return endDimension.getValue();
   }

   public static void appendBootstrapSettings(SkyShaders Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, customColors);
      CatalogSettings.append(Module, primaryColor);
      CatalogSettings.append(Module, secondaryColor);
      CatalogSettings.append(Module, speed);
      CatalogSettings.append(Module, brightness);
      CatalogSettings.append(Module, stars);
      CatalogSettings.append(Module, sunAndMoon);
      CatalogSettings.append(Module, endDimension);
   }

   public static void assignBootstrapSettings(
      SkyShaders Module,
      FloatSetting preparedStars,
      ChoiceSetting preparedMode,
      ColorSetting preparedSecondaryColor,
      BooleanSetting preparedEndDimension,
      FloatSetting preparedBrightness,
      BooleanSetting preparedCustomColors,
      BooleanSetting preparedSunAndMoon,
      FloatSetting preparedSpeed,
      ColorSetting preparedPrimaryColor
   ) {
      stars = preparedStars;
      mode = preparedMode;
      secondaryColor = preparedSecondaryColor;
      endDimension = preparedEndDimension;
      brightness = preparedBrightness;
      customColors = preparedCustomColors;
      sunAndMoon = preparedSunAndMoon;
      speed = preparedSpeed;
      primaryColor = preparedPrimaryColor;
   }
}
