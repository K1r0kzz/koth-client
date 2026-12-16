package dev.koth.engine.utils.visualfx;

public record ShulkerPreviewLayout(double x, double y, double scale, int height) {
   public static final int WIDTH = 174;

   public static ShulkerPreviewLayout place(int mx, int my, int screenWidth, int screenHeight, double desired, int height) {
      double scale = Math.min(desired, Math.min(Math.max(1, screenWidth - 8) / 174.0, (double)Math.max(1, screenHeight - 8) / height));
      double w = 174.0 * scale;
      double h = height * scale;
      double x = mx + 12;
      double y = my - 12;
      if (x + w > screenWidth - 4) {
         x = mx - w - 12.0;
      }

      x = Math.max(0.0, Math.min(x, screenWidth - w));
      y = Math.max(0.0, Math.min(y, screenHeight - h));
      return new ShulkerPreviewLayout(x, y, scale, height);
   }

   public boolean contains(double mx, double my) {
      return mx >= this.x && mx < this.x + 174.0 * this.scale && my >= this.y && my < this.y + this.height * this.scale;
   }

   public int slot(double mx, double my, int top) {
      double xx = (mx - this.x) / this.scale - 6.0;
      double yy = (my - this.y) / this.scale - top;
      return !(xx < 0.0) && !(xx >= 162.0) && !(yy < 0.0) && !(yy >= 54.0) ? (int)(yy / 18.0) * 9 + (int)(xx / 18.0) : -1;
   }
}
