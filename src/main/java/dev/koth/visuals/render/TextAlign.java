package dev.koth.visuals.render;

public enum TextAlign {
   LEFT(0.0F),
   CENTER(0.5F),
   RIGHT(1.0F);

   public final float factor;

   private TextAlign(float factor) {
      this.factor = factor;
   }
}
