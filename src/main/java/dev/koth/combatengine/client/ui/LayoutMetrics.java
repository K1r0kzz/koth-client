package dev.koth.combatengine.client.ui;

public record LayoutMetrics(float logicalWidth, float logicalHeight, float screenWidth, float screenHeight, float scale, float offsetX, float offsetY) {
   public static LayoutMetrics fit(float screenWidth, float screenHeight, float logicalWidth, float logicalHeight) {
      if (screenWidth > 0.0F && screenHeight > 0.0F && logicalWidth > 0.0F && logicalHeight > 0.0F) {
         float scale = Math.min(screenWidth / logicalWidth, screenHeight / logicalHeight);
         return new LayoutMetrics(
            logicalWidth,
            logicalHeight,
            screenWidth,
            screenHeight,
            scale,
            (screenWidth - logicalWidth * scale) * 0.5F,
            (screenHeight - logicalHeight * scale) * 0.5F
         );
      } else {
         throw new IllegalArgumentException("Canvas extents must be positive");
      }
   }

   public float toScreenX(float x) {
      return this.offsetX + x * this.scale;
   }

   public float toScreenY(float y) {
      return this.offsetY + y * this.scale;
   }

   public float toScreenLength(float length) {
      return length * this.scale;
   }

   public float toLogicalX(float x) {
      return (x - this.offsetX) / this.scale;
   }

   public float toLogicalY(float y) {
      return (y - this.offsetY) / this.scale;
   }

   public UiRect toScreen(UiRect rectangle) {
      return new UiRect(
         this.toScreenX(rectangle.x()), this.toScreenY(rectangle.y()), this.toScreenLength(rectangle.width()), this.toScreenLength(rectangle.height())
      );
   }

   public boolean contains(float x, float y) {
      return x >= 0.0F && y >= 0.0F && x <= this.logicalWidth && y <= this.logicalHeight;
   }
}
