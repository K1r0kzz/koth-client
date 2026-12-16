package dev.koth.combatengine.client.rendering.impl.vulkan.impl;

public final class VkAlphaSlider {
   private float x;
   private float y;
   private float width = 80.0F;
   private int alpha = 255;

   public void setBounds(float x, float y, float width) {
      this.x = x;
      this.y = y;
      this.width = Math.max(1.0F, width);
   }

   public boolean setFromCursor(float mouseX) {
      int next = Math.round(Math.max(0.0F, Math.min(1.0F, (mouseX - this.x) / this.width)) * 255.0F);
      if (next == this.alpha) {
         return false;
      } else {
         this.alpha = next;
         return true;
      }
   }

   public int alpha() {
      return this.alpha;
   }

   public float[] quad() {
      return new float[]{this.x, this.y, this.width, 6.0F};
   }
}
