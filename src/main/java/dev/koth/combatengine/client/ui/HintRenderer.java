package dev.koth.combatengine.client.ui;

import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import java.util.ArrayList;
import java.util.List;

public final class HintRenderer {
   private static final long HOVER_DELAY_MILLIS = 250L;
   private static final float FONT_SIZE = 7.0F;
   private static final float MAX_LINE_WIDTH = 220.0F;
   private static final float HORIZONTAL_PADDING = 5.0F;
   private static final float VERTICAL_PADDING = 4.0F;
   private static final float CURSOR_OFFSET = 0.0F;
   private static final float SCREEN_MARGIN = 4.0F;
   private static final float LINE_HEIGHT = 9.0F;
   private static Object hoveredOwner;
   private static long hoverStartedAtMillis;
   private static Object pendingOwner;
   private static CharSequence pendingDescription;
   private static int pendingMouseX;
   private static int pendingMouseY;

   private HintRenderer() {
   }

   public static void offer(Object owner, CharSequence label, CharSequence description, int mouseX, int mouseY) {
      if (owner != null && description != null && !description.isEmpty()) {
         pendingOwner = owner;
         pendingDescription = description;
         pendingMouseX = mouseX;
         pendingMouseY = mouseY;
      }
   }

   public static void render(UiRenderer renderer, int viewportWidth, int viewportHeight, TextureView backdrop) {
      Object owner = pendingOwner;
      CharSequence description = pendingDescription;
      int mouseX = pendingMouseX;
      int mouseY = pendingMouseY;
      pendingOwner = null;
      pendingDescription = null;
      if (owner == null) {
         hoveredOwner = null;
      } else {
         long now = System.currentTimeMillis();
         if (owner != hoveredOwner) {
            hoveredOwner = owner;
            hoverStartedAtMillis = now;
         } else if (now - hoverStartedAtMillis >= 250L) {
            FontAsset font = FontAsset.INTER_SEMI_BOLD;
            if (font != null) {
               List<CharSequence> lines = wrapLines(description, font, 7.0F, 220.0F);
               float contentWidth = 0.0F;

               for (CharSequence line : lines) {
                  contentWidth = Math.max(contentWidth, font.measureText(line, 7.0F));
               }

               if (!(contentWidth <= 0.0F)) {
                  float width = contentWidth + 10.0F;
                  float contentHeight = lines.size() * 9.0F;
                  float height = 8.0F + contentHeight;
                  float x = mouseX + 0.0F;
                  float y = mouseY - height - 0.0F;
                  if (x + width > viewportWidth - 4.0F) {
                     x = mouseX - width - 0.0F;
                  }

                  if (y < 4.0F) {
                     y = mouseY + 0.0F;
                  }

                  if (x < 4.0F) {
                     x = 4.0F;
                  }

                  if (y + height > viewportHeight - 4.0F) {
                     y = viewportHeight - height - 4.0F;
                  }

                  int borderColor = ColorTheme.TOOLTIP_BORDER.getRGB();
                  int backgroundColor = ColorTheme.TOOLTIP_BACKGROUND.getRGB();
                  int textColor = ColorTheme.SELECTED_OPTION_TEXT.getRGB();
                  float radius = ColorTheme.SLOT_RADIUS;
                  if (backdrop != null) {
                     renderer.drawBackdrop(backdrop, x, y, width, height, radius, 1.0F);
                  }

                  renderer.drawRoundedRect(x, y, width, height, radius, borderColor);
                  renderer.drawRoundedRect(x + 1.0F, y + 1.0F, width - 2.0F, height - 2.0F, Math.max(0.0F, radius - 1.0F), backgroundColor);
                  float textX = x + 5.0F;
                  float textY = y + 4.0F;

                  for (CharSequence line : lines) {
                     renderer.drawText(font, line, textX, textY, 7.0F, textColor);
                     textY += 9.0F;
                  }
               }
            }
         }
      }
   }

   public static void reset() {
      hoveredOwner = null;
      hoverStartedAtMillis = 0L;
      pendingOwner = null;
      pendingDescription = null;
   }

   private static List<CharSequence> wrapLines(CharSequence text, FontAsset font, float size, float maximumWidth) {
      List<CharSequence> lines = new ArrayList<>();
      if (text != null && !text.isEmpty()) {
         int cursor = 0;
         int lineStart = -1;
         int lineEnd = -1;

         while (cursor < text.length()) {
            while (cursor < text.length() && text.charAt(cursor) == ' ') {
               cursor++;
            }

            if (cursor >= text.length()) {
               break;
            }

            int wordStart = cursor;

            while (cursor < text.length() && text.charAt(cursor) != ' ') {
               cursor++;
            }

            if (lineStart < 0) {
               lineStart = wordStart;
               lineEnd = cursor;
            } else {
               CharSequence candidate = text.subSequence(lineStart, cursor);
               if (font.measureText(candidate, size) <= maximumWidth) {
                  lineEnd = cursor;
               } else {
                  lines.add(text.subSequence(lineStart, lineEnd));
                  lineStart = wordStart;
                  lineEnd = cursor;
               }
            }
         }

         if (lineStart >= 0) {
            lines.add(text.subSequence(lineStart, lineEnd));
         }

         return lines;
      } else {
         return lines;
      }
   }
}
