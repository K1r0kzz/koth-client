package dev.koth.combatengine.client.rendering.impl.opengl.instanced;

public final class GlLiquidGlass {
   private float x;
   private float y;
   private float width;
   private float height;
   private float radius = 6.0F;
   private float blur = 8.0F;
   private int tint = 1090519039;
   private float border = 1.0F;

   public void setBounds(float x, float y, float width, float height) {
      this.x = x;
      this.y = y;
      this.width = Math.max(0.0F, width);
      this.height = Math.max(0.0F, height);
   }

   public void configure(float radius, float blur, int tint, float border) {
      this.radius = Math.max(0.0F, radius);
      this.blur = Math.max(0.0F, blur);
      this.tint = tint;
      this.border = Math.max(0.0F, border);
   }

   public int blurPasses() {
      return this.blur <= 0.0F ? 0 : Math.max(1, Math.min(6, (int)(this.blur / 2.0F)));
   }

   public float[] bounds() {
      return new float[]{this.x, this.y, this.width, this.height, this.radius};
   }

   public int tint() {
      return this.tint;
   }

   public float border() {
      return this.border;
   }
}
