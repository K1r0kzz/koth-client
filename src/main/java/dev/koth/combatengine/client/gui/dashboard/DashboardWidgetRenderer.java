package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.render.font.FontAsset;

public final class DashboardWidgetRenderer {
   private final DashboardPainter painter;

   public DashboardWidgetRenderer(DashboardPainter painter) {
      this.painter = painter;
   }

   public void section(float x, float y, float width, float height, float headerHeight, CharSequence title) {
      this.painter.backdropPanel(x, y, width, height, 8.0F, -234091508, 0.0F, 0);
      this.painter.panel(x, y, width, headerHeight, 6.0F, -15000805, 1.0F, -14079703);
      this.painter.text(FontAsset.INTER, title, x + 15.0F, y + 10.0F, 13.0F, -4144960);
   }

   public void borderedPanel(float x, float y, float width, float height, float radius, int fill, int border) {
      this.painter.panel(x, y, width, height, radius, fill, 1.0F, border);
   }

   public void centeredText(FontAsset font, CharSequence text, float centerX, float y, float size, int color) {
      float width = this.painter.textWidth(font, text, size);
      this.painter.text(font, text, centerX - width * 0.5F, y, size, color);
   }

   public void rightAlignedText(FontAsset font, CharSequence text, float right, float y, float size, int color) {
      float width = this.painter.textWidth(font, text, size);
      this.painter.text(font, text, right - width, y, size, color);
   }

   public void editorScrollbar(int lineCount, float displayedFirstLine) {
      int visibleLines = 35;
      if (lineCount > visibleLines) {
         float top = 104.0F;
         float trackHeight = 828.0F;
         float thumbHeight = Math.max(40.0F, trackHeight * visibleLines / lineCount);
         float scrollRange = Math.max(1, lineCount - visibleLines);
         float thumbY = top + (trackHeight - thumbHeight) * displayedFirstLine / scrollRange;
         this.painter.roundedRect(1883.0F, top, 3.0F, trackHeight, 1.5F, 184549375);
         this.painter.roundedRect(1882.0F, thumbY, 5.0F, thumbHeight, 2.5F, 1090519039);
      }
   }

   public void smallChevron(DashboardIcon icon, float centerX, float centerY, boolean enabled) {
      int tint = enabled ? -6710887 : 1090519039;
      this.painter.icon(icon, centerX - 3.75F, centerY - 2.25F, 7.5F, 4.5F, 1.0F, tint);
   }
}
