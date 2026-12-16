package dev.koth.combatengine.client.gui.dashboard;

public final class DashboardColorPicker {
   private DashboardColorPicker() {
   }

   public static float saturation(int color) {
      float value = DashboardColors.brightness(color);
      if (value <= 0.0F) {
         return 0.0F;
      } else {
         float minimum = Math.min(color >> 16 & 0xFF, Math.min(color >> 8 & 0xFF, color & 0xFF)) / 255.0F;
         return (value - minimum) / value;
      }
   }

   public static float hue(int color) {
      float red = (color >> 16 & 0xFF) / 255.0F;
      float green = (color >> 8 & 0xFF) / 255.0F;
      float blue = (color & 0xFF) / 255.0F;
      float maximum = Math.max(red, Math.max(green, blue));
      float difference = maximum - Math.min(red, Math.min(green, blue));
      if (difference <= 1.0E-5F) {
         return 0.0F;
      } else {
         float hue;
         if (maximum == red) {
            hue = (green - blue) / difference % 6.0F;
         } else if (maximum == green) {
            hue = (blue - red) / difference + 2.0F;
         } else {
            hue = (red - green) / difference + 4.0F;
         }

         hue /= 6.0F;
         return hue < 0.0F ? hue + 1.0F : hue;
      }
   }

   public static int argb(float hue, float saturation, float value, float opacity) {
      float sectors = (hue - (float)Math.floor(hue)) * 6.0F;
      int sector = (int)Math.floor(sectors);
      float fraction = sectors - sector;
      float minimum = value * (1.0F - saturation);
      float descending = value * (1.0F - saturation * fraction);
      float ascending = value * (1.0F - saturation * (1.0F - fraction));
      float red;
      float green;
      float blue;
      switch (sector) {
         case 0:
            red = value;
            green = ascending;
            blue = minimum;
            break;
         case 1:
            red = descending;
            green = value;
            blue = minimum;
            break;
         case 2:
            red = minimum;
            green = value;
            blue = ascending;
            break;
         case 3:
            red = minimum;
            green = descending;
            blue = value;
            break;
         case 4:
            red = ascending;
            green = minimum;
            blue = value;
            break;
         default:
            red = value;
            green = minimum;
            blue = descending;
      }

      return Math.round(Math.max(0.0F, Math.min(1.0F, opacity)) * 255.0F) << 24
         | Math.round(red * 255.0F) << 16
         | Math.round(green * 255.0F) << 8
         | Math.round(blue * 255.0F);
   }
}
