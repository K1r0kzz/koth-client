package dev.koth.visuals.packages.client.roles;

import dev.koth.visuals.render.Canvas;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.StyleSpriteSource.Font;
import net.minecraft.util.Identifier;

public final class RolesFont {
   public static final StyleSpriteSource FONT = new Font(
      Identifier.of(
         "kothgfx",
         "roles"
      )
   );
   private static final Identifier UNIFORM = Identifier.ofVanilla(
      "uniform"
   );
   public static final int CAMERA = 128249;
   public static final int HAIR = 57345;
   public static final float CAMERA_ADVANCE = 8.0F;
   private static final int[][] CAMERA_RECTS = new int[][]{
      {4, 6, 4, 11}, {4, 12, 7, 11}, {11, 12, 4, 11}, {4, 13, 4, 4}, {12, 13, 3, 4}, {14, 14, 2, 2}, {14, 14, 5, 5}, {1, 1, 5, 10}, {1, 6, 6, 9}
   };

   private RolesFont() {
   }

   public static boolean drawn(Style style, int color) {
      if (color != 128249) {
         return false;
      } else {
         StyleSpriteSource styleSpriteSource = style.getFont();
         return styleSpriteSource.equals(StyleSpriteSource.DEFAULT) || styleSpriteSource instanceof Font drawnFont && drawnFont.id().equals(UNIFORM);
      }
   }

   public static void camera(Canvas canvas, float x, float y, float size, int color) {
      float cameraSize = 0.5F * size;
      float otherSize = y - 7.0F * size;

      for (int[] rect : CAMERA_RECTS) {
         canvas.rect(x + (rect[0] - 1) * cameraSize, otherSize + rect[2] * cameraSize, (rect[1] - rect[0] + 1) * cameraSize, (rect[3] - rect[2] + 1) * cameraSize, color);
      }
   }

   public static void cameraShadow(Canvas canvas, float x, float y, float size, int color) {
      float radius = 0.5F * size;
      float cameraShadowSize = y - 7.0F * size;
      canvas.shadow(x, cameraShadowSize + 4.0F * radius, 12.0F * radius, 8.0F * radius, radius, 3.0F * radius, color);
   }
}
