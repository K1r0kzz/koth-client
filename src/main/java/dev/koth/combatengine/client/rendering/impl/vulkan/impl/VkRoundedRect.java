package dev.koth.combatengine.client.rendering.impl.vulkan.impl;

public final class VkRoundedRect {
   private static final int FLOATS = 8;
   private final float[] data;
   private int count;

   public VkRoundedRect(int capacity) {
      this.data = new float[Math.max(1, capacity) * 8];
   }

   public boolean add(float x, float y, float width, float height, float radius, int argb) {
      if ((this.count + 1) * 8 <= this.data.length && !(width <= 0.0F) && !(height <= 0.0F)) {
         int base = this.count * 8;
         this.data[base] = x;
         this.data[base + 1] = y;
         this.data[base + 2] = width;
         this.data[base + 3] = height;
         this.data[base + 4] = Math.max(0.0F, Math.min(Math.min(width, height) * 0.5F, radius));
         this.data[base + 5] = (argb & 16777215) / 1.6777216E7F;
         this.data[base + 6] = (argb >>> 24 & 0xFF) / 255.0F;
         this.data[base + 7] = 0.0F;
         this.count++;
         return true;
      } else {
         return false;
      }
   }

   public int count() {
      return this.count;
   }

   public float[] data() {
      return this.data;
   }

   public void clear() {
      this.count = 0;
   }
}
