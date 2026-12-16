package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.TextBuffers;

public class RangeSliderWidget implements SettingWidget {
   private static final float VALUE_GAP = 6.0F;
   private static String lowerEmptyPlaceholder;
   private static String upperEmptyPlaceholder;
   private final FloatRangeSetting setting;
   private float x;
   private float y;
   private boolean draggingLower = false;
   private boolean draggingUpper = false;
   private final Tween lowerFill;
   private final Tween upperFill;
   private float lastDragValue = Float.MIN_VALUE;
   private boolean draggingTie = false;
   private float tieStartValue = Float.NaN;
   private boolean editing = false;
   private boolean editingUpper = false;
   private String editText = "";
   private int caret = 0;
   private final Tween caretPulse;
   private float lowerTextX;
   private float lowerTextWidth;
   private float upperTextX;
   private float upperTextWidth;

   public RangeSliderWidget(FloatRangeSetting setting) {
      this.lowerFill = new Tween(Easing.EASE_OUT_CUBIC, 150.0);
      this.upperFill = new Tween(Easing.EASE_OUT_CUBIC, 150.0);
      this.caretPulse = new Tween(Easing.EASE_IN_OUT_QUART, 400.0);
      this.setting = setting;
      float lower = setting.getLowerFraction();
      float upper = setting.getUpperFraction();
      this.lowerFill.start(lower, lower);
      this.upperFill.start(upper, upper);
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
      if (this.editing && ScreenManager.focusedSetting != this.setting) {
         this.commitTextEdit(false);
      }

      if (this.draggingLower || this.draggingUpper || this.draggingTie) {
         this.updateFromPointer(mouseX);
      }

      this.lowerFill.setTarget(this.setting.getLowerFraction());
      this.upperFill.setTarget(this.setting.getUpperFraction());
      float lowerProgress = (float)this.lowerFill.value();
      float upperProgress = (float)this.upperFill.value();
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
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         TextBuffers.abbreviate(this.setting.getLabel(), 12),
         rowX + ColorTheme.CONTENT_PADDING,
         y + 3.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      boolean lowerEditing = this.editing && !this.editingUpper;
      boolean upperEditing = this.editing && this.editingUpper;
      CharSequence lowerText = (CharSequence)(lowerEditing
         ? (this.editText.isEmpty() ? lowerEmptyPlaceholder() : this.editText)
         : TextBuffers.fixed(this.setting.getLower(), 1));
      CharSequence upperText = (CharSequence)(upperEditing
         ? (this.editText.isEmpty() ? upperEmptyPlaceholder() : this.editText)
         : TextBuffers.fixed(this.setting.getUpper(), 1));
      String separator = "-";
      CharSequence unit = this.setting.getUnit();
      float unitWidth = unit != null && !unit.isEmpty() ? FontAsset.INTER_SEMI_BOLD.measureText(unit, 5.0F) : 0.0F;
      this.lowerTextWidth = FontAsset.INTER_SEMI_BOLD.measureText(lowerText, 6.0F);
      this.upperTextWidth = FontAsset.INTER_SEMI_BOLD.measureText(upperText, 6.0F);
      float separatorWidth = FontAsset.INTER_SEMI_BOLD.measureText(separator, 6.0F);
      this.upperTextX = rowX + rowWidth - ColorTheme.CONTENT_PADDING - this.upperTextWidth - unitWidth;
      float separatorX = this.upperTextX - 6.0F - separatorWidth;
      this.lowerTextX = separatorX - 6.0F - this.lowerTextWidth;
      int lowerColor = lowerEditing ? ColorTheme.SELECTED_OPTION_TEXT.getRGB() : ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD, lowerText, this.lowerTextX, y + 3.0F, 6.0F, lowerEditing ? ColorTheme.multiplyAlpha(lowerColor, opacity) : lowerColor
      );
      renderer.drawText(FontAsset.INTER_SEMI_BOLD, separator, separatorX, y + 3.0F, 6.0F, ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity));
      int upperColor = upperEditing ? ColorTheme.SELECTED_OPTION_TEXT.getRGB() : ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD, upperText, this.upperTextX, y + 3.0F, 6.0F, upperEditing ? ColorTheme.multiplyAlpha(upperColor, opacity) : upperColor
      );
      if (unitWidth > 0.0F) {
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            unit,
            this.upperTextX + this.upperTextWidth,
            y + 4.0F,
            5.0F,
            ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity * 0.6F)
         );
      }

      if (this.editing && !this.editText.isEmpty()) {
         if (this.caretPulse.isFinished()) {
            this.caretPulse.start(this.caretPulse.targetValue(), 1.0 - this.caretPulse.targetValue());
         }

         float textX = this.editingUpper ? this.upperTextX : this.lowerTextX;
         int visibleCaret = Math.min(this.caret, this.editText.length());
         float caretX = textX + FontAsset.INTER_SEMI_BOLD.measureText(this.editText.substring(0, visibleCaret), 6.0F);
         int alpha = (int)(this.caretPulse.value() * 255.0);
         float caretY = y + 3.0F + (FontAsset.INTER_SEMI_BOLD.lineHeight(6.0F) - 6.0F) * 0.5F;
         renderer.drawRoundedRect(
            caretX, caretY, 1.0F, 6.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLIDER_FILL, alpha).getRGB(), opacity)
         );
      }

      float trackY = y + ColorTheme.ROW_HEIGHT;
      float trackX = rowX + ColorTheme.CONTENT_PADDING;
      float trackRight = rowX + rowWidth - ColorTheme.CONTENT_PADDING;
      float trackWidth = trackRight - trackX;
      renderer.drawRoundedRect(trackX, trackY, trackWidth, 3.0F, 1.5F, ColorTheme.multiplyAlpha(ColorTheme.SLOT_BACKGROUND.getRGB(), opacity));
      float lowerX = trackX + trackWidth * lowerProgress;
      float upperX = trackX + trackWidth * upperProgress;
      renderer.drawRoundedRect(lowerX, trackY, upperX - lowerX, 3.0F, 1.5F, ColorTheme.multiplyAlpha(ColorTheme.SLIDER_FILL.getRGB(), opacity));
      renderer.drawRoundedRect(lowerX - 4.0F, trackY - 2.0F, 8.0F, 7.0F, 4.0F, ColorTheme.multiplyAlpha(ColorTheme.TOGGLE_KNOB.getRGB(), opacity));
      renderer.drawRoundedRect(upperX - 4.0F, trackY - 2.0F, 8.0F, 7.0F, 4.0F, ColorTheme.multiplyAlpha(ColorTheme.TOGGLE_KNOB.getRGB(), opacity));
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
         if (ColorTheme.contains(this.lowerTextX - 3.0F, this.y + 1.0F, this.lowerTextWidth + 6.0F, 10.0F, (float)mouseX, (float)mouseY)) {
            this.beginTextEdit(false);
            return true;
         } else if (ColorTheme.contains(this.upperTextX - 3.0F, this.y + 1.0F, this.upperTextWidth + 6.0F, 10.0F, (float)mouseX, (float)mouseY)) {
            this.beginTextEdit(true);
            return true;
         } else {
            if (this.editing) {
               this.commitTextEdit(false);
            }

            if (!ColorTheme.contains(trackX - 6.0F, trackY - 5.0F, trackRight - trackX + 12.0F, 12.0F, (float)mouseX, (float)mouseY)) {
               return false;
            } else {
               float fraction = Math.clamp((float)(mouseX - trackX) / (trackRight - trackX), 0.0F, 1.0F);
               float lowerDistance = Math.abs(fraction - this.setting.getLowerFraction());
               float upperDistance = Math.abs(fraction - this.setting.getUpperFraction());
               if (lowerDistance < upperDistance) {
                  this.draggingLower = true;
                  this.lastDragValue = this.setting.getLower();
               } else if (upperDistance < lowerDistance) {
                  this.draggingUpper = true;
                  this.lastDragValue = this.setting.getUpper();
               } else {
                  this.draggingTie = true;
                  this.tieStartValue = this.setting.getLower();
                  this.lastDragValue = this.tieStartValue;
               }

               this.updateFromPointer(mouseX);
               return true;
            }
         }
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
      this.draggingLower = false;
      this.draggingUpper = false;
      this.draggingTie = false;
      this.tieStartValue = Float.NaN;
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

               this.commitTextEdit(this.setting.isOutOfRangeAllowed());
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

   private void beginTextEdit(boolean upper) {
      if (!this.editing || this.editingUpper != upper) {
         if (this.editing) {
            this.commitTextEdit(this.setting.isOutOfRangeAllowed());
         }

         this.editing = true;
         this.editingUpper = upper;
         ScreenManager.focusedSetting = this.setting;
         this.editText = "";
         this.caret = 0;
         this.caretPulse.start(0.0, 1.0);
      }
   }

   private static String lowerEmptyPlaceholder() {
      if (lowerEmptyPlaceholder == null) {
         lowerEmptyPlaceholder = new String(new char[]{'.', '.', '.'});
      }

      return lowerEmptyPlaceholder;
   }

   private static String upperEmptyPlaceholder() {
      if (upperEmptyPlaceholder == null) {
         upperEmptyPlaceholder = new String(new char[]{'.', '.', '.'});
      }

      return upperEmptyPlaceholder;
   }

   private void commitTextEdit(boolean allowOutOfRange) {
      try {
         float value = Float.parseFloat(this.editText.trim());
         value = Math.round(value / this.setting.getStep()) * this.setting.getStep();
         if (this.editingUpper) {
            if (!allowOutOfRange) {
               value = Math.clamp(value, this.setting.getLower(), this.setting.getMaximum());
            }

            this.setting.setUpper(value);
         } else {
            if (!allowOutOfRange) {
               value = Math.clamp(value, this.setting.getMinimum(), this.setting.getUpper());
            }

            this.setting.setLower(value);
         }

         this.setting.notifyChanged();
      } catch (Exception var3) {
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
      float range = this.setting.getMaximum() - this.setting.getMinimum();
      float value = this.setting.getMinimum() + range * fraction;
      value = Math.round(value / this.setting.getStep()) * this.setting.getStep();
      if (this.draggingTie) {
         if (value <= this.setting.getUpper()) {
            this.setting.setLower(value);
         } else {
            if (!(value >= this.setting.getLower())) {
               return;
            }

            this.setting.setUpper(value);
         }
      }

      if (this.draggingLower && value <= this.setting.getUpper()) {
         this.setting.setLower(value);
      }

      if (this.draggingUpper && value >= this.setting.getLower()) {
         this.setting.setUpper(value);
      }

      float threshold = range * 0.03F;
      if (this.lastDragValue == Float.MIN_VALUE || Math.abs(value - this.lastDragValue) >= threshold) {
         this.lastDragValue = value;
      }
   }

   public FloatRangeSetting setting() {
      return this.setting;
   }
}
