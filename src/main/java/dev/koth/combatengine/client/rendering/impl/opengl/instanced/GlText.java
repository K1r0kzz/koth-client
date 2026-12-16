package dev.koth.combatengine.client.rendering.impl.opengl.instanced;

public final class GlText {
   private static final int FLOATS = 8;
   private final float[] data;
   private int count;
   private final int capacity;

   public GlText(int capacity) {
      this.capacity = Math.max(1, capacity);
      this.data = new float[this.capacity * 8];
   }

   public boolean add(float x, float y, float scale, float width, int argb) {
      if (this.count < this.capacity && !(scale <= 0.0F)) {
         int base = this.count * 8;
         this.data[base] = x;
         this.data[base + 1] = y;
         this.data[base + 2] = scale;
         this.data[base + 3] = width;
         this.data[base + 4] = (argb >> 16 & 0xFF) / 255.0F;
         this.data[base + 5] = (argb >> 8 & 0xFF) / 255.0F;
         this.data[base + 6] = (argb & 0xFF) / 255.0F;
         this.data[base + 7] = (argb >>> 24 & 0xFF) / 255.0F;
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
