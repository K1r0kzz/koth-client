package dev.koth.combatengine.client.settings;

import java.awt.Color;
import java.util.function.Predicate;

public class ColorSetting extends Setting {
   private int red;
   private int green;
   private int blue;
   private int alpha;
   private float hue;
   private float saturation;
   private float brightness;
   private boolean alphaMode = true;

   public ColorSetting(CharSequence label, int red, int green, int blue, int alpha) {
      super(label);
      this.red = clampByte(red);
      this.green = clampByte(green);
      this.blue = clampByte(blue);
      this.alpha = clampByte(alpha);
      this.updateHsv();
   }

   public ColorSetting(CharSequence label, int red, int green, int blue, int alpha, Predicate<Object> visibleWhen) {
      super(label, visibleWhen);
      this.red = clampByte(red);
      this.green = clampByte(green);
      this.blue = clampByte(blue);
      this.alpha = clampByte(alpha);
      this.updateHsv();
   }

   public ColorSetting(CharSequence label, int red, int green, int blue, int alpha, boolean alphaMode) {
      this(label, red, green, blue, alpha);
      this.alphaMode = alphaMode;
   }

   public ColorSetting(CharSequence label, int red, int green, int blue, int alpha, boolean alphaMode, Predicate<Object> visibleWhen) {
      this(label, red, green, blue, alpha, visibleWhen);
      this.alphaMode = alphaMode;
   }

   public ColorSetting(CharSequence label, int red, int green, int blue, int alpha, Predicate<Object> visibleWhen, boolean alphaMode) {
      this(label, red, green, blue, alpha, alphaMode, visibleWhen);
   }

   public ColorSetting(CharSequence label, Color color) {
      this(label, color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha());
   }

   public ColorSetting(CharSequence label, Color color, boolean alphaMode) {
      this(label, color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha(), alphaMode);
   }

   public ColorSetting(CharSequence label, int argb) {
      super(label);
      this.setArgb(argb);
   }

   public ColorSetting(CharSequence label, int argb, Predicate<Object> visibleWhen) {
      super(label, visibleWhen);
      this.setArgb(argb);
   }

   public ColorSetting(CharSequence label, int argb, boolean alphaMode) {
      super(label);
      this.alphaMode = alphaMode;
      this.setArgb(argb);
   }

   public ColorSetting(CharSequence label, int argb, Predicate<Object> visibleWhen, boolean alphaMode) {
      super(label, visibleWhen);
      this.alphaMode = alphaMode;
      this.setArgb(argb);
   }

   public ColorSetting(String label, int red, int green, int blue, int alpha) {
      this((CharSequence)label, red, green, blue, alpha);
   }

   public ColorSetting(String label, int red, int green, int blue, int alpha, Predicate<Object> visibleWhen) {
      this((CharSequence)label, red, green, blue, alpha, visibleWhen);
   }

   public ColorSetting(String label, int argb) {
      this((CharSequence)label, argb);
   }

   public ColorSetting(String label, int argb, Predicate<Object> visibleWhen) {
      this((CharSequence)label, argb, visibleWhen);
   }

   public ColorSetting(String label, int red, int green, int blue, int alpha, boolean alphaMode) {
      this((CharSequence)label, red, green, blue, alpha, alphaMode);
   }

   public ColorSetting(String label, int red, int green, int blue, int alpha, Predicate<Object> visibleWhen, boolean alphaMode) {
      this((CharSequence)label, red, green, blue, alpha, visibleWhen, alphaMode);
   }

   public ColorSetting(String label, int argb, boolean alphaMode) {
      this((CharSequence)label, argb, alphaMode);
   }

   public ColorSetting(String label, int argb, Predicate<Object> visibleWhen, boolean alphaMode) {
      this((CharSequence)label, argb, visibleWhen, alphaMode);
   }

   private static int clampByte(int channel) {
      return Math.max(0, Math.min(255, channel));
   }

   public void setRed(int value) {
      this.red = clampByte(value);
      this.updateHsv();
      this.notifyChanged();
   }

   public void setRedSilently(int value) {
      this.red = clampByte(value);
      this.updateHsv();
   }

   public void setGreen(int value) {
      this.green = clampByte(value);
      this.updateHsv();
      this.notifyChanged();
   }

   public void setGreenSilently(int value) {
      this.green = clampByte(value);
      this.updateHsv();
   }

   public void setBlue(int value) {
      this.blue = clampByte(value);
      this.updateHsv();
      this.notifyChanged();
   }

   public void setBlueSilently(int value) {
      this.blue = clampByte(value);
      this.updateHsv();
   }

   public void setAlpha(int value) {
      this.alpha = clampByte(value);
      this.notifyChanged();
   }

   public void setAlphaSilently(int value) {
      this.alpha = clampByte(value);
   }

   public void setArgb(int argb) {
      this.alpha = argb >> 24 & 0xFF;
      this.red = argb >> 16 & 0xFF;
      this.green = argb >> 8 & 0xFF;
      this.blue = argb & 0xFF;
      this.updateHsv();
      this.notifyChanged();
   }

   public void setRgb(int rgb) {
      this.red = rgb >> 16 & 0xFF;
      this.green = rgb >> 8 & 0xFF;
      this.blue = rgb & 0xFF;
      this.updateHsv();
      this.notifyChanged();
   }

   public int getRgb() {
      return this.red << 16 | this.green << 8 | this.blue;
   }

   public int getArgb() {
      return this.alpha << 24 | this.red << 16 | this.green << 8 | this.blue;
   }

   public float[] getHsv() {
      return new float[]{this.hue, this.saturation, this.brightness};
   }

   public void setHsv(float hue, float saturation, float brightness) {
      this.applyHsv(hue, saturation, brightness);
      this.notifyChanged();
   }

   public void setHsvSilently(float hue, float saturation, float brightness) {
      this.applyHsv(hue, saturation, brightness);
   }

   private void applyHsv(float hue, float saturation, float brightness) {
      this.hue = wrapHue(hue);
      this.saturation = clampUnit(saturation);
      this.brightness = clampUnit(brightness);
      int rgb = hsvToRgb(this.hue, this.saturation, this.brightness);
      this.red = rgb >> 16 & 0xFF;
      this.green = rgb >> 8 & 0xFF;
      this.blue = rgb & 0xFF;
   }

   public void setHue(float value) {
      this.setHsv(value, this.saturation, this.brightness);
      this.notifyChanged();
   }

   public void setSaturation(float value) {
      this.setHsv(this.hue, value, this.brightness);
      this.notifyChanged();
   }

   public void setBrightness(float value) {
      this.setHsv(this.hue, this.saturation, value);
      this.notifyChanged();
   }

   private void updateHsv() {
      float[] hsv = rgbToHsv(this.red, this.green, this.blue);
      this.hue = hsv[0];
      this.saturation = hsv[1];
      this.brightness = hsv[2];
   }

   private static float clampUnit(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   private static float wrapHue(float value) {
      if (Float.isNaN(value)) {
         return 0.0F;
      } else {
         float wrapped = value % 1.0F;
         if (wrapped < 0.0F) {
            wrapped++;
         }

         if (wrapped == 0.0F && value > 0.0F) {
            return Math.nextDown(1.0F);
         } else {
            return !(wrapped < 1.0F) ? Math.nextDown(1.0F) : wrapped;
         }
      }
   }

   private static float[] rgbToHsv(int red, int green, int blue) {
      float r = red / 255.0F;
      float g = green / 255.0F;
      float b = blue / 255.0F;
      float maximum = Math.max(r, Math.max(g, b));
      float minimum = Math.min(r, Math.min(g, b));
      float difference = maximum - minimum;
      float h = 0.0F;
      float s = maximum == 0.0F ? 0.0F : difference / maximum;
      if (difference != 0.0F) {
         if (maximum == r) {
            h = (g - b) / difference + (g < b ? 6.0F : 0.0F);
         } else if (maximum == g) {
            h = (b - r) / difference + 2.0F;
         } else {
            h = (r - g) / difference + 4.0F;
         }

         h /= 6.0F;
      }

      return new float[]{h, s, maximum};
   }

   private static int hsvToRgb(float hue, float saturation, float brightness) {
      int r = 0;
      int g = 0;
      int b = 0;
      if (saturation == 0.0F) {
         r = g = b = (int)(brightness * 255.0F + 0.5F);
      } else {
         float boundedHue = !(hue < 1.0F) ? 0.9999F : (hue < 0.0F ? 0.0F : hue);
         float sector = (boundedHue - (float)Math.floor(boundedHue)) * 6.0F;
         float fraction = sector - (float)Math.floor(sector);
         float p = brightness * (1.0F - saturation);
         float q = brightness * (1.0F - saturation * fraction);
         float t = brightness * (1.0F - saturation * (1.0F - fraction));
         switch ((int)sector) {
            case 0:
               r = toByte(brightness);
               g = toByte(t);
               b = toByte(p);
               break;
            case 1:
               r = toByte(q);
               g = toByte(brightness);
               b = toByte(p);
               break;
            case 2:
               r = toByte(p);
               g = toByte(brightness);
               b = toByte(t);
               break;
            case 3:
               r = toByte(p);
               g = toByte(q);
               b = toByte(brightness);
               break;
            case 4:
               r = toByte(t);
               g = toByte(p);
               b = toByte(brightness);
               break;
            case 5:
               r = toByte(brightness);
               g = toByte(p);
               b = toByte(q);
         }
      }

      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static int toByte(float value) {
      return (int)(value * 255.0F + 0.5F);
   }

   public int getRed() {
      return this.red;
   }

   public int getGreen() {
      return this.green;
   }

   public int getBlue() {
      return this.blue;
   }

   public int getAlpha() {
      return this.alpha;
   }

   public float getHue() {
      return this.hue;
   }

   public float getSaturation() {
      return this.saturation;
   }

   public float getBrightness() {
      return this.brightness;
   }

   public float getRedFraction() {
      return this.red / 255.0F;
   }

   public float getGreenFraction() {
      return this.green / 255.0F;
   }

   public float getBlueFraction() {
      return this.blue / 255.0F;
   }

   public float getAlphaFraction() {
      return this.alpha / 255.0F;
   }

   public boolean isAlphaMode() {
      return this.alphaMode;
   }

   public void setAlphaMode(boolean enabled) {
      this.alphaMode = enabled;
   }

   @Override
   public String getTypeId() {
      return "clr";
   }
}
