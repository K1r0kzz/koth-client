package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.TextBuffers;

public class FloatSliderWidget implements SettingWidget {
   private static final String EMPTY_EDIT_PLACEHOLDER = new String(new char[]{'.', '.', '.'}).intern();
   private final FloatSetting setting;
   private float x;
   private float y;
   private boolean dragging = false;
   private final Tween fill;
   private float lastDragValue = Float.MIN_VALUE;
   private boolean editing = false;
   private String editText = "";
   private int caret = 0;
   private final Tween caretPulse;
   private float valueTextX;
   private float valueTextWidth;

   public FloatSliderWidget(FloatSetting setting) {
      this.fill = new Tween(Easing.EASE_OUT_CUBIC, 150.0);
      this.caretPulse = new Tween(Easing.EASE_IN_OUT_QUART, 400.0);
      this.setting = setting;
      float initial = this.sliderFraction();
      this.fill.start(initial, initial);
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
      if (this.editing && ScreenManager.focusedSetting != this.setting) {
         this.commitTextEdit();
      }

      if (this.dragging) {
         this.updateFromPointer(mouseX);
      }

      float fraction = this.sliderFraction();
      this.fill.setTarget(fraction);
      float progress = (float)this.fill.value();
      float rowX = x + ColorTheme.ROW_INDENT;
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      boolean hovered = ColorTheme.contains(rowX, y, rowWidth, ColorTheme.SLIDER_ROW_HEIGHT, mouseX, mouseY);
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
         ColorTheme.SLIDER_ROW_HEIGHT,
         ColorTheme.ROW_RADIUS,
         ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      renderer.drawRoundedRect(
         rowX, y + 2.0F, 1.5F, ColorTheme.SLIDER_ROW_HEIGHT - 4.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_ACCENT.getRGB(), opacity)
      );
      CharSequence label = TextBuffers.abbreviate(this.setting.getLabel(), 16);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD, label, rowX + ColorTheme.CONTENT_PADDING, y + 3.0F, 6.0F, ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      CharSequence valueText = (CharSequence)(this.editing
         ? (this.editText.isEmpty() ? EMPTY_EDIT_PLACEHOLDER : this.editText)
         : TextBuffers.fixed(this.setting.getValue(), 2));
      CharSequence unit = this.setting.getUnit();
      float unitWidth = unit != null && !unit.isEmpty() ? FontAsset.INTER_SEMI_BOLD.measureText(unit, 5.0F) : 0.0F;
      this.valueTextWidth = FontAsset.INTER_SEMI_BOLD.measureText(valueText, 6.0F);
      this.valueTextX = rowX + rowWidth - ColorTheme.CONTENT_PADDING - this.valueTextWidth - unitWidth;
      int valueColor = this.editing ? ColorTheme.SELECTED_OPTION_TEXT.getRGB() : ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD, valueText, this.valueTextX, y + 3.0F, 6.0F, this.editing ? ColorTheme.multiplyAlpha(valueColor, opacity) : valueColor
      );
      if (unitWidth > 0.0F) {
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            unit,
            this.valueTextX + this.valueTextWidth,
            y + 4.0F,
            5.0F,
            ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity * 0.6F)
         );
      }

      if (this.editing && !this.editText.isEmpty()) {
         if (this.caretPulse.isFinished()) {
            this.caretPulse.start(this.caretPulse.targetValue(), 1.0 - this.caretPulse.targetValue());
         }

         int visibleCaret = Math.min(this.caret, this.editText.length());
         float caretX = this.valueTextX + FontAsset.INTER_SEMI_BOLD.measureText(this.editText.substring(0, visibleCaret), 6.0F);
         int caretAlpha = (int)(this.caretPulse.value() * 255.0);
         float caretHeight = 6.0F;
         float caretY = y + 3.0F + (FontAsset.INTER_SEMI_BOLD.lineHeight(6.0F) - caretHeight) * 0.5F;
         renderer.drawRoundedRect(
            caretX, caretY, 1.0F, caretHeight, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLIDER_FILL, caretAlpha).getRGB(), opacity)
         );
      }

      float trackY = y + ColorTheme.ROW_HEIGHT;
      float trackX = rowX + ColorTheme.CONTENT_PADDING;
      float trackRight = rowX + rowWidth - ColorTheme.CONTENT_PADDING;
      float trackWidth = trackRight - trackX;
      renderer.drawRoundedRect(trackX, trackY, trackWidth, 3.0F, 1.5F, ColorTheme.multiplyAlpha(ColorTheme.SLOT_BACKGROUND.getRGB(), opacity));
      renderer.drawRoundedRect(trackX, trackY, trackWidth * progress, 3.0F, 1.5F, ColorTheme.multiplyAlpha(ColorTheme.SLIDER_FILL.getRGB(), opacity));
      renderer.drawRoundedRect(
         trackX + trackWidth * progress - 4.0F, trackY - 2.0F, 8.0F, 7.0F, 4.0F, ColorTheme.multiplyAlpha(ColorTheme.TOGGLE_KNOB.getRGB(), opacity)
      );
   }

   @Override
   public float height() {
      return ColorTheme.SLIDER_ROW_HEIGHT;
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         float rowX = this.x + ColorTheme.ROW_INDENT;
         float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
         float trackY = this.y + ColorTheme.ROW_HEIGHT;
         float trackX = rowX + ColorTheme.CONTENT_PADDING;
         float trackRight = rowX + rowWidth - ColorTheme.CONTENT_PADDING;
         if (ColorTheme.contains(this.valueTextX - 3.0F, this.y + 1.0F, this.valueTextWidth + 6.0F, 10.0F, (float)mouseX, (float)mouseY)) {
            if (!this.editing) {
               this.editing = true;
               ScreenManager.focusedSetting = this.setting;
               this.editText = "";
               this.caret = 0;
               this.caretPulse.start(0.0, 1.0);
            }

            return true;
         } else {
            if (this.editing) {
               this.commitTextEdit();
            }

            if (ColorTheme.contains(trackX - 6.0F, trackY - 5.0F, trackRight - trackX + 12.0F, 12.0F, (float)mouseX, (float)mouseY)) {
               this.dragging = true;
               this.lastDragValue = this.setting.getValue();
               this.updateFromPointer(mouseX);
               return true;
            } else {
               return false;
            }
         }
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
      if (this.dragging) {
         this.setting.notifyChanged();
      }

      this.dragging = false;
   }

   @Override
   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.editing && ScreenManager.focusedSetting == this.setting) {
         if (keyCode == InputKey.BACKSPACE.code()) {
            if (this.caret > 0) {
               this.editText = this.editText.substring(0, this.caret - 1) + this.editText.substring(this.caret);
               this.caret--;
            }
         } else if (keyCode == InputKey.DELETE.code()) {
            if (this.caret < this.editText.length()) {
               this.editText = this.editText.substring(0, this.caret) + this.editText.substring(this.caret + 1);
            }
         } else if (keyCode == InputKey.LEFT.code()) {
            this.caret = Math.max(0, this.caret - 1);
         } else if (keyCode == InputKey.RIGHT.code()) {
            this.caret = Math.min(this.editText.length(), this.caret + 1);
         } else if (keyCode == InputKey.HOME.code()) {
            this.caret = 0;
         } else {
            if (keyCode != InputKey.END.code()) {
               if (keyCode != InputKey.ENTER.code() && keyCode != InputKey.KEYPAD_ENTER.code()) {
                  if (keyCode == InputKey.ESCAPE.code()) {
                     this.cancelTextEdit();
                     return true;
                  }

                  return false;
               }

               this.commitTextEdit();
               return true;
            }

            this.caret = this.editText.length();
         }

         this.caretPulse.start(0.0, 1.0);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public void charTyped(char character, int modifiers) {
      if (this.editing && ScreenManager.focusedSetting == this.setting) {
         boolean accepted = character >= '0' && character <= '9'
            || character == '.' && this.editText.indexOf(46) < 0
            || character == '-' && this.caret == 0 && this.editText.indexOf(45) < 0;
         if (accepted) {
            this.editText = this.editText.substring(0, this.caret) + character + this.editText.substring(this.caret);
            this.caret++;
            this.caretPulse.start(0.0, 1.0);
         }
      }
   }

   private void commitTextEdit() {
      try {
         this.setting.setValue(Float.parseFloat(this.editText.trim()));
      } catch (Exception var2) {
      }

      this.cancelTextEdit();
   }

   private void cancelTextEdit() {
      this.editing = false;
      if (ScreenManager.focusedSetting == this.setting) {
         ScreenManager.focusedSetting = null;
      }
   }

   private void updateFromPointer(double mouseX) {
      float rowX = this.x + ColorTheme.ROW_INDENT;
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      float trackX = rowX + ColorTheme.CONTENT_PADDING;
      float trackWidth = rowWidth - ColorTheme.CONTENT_PADDING * 2.0F;
      float fraction = Math.clamp((float)(mouseX - trackX) / trackWidth, 0.0F, 1.0F);
      float value = this.setting.getMinimum() + (this.setting.getMaximum() - this.setting.getMinimum()) * fraction;
      this.setting.setValueSilently(value);
      float range = this.setting.getMaximum() - this.setting.getMinimum();
      float threshold = range * 0.03F;
      if (this.lastDragValue == Float.MIN_VALUE || Math.abs(value - this.lastDragValue) >= threshold) {
         this.lastDragValue = value;
      }
   }

   private float sliderFraction() {
      return Math.clamp((this.setting.getValue() - this.setting.getMinimum()) / (this.setting.getMaximum() - this.setting.getMinimum()), 0.0F, 1.0F);
   }

   public FloatSetting setting() {
      return this.setting;
   }
}
