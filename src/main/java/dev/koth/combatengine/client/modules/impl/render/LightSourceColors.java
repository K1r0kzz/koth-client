package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.settings.ColorSetting;

final class LightSourceColors {
   private LightSourceColors() {
   }

   static float[] rgba(int lightLevel, ColorSetting color) {
      float brightness = Math.min(1.0F, Math.max(0.0F, lightLevel / 15.0F));
      float alpha = 0.25F * (1.0F - brightness) + 0.7F * brightness;
      float baseRed = color.getRedFraction();
      float baseGreen = color.getGreenFraction();
      float baseBlue = color.getBlueFraction();
      float red;
      float green;
      float blue;
      if (lightLevel <= 5) {
         float progress = lightLevel / 5.0F;
         red = progress * 0.4F;
         green = progress * 0.4F;
         blue = progress * 0.4F;
      } else if (lightLevel <= 10) {
         float progress = (lightLevel - 5) / 5.0F;
         red = 0.7F + progress * 0.3F;
         green = progress * 0.6F;
         blue = progress * 0.1F;
      } else if (lightLevel <= 14) {
         float progress = (lightLevel - 10) / 4.0F;
         red = 1.0F;
         green = 0.7F + progress * 0.25F;
         blue = 0.2F + progress * 0.3F;
      } else {
         red = 1.0F;
         green = 1.0F;
         blue = 1.0F;
      }

      float blend = brightness * 0.7F;
      return new float[]{baseRed * (1.0F - blend) + red * blend, baseGreen * (1.0F - blend) + green * blend, baseBlue * (1.0F - blend) + blue * blend, alpha};
   }

   static int argb(int lightLevel, ColorSetting color) {
      float[] rgba = rgba(lightLevel, color);
      return (int)(rgba[3] * 255.0F) << 24 | (int)(rgba[0] * 255.0F) << 16 | (int)(rgba[1] * 255.0F) << 8 | (int)(rgba[2] * 255.0F);
   }
}
