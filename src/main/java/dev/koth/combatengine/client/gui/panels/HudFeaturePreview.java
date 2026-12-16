package dev.koth.combatengine.client.gui.panels;

import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.HudModule;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.ui.ColorTheme;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class HudFeaturePreview {
   private static final Color IDLE_BACKGROUND = new Color(255, 255, 255, 10);
   private static final Color ACTIVE_BACKGROUND = new Color(0, 128, 255, 25);
   private static final Color IDLE_BORDER = new Color(255, 255, 255, 80);
   private static final Color ACTIVE_BORDER = new Color(0, 128, 255, 200);
   private HudModule draggingFeature = null;
   private float dragOffsetX;
   private float dragOffsetY;

   public void render(UiRenderer renderer, int viewportWidth, int viewportHeight, int mouseX, int mouseY, float opacity) {
      if (FontAsset.INTER_SEMI_BOLD != null) {
         renderer.flush();

         for (HudModule Module : this.previewFeatures()) {
            float x = Module.getX();
            float y = Module.getY();
            float width = Module.getWidth();
            float height = Module.getHeight();
            boolean active = this.draggingFeature == Module
               || this.draggingFeature == null && mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
            Color background = active ? ACTIVE_BACKGROUND : IDLE_BACKGROUND;
            Color border = active ? ACTIVE_BORDER : IDLE_BORDER;
            renderer.drawRoundedRect(x, y, width, height, ColorTheme.ROW_RADIUS, ColorTheme.multiplyAlpha(background.getRGB(), opacity));
            renderer.drawRoundedRect(x, y, width, 1.0F, 0.0F, ColorTheme.multiplyAlpha(border.getRGB(), opacity));
            renderer.drawRoundedRect(x, y + height - 1.0F, width, 1.0F, 0.0F, ColorTheme.multiplyAlpha(border.getRGB(), opacity));
            renderer.drawRoundedRect(x, y, 1.0F, height, 0.0F, ColorTheme.multiplyAlpha(border.getRGB(), opacity));
            renderer.drawRoundedRect(x + width - 1.0F, y, 1.0F, height, 0.0F, ColorTheme.multiplyAlpha(border.getRGB(), opacity));
            CharSequence label = Module.getName();
            float fontSize = 7.0F;
            float fontHeight = FontAsset.INTER_SEMI_BOLD.lineHeight(fontSize);
            int labelColor = ColorTheme.multiplyAlpha((active ? ACTIVE_BORDER : ColorTheme.SELECTED_OPTION_TEXT).getRGB(), opacity);
            renderer.drawText(FontAsset.INTER_SEMI_BOLD, label, x, y - fontHeight - 2.0F, fontSize, labelColor);
         }
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY) {
      for (HudModule Module : this.previewFeatures()) {
         float x = Module.getX();
         float y = Module.getY();
         float width = Module.getWidth();
         float height = Module.getHeight();
         if (mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height) {
            this.draggingFeature = Module;
            this.dragOffsetX = (float)mouseX - x;
            this.dragOffsetY = (float)mouseY - y;
            return true;
         }
      }

      return false;
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, int viewportWidth, int viewportHeight) {
      if (this.draggingFeature != null && InputKey.MOUSE_LEFT.matches(button)) {
         float x = (float)mouseX - this.dragOffsetX;
         float y = (float)mouseY - this.dragOffsetY;
         this.draggingFeature
            .setPosition(
               Math.clamp(x, 0.0F, viewportWidth - this.draggingFeature.getWidth()), Math.clamp(y, 0.0F, viewportHeight - this.draggingFeature.getHeight())
            );
         return true;
      } else {
         return false;
      }
   }

   public boolean mouseReleased(int button) {
      if (InputKey.MOUSE_LEFT.matches(button) && this.draggingFeature != null) {
         this.draggingFeature = null;
         return true;
      } else {
         return false;
      }
   }

   public void reset() {
      this.draggingFeature = null;
   }

   private List<HudModule> previewFeatures() {
      List<HudModule> result = new ArrayList<>();

      for (Module Module : ModuleManager.allFeatures()) {
         if (Module instanceof HudModule hudModule && Module.isEnabled()) {
            result.add(hudModule);
         }
      }

      return result;
   }
}
