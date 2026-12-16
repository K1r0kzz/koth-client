package dev.koth.combatengine.client.rendering.impl.opengl.instanced;

import java.awt.Color;

public final class GlSBPicker {
   private float x;
   private float y;
   private float size = 60.0F;
   private float saturation = 1.0F;
   private float brightness = 1.0F;

   public void setBounds(float x, float y, float size) {
      this.x = x;
      this.y = y;
      this.size = Math.max(1.0F, size);
   }

   public boolean setFromCursor(float mouseX, float mouseY) {
      float nextSaturation = Math.max(0.0F, Math.min(1.0F, (mouseX - this.x) / this.size));
      float nextBrightness = 1.0F - Math.max(0.0F, Math.min(1.0F, (mouseY - this.y) / this.size));
      if (Math.abs(nextSaturation - this.saturation) < 1.0E-4F && Math.abs(nextBrightness - this.brightness) < 1.0E-4F) {
         return false;
      } else {
         this.saturation = nextSaturation;
         this.brightness = nextBrightness;
         return true;
      }
   }

   public float saturation() {
      return this.saturation;
   }

   public float brightness() {
      return this.brightness;
   }

   public int colorAt(float hue) {
      return Color.HSBtoRGB(hue, this.saturation, this.brightness);
   }
}
