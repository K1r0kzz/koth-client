package dev.koth.engine.gui;

import net.minecraft.client.gui.DrawContext;

public final class GlassGuiStyle {
   public static final int ACCENT = -5986817;
   public static final int WINDOW = -284159722;
   public static final int RAIL = -351005156;
   public static final int CARD = -1356848084;
   public static final int HEADER = -1676076253;
   public static final int SELECTION = -13355451;
   public static final int BORDER = 871691511;
   public static final int OPEN_MS = 450;
   public static final int CLOSE_MS = 200;

   private GlassGuiStyle() {
   }

   public static void drawWindow(DrawContext context, float x, float y, float width, float height) {
      MatrixPeekUtilsRender.renderMatrixPeek(context, x, y + 4.0F, width, height, 16.0F, -1124073472, 13.0F, 0.64F);
      MatrixPeekUtilsRender.render(context, x, y, width, height, 16.0F, -284159722, 871691511);
      reflection(context, x, y, width, height, 0.24F, 0.44F, 0.1F, 0.42F, 394646975, 25.0F);
      reflection(context, x, y, width, height, 0.73F, 0.54F, 0.11F, 0.45F, 629524947, 28.0F);
      reflection(context, x, y, width, height, 0.5F, 0.78F, 0.74F, 0.08F, 780519891, 22.0F);
      reflection(context, x, y, width, height, 0.52F, 0.87F, 0.65F, 0.028F, 512656870, 14.0F);
   }

   private static void reflection(
      DrawContext context,
      float x,
      float y,
      float width,
      float height,
      float centerX,
      float centerY,
      float widthRatio,
      float heightRatio,
      int color,
      float softness
   ) {
      float bandWidth = width * widthRatio;
      float bandHeight = height * heightRatio;
      MatrixPeekUtilsRender.renderMatrixPeek(
         context,
         x + width * centerX - bandWidth / 2.0F,
         y + height * centerY - bandHeight / 2.0F,
         bandWidth,
         bandHeight,
         Math.min(bandWidth, bandHeight) / 2.0F,
         color,
         softness,
         0.74F
      );
   }
}
