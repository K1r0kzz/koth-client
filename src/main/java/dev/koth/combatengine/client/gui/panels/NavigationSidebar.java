package dev.koth.combatengine.client.gui.panels;

import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.ui.ColorTheme;
import java.awt.Color;

public class NavigationSidebar {
   private static final float BAR_HEIGHT = 30.0F;
   private static final float BUTTON_SIZE = 24.0F;
   private static final float ICON_SIZE = 9.0F;
   private static final float BUTTON_GAP = 3.0F;
   private static final float BAR_PADDING = 3.0F;
   private static final float BAR_RADIUS = 8.0F;
   private static final float BUTTON_RADIUS = 5.0F;
   private static final float TOP_MARGIN = 6.0F;
   private NavigationPage selectedPage = NavigationPage.FEATURES;
   private final HudFeaturePreview hudPreview = new HudFeaturePreview();
   private float barX;
   private float barWidth;
   private final float[] buttonX = new float[NavigationPage.values().length];
   private final float[] buttonY = new float[NavigationPage.values().length];

   public NavigationPage getSelectedPage() {
      return this.selectedPage;
   }

   public boolean isSelected(NavigationPage page) {
      return this.selectedPage == page;
   }

   public float contentTop() {
      return 42.0F;
   }

   public void render(UiRenderer renderer, float viewportWidth, int mouseX, int mouseY, SidebarPalette palette, float opacity, TextureView backdrop) {
      NavigationPage[] pages = NavigationPage.values();
      int count = pages.length;
      this.barWidth = 6.0F + count * 24.0F + (count - 1) * 3.0F;
      this.barX = (viewportWidth - this.barWidth) / 2.0F;
      if (backdrop != null) {
         renderer.drawBackdrop(backdrop, this.barX, 6.0F, this.barWidth, 30.0F, 8.0F, opacity);
      }

      renderer.drawRoundedRect(this.barX, 6.0F, this.barWidth, 30.0F, 8.0F, ColorTheme.multiplyAlpha(palette.background().getRGB(), opacity));
      float x = this.barX + 3.0F;
      float y = 9.0F;

      for (int index = 0; index < count; index++) {
         this.buttonX[index] = x;
         this.buttonY[index] = y;
         boolean selected = pages[index] == this.selectedPage;
         boolean hovered = mouseX >= x && mouseX <= x + 24.0F && mouseY >= y && mouseY <= y + 24.0F;
         Color background = selected ? palette.selectedBackground() : (hovered ? palette.hoveredBackground() : palette.buttonBackground());
         renderer.drawRoundedRect(x, y, 24.0F, 24.0F, 5.0F, ColorTheme.multiplyAlpha(background.getRGB(), opacity));
         if (FontAsset.LUCIDE != null) {
            Color icon = selected ? palette.selectedIcon() : palette.icon();
            float iconWidth = FontAsset.LUCIDE.measureText(pages[index].icon, 9.0F);
            float iconX = x + (24.0F - iconWidth) / 2.0F;
            float iconY = y + 12.0F - 4.5F;
            renderer.drawText(FontAsset.LUCIDE, pages[index].icon, iconX, iconY, 9.0F, ColorTheme.multiplyAlpha(icon.getRGB(), opacity));
         }

         x += 27.0F;
      }
   }

   public void renderPage(UiRenderer renderer, int viewportWidth, int viewportHeight, int mouseX, int mouseY, float opacity) {
      if (this.selectedPage == NavigationPage.HUD_EDITOR) {
         this.hudPreview.render(renderer, viewportWidth, viewportHeight, mouseX, mouseY, opacity);
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (InputKey.MOUSE_LEFT.matches(button)) {
         NavigationPage[] pages = NavigationPage.values();

         for (int index = 0; index < pages.length; index++) {
            if (mouseX >= this.buttonX[index]
               && mouseX <= this.buttonX[index] + 24.0F
               && mouseY >= this.buttonY[index]
               && mouseY <= this.buttonY[index] + 24.0F) {
               if (pages[index] != this.selectedPage) {
                  this.selectedPage = pages[index];
                  this.hudPreview.reset();
               }

               return true;
            }
         }
      }

      return this.selectedPage == NavigationPage.HUD_EDITOR ? this.hudPreview.mouseClicked(mouseX, mouseY) : false;
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, int viewportWidth, int viewportHeight) {
      return this.selectedPage == NavigationPage.HUD_EDITOR ? this.hudPreview.mouseDragged(mouseX, mouseY, button, viewportWidth, viewportHeight) : false;
   }

   public boolean mouseReleased(int button) {
      return this.selectedPage == NavigationPage.HUD_EDITOR ? this.hudPreview.mouseReleased(button) : false;
   }
}
