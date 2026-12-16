package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.TextBuffers;

public class KeybindWidget implements SettingWidget {
   private static final String CAPTURE_RENDER_LABEL = "...";
   private static final String CAPTURE_HIT_TEST_LABEL = "...";
   private final KeybindSetting setting;
   private float x;
   private float y;
   private boolean capturing = false;

   public KeybindWidget(KeybindSetting setting) {
      this.setting = setting;
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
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
      CharSequence label = TextBuffers.abbreviate(this.setting.getLabel(), 14);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         label,
         rowX + ColorTheme.CONTENT_PADDING,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      String keyLabel = this.capturing ? "..." : this.setting.getKey().displayLabel();
      float keyWidth = FontAsset.INTER_SEMI_BOLD.measureText(keyLabel, 6.0F) + 8.0F;
      float keyX = rowX + rowWidth - ColorTheme.CONTENT_PADDING - keyWidth;
      float keyY = y + (ColorTheme.ROW_HEIGHT - 10.0F) / 2.0F;
      int background = this.capturing
         ? ColorTheme.multiplyAlpha(ColorTheme.ROW_ACCENT.getRGB(), opacity)
         : ColorTheme.multiplyAlpha(ColorTheme.SLOT_BACKGROUND.getRGB(), opacity);
      int foreground = this.capturing
         ? ColorTheme.multiplyAlpha(ColorTheme.TAB_ACTIVE_TEXT, opacity)
         : ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity);
      renderer.drawRoundedRect(keyX, keyY, keyWidth, 10.0F, 5.0F, background);
      renderer.drawText(FontAsset.INTER_SEMI_BOLD, keyLabel, keyX + 4.0F, y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F, 6.0F, foreground);
   }

   @Override
   public float height() {
      return ColorTheme.ROW_HEIGHT;
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      float rowX = this.x + ColorTheme.ROW_INDENT;
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      if (this.capturing) {
         this.setting.setKey(InputKey.fromMouseCode(button));
         this.setting.setListeningForKey(false);
         this.capturing = false;
         return true;
      } else if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         String keyLabel = this.capturing ? "..." : this.setting.getKey().displayLabel();
         float keyWidth = FontAsset.INTER_SEMI_BOLD.measureText(keyLabel, 6.0F) + 8.0F;
         float keyX = rowX + rowWidth - ColorTheme.CONTENT_PADDING - keyWidth;
         float keyY = this.y + (ColorTheme.ROW_HEIGHT - 10.0F) / 2.0F;
         if (ColorTheme.contains(keyX, keyY, keyWidth, 10.0F, (float)mouseX, (float)mouseY)) {
            this.capturing = !this.capturing;
            this.setting.setListeningForKey(this.capturing);
            return true;
         } else {
            return false;
         }
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
   }

   @Override
   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (!this.capturing) {
         return false;
      } else {
         if (keyCode == InputKey.ESCAPE.code()) {
            this.setting.setKey(InputKey.NONE);
         } else {
            this.setting.setKey(InputKey.fromCode(keyCode));
         }

         this.setting.setListeningForKey(false);
         this.capturing = false;
         return true;
      }
   }

   public KeybindSetting getSetting() {
      return this.setting;
   }

   @Override
   public Setting setting() {
      return this.getSetting();
   }
}
