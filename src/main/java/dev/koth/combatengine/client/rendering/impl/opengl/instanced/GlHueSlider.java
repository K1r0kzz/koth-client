package dev.koth.combatengine.client.rendering.impl.opengl.instanced;

import java.awt.Color;

public final class GlHueSlider {
   private float x;
   private float y;
   private float width = 80.0F;
   private float hue;

   public void setBounds(float x, float y, float width) {
      this.x = x;
      this.y = y;
      this.width = Math.max(1.0F, width);
   }

   public boolean setFromCursor(float mouseX) {
      float fraction = Math.max(0.0F, Math.min(1.0F, (mouseX - this.x) / this.width));
      if (Math.abs(fraction - this.hue) < 1.0E-4F) {
         return false;
      } else {
         this.hue = fraction;
         return true;
      }
   }

   public float hue() {
      return this.hue;
   }

   public int colorAt(float fraction) {
      return Color.HSBtoRGB(Math.max(0.0F, Math.min(1.0F, fraction)), 0.85F, 1.0F);
   }

   public float knobX() {
      return this.x + this.width * this.hue;
   }
}
