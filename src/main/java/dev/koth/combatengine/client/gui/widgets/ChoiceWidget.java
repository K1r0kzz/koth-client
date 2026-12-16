package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.TextBuffers;
import java.awt.Color;

public class ChoiceWidget implements SettingWidget {
   private final ChoiceSetting setting;
   private float x;
   private float y;
   private boolean expanded = false;
   private final Tween expansion = new Tween(Easing.EASE_OUT_CUBIC, 200.0);

   public ChoiceWidget(ChoiceSetting setting) {
      this.setting = setting;
      this.expansion.start(0.0, 0.0);
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
      this.expansion.setTarget(this.expanded ? 1.0 : 0.0);
      float progress = (float)this.expansion.value();
      float rowX = x + ColorTheme.ROW_INDENT;
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      float height = this.height();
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
         height,
         ColorTheme.ROW_RADIUS,
         ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      renderer.drawRoundedRect(rowX, y + 2.0F, 1.5F, height - 4.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_ACCENT.getRGB(), opacity));
      CharSequence label = TextBuffers.abbreviate(this.setting.getLabel(), 14);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         label,
         rowX + ColorTheme.CONTENT_PADDING,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      CharSequence selected = this.setting.getValue();
      float selectedWidth = FontAsset.INTER_SEMI_BOLD.measureText(selected, 6.0F);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         selected,
         rowX + rowWidth - ColorTheme.CONTENT_PADDING - selectedWidth,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity)
      );
      if (progress > ColorTheme.VISIBLE_ANIMATION_THRESHOLD) {
         float optionY = y + ColorTheme.ROW_HEIGHT;
         int alpha = (int)(progress * 255.0F);

         for (CharSequence option : this.setting.getOptions()) {
            Color color = this.setting.isSelected(option) ? ColorTheme.SELECTED_OPTION_TEXT : ColorTheme.SECONDARY_TEXT;
            int argb = ColorTheme.multiplyAlpha(ColorTheme.withAlpha(color, alpha), opacity);
            renderer.drawText(
               FontAsset.INTER_SEMI_BOLD, option, rowX + ColorTheme.CONTENT_PADDING + 4.0F, optionY + (ColorTheme.ROW_HEIGHT - 2.0F) / 2.0F - 4.0F, 6.0F, argb
            );
            optionY += ColorTheme.ROW_HEIGHT - 2.0F;
         }
      }
   }

   @Override
   public float height() {
      float progress = (float)this.expansion.value();
      float height = ColorTheme.ROW_HEIGHT;
      if (progress > ColorTheme.VISIBLE_ANIMATION_THRESHOLD) {
         height += (ColorTheme.ROW_HEIGHT - 2.0F) * this.setting.getOptions().size() * progress;
      }

      return height;
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         float rowX = this.x + ColorTheme.ROW_INDENT;
         float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
         if (ColorTheme.contains(rowX, this.y, rowWidth, ColorTheme.ROW_HEIGHT, (float)mouseX, (float)mouseY)) {
            this.expanded = !this.expanded;
            return true;
         } else {
            float progress = (float)this.expansion.value();
            if (this.expanded && progress > ColorTheme.INPUT_ANIMATION_THRESHOLD) {
               float optionY = this.y + ColorTheme.ROW_HEIGHT;

               for (CharSequence option : this.setting.getOptions()) {
                  if (ColorTheme.contains(
                     rowX + ColorTheme.CONTENT_PADDING,
                     optionY,
                     rowWidth - ColorTheme.CONTENT_PADDING * 2.0F,
                     ColorTheme.ROW_HEIGHT - 2.0F,
                     (float)mouseX,
                     (float)mouseY
                  )) {
                     this.setting.setValue(option);
                     return true;
                  }

                  optionY += ColorTheme.ROW_HEIGHT - 2.0F;
               }
            }

            return false;
         }
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
   }

   public ChoiceSetting setting() {
      return this.setting;
   }
}
