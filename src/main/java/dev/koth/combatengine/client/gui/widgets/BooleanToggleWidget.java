package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.TextBuffers;
import java.awt.Color;

public class BooleanToggleWidget implements SettingWidget {
   private BooleanSetting setting;
   private float x;
   private float y;
   private Tween toggle = new Tween(Easing.EASE_OUT_CUBIC, 150.0);

   public BooleanToggleWidget(BooleanSetting setting) {
      this.setting = setting;
      float initial = setting.getValue() ? 1.0F : 0.0F;
      this.toggle.start(initial, initial);
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
      this.toggle.setTarget(this.setting.getValue() ? 1.0 : 0.0);
      float progress = (float)this.toggle.value();
      float rowX = x + ColorTheme.ROW_INDENT;
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      boolean hovered = ColorTheme.contains(rowX, y, rowWidth, ColorTheme.ROW_HEIGHT, mouseX, mouseY);
      if (hovered) {
         CharSequence description = this.setting.getDescription();
         if (description != null && description.length() > 0) {
            HintRenderer.offer(this.setting, this.setting.getLabel(), description, mouseX, mouseY);
         }
      }

      renderer.drawRoundedRect(
         rowX,
         y,
         rowWidth,
         ColorTheme.ROW_HEIGHT,
         ColorTheme.ROW_RADIUS,
         ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      renderer.drawRoundedRect(rowX, y + 2.0F, 1.5F, ColorTheme.ROW_HEIGHT - 4.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_ACCENT.getRGB(), opacity));
      CharSequence label = TextBuffers.abbreviate(this.setting.getLabel(), 18);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         label,
         rowX + ColorTheme.CONTENT_PADDING,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      float trackX = rowX + rowWidth - ColorTheme.TOGGLE_WIDTH - ColorTheme.CONTENT_PADDING;
      float trackY = y + (ColorTheme.ROW_HEIGHT - ColorTheme.TOGGLE_HEIGHT) / 2.0F;
      Color track = ColorTheme.blend(ColorTheme.TOGGLE_OFF, ColorTheme.TOGGLE_ON, progress);
      renderer.drawRoundedRect(
         trackX, trackY, ColorTheme.TOGGLE_WIDTH, ColorTheme.TOGGLE_HEIGHT, ColorTheme.TOGGLE_HEIGHT / 2.3F, ColorTheme.multiplyAlpha(track.getRGB(), opacity)
      );
      float knobX = trackX + 1.5F + (ColorTheme.TOGGLE_WIDTH - ColorTheme.TOGGLE_KNOB_SIZE - 3.0F) * progress;
      float knobY = trackY + 1.5F;
      renderer.drawRoundedRect(
         knobX + 0.5F,
         knobY + 0.5F,
         ColorTheme.TOGGLE_KNOB_SIZE,
         ColorTheme.TOGGLE_KNOB_SIZE,
         ColorTheme.TOGGLE_KNOB_SIZE / 2.0F,
         ColorTheme.multiplyAlpha(ColorTheme.KNOB_SHADOW.getRGB(), opacity)
      );
      renderer.drawRoundedRect(
         knobX,
         knobY,
         ColorTheme.TOGGLE_KNOB_SIZE,
         ColorTheme.TOGGLE_KNOB_SIZE,
         ColorTheme.TOGGLE_KNOB_SIZE / 2.0F,
         ColorTheme.multiplyAlpha(ColorTheme.TOGGLE_KNOB.getRGB(), opacity)
      );
   }

   @Override
   public float height() {
      return ColorTheme.ROW_HEIGHT;
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         float hitX = this.x + ColorTheme.PANEL_WIDTH - ColorTheme.TOGGLE_WIDTH - ColorTheme.CONTENT_PADDING - 2.0F;
         float hitY = this.y + (ColorTheme.ROW_HEIGHT - ColorTheme.TOGGLE_HEIGHT) / 2.0F;
         if (!ColorTheme.contains(hitX, hitY, ColorTheme.TOGGLE_WIDTH, ColorTheme.TOGGLE_HEIGHT, (float)mouseX, (float)mouseY)) {
            return false;
         } else {
            this.setting.setValue(!this.setting.getValue());
            return true;
         }
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
   }

   public BooleanSetting setting() {
      return this.setting;
   }
}
