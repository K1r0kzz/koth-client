package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.keyboard.KeyModifier;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.TextSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.TextBuffers;
import java.util.ArrayList;
import java.util.List;

public class TextSettingWidget implements SettingWidget {
   private static final String REMOVE_ENTRY_GLYPH = "\ue1b2";
   private static final String EXPANDED_GLYPH = "\ue06d";
   private static final String COLLAPSED_GLYPH = "\ue070";
   private final TextSetting setting;
   private float x;
   private float y;
   private int caret = 0;
   private int firstVisibleCharacter = 0;
   private final Tween caretPulse;
   private boolean expanded = false;
   private final Tween expansion;
   private int firstVisibleEntry = 0;
   private final int visibleRows = 5;

   public TextSettingWidget(TextSetting setting) {
      this.caretPulse = new Tween(Easing.EASE_IN_OUT_QUART, 400.0);
      this.expansion = new Tween(Easing.EASE_OUT_CUBIC, 200.0);
      this.setting = setting;
      this.caret = setting.getText().length();
      this.expansion.start(0.0, 0.0);
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
      float target = this.expanded ? 1.0F : 0.0F;
      this.expansion.setTarget(target);
      float progress = (float)this.expansion.value();
      float rowX = x + ColorTheme.ROW_INDENT;
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      float extraHeight = this.listHeight() * progress;
      float totalHeight = this.baseHeight() + extraHeight;
      boolean hovered = ColorTheme.contains(rowX, y, rowWidth, totalHeight, mouseX, mouseY);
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
         totalHeight,
         ColorTheme.ROW_RADIUS,
         ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      renderer.drawRoundedRect(rowX, y + 2.0F, 1.5F, totalHeight - 4.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_ACCENT.getRGB(), opacity));
      CharSequence label = TextBuffers.abbreviate(this.setting.getLabel(), 16);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD, label, rowX + ColorTheme.CONTENT_PADDING, y + 3.0F, 6.0F, ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      float inputY = y + ColorTheme.ROW_HEIGHT - 2.0F;
      float inputX = rowX + ColorTheme.CONTENT_PADDING;
      float inputWidth = rowWidth - ColorTheme.CONTENT_PADDING * 2.0F;
      renderer.drawRoundedRect(inputX, inputY, inputWidth, 12.0F, 6.0F, ColorTheme.multiplyAlpha(ColorTheme.SLOT_BACKGROUND.getRGB(), opacity));
      String text = this.setting.getText();
      int textColor = (text.isEmpty() ? ColorTheme.SECONDARY_TEXT : ColorTheme.SELECTED_OPTION_TEXT).getRGB();
      float textWidth = inputWidth - 8.0F;
      int visibleCaret = Math.min(this.caret, text.length());
      this.firstVisibleCharacter = Math.min(this.firstVisibleCharacter, visibleCaret);

      while (FontAsset.INTER_SEMI_BOLD.measureText(text.substring(this.firstVisibleCharacter, visibleCaret), 6.0F) > textWidth) {
         this.firstVisibleCharacter++;
      }

      while (this.firstVisibleCharacter > 0 && FontAsset.INTER_SEMI_BOLD.measureText(text.substring(this.firstVisibleCharacter - 1), 6.0F) <= textWidth) {
         this.firstVisibleCharacter--;
      }

      String visibleText = text.isEmpty() ? this.setting.getPlaceholder() : text.substring(this.firstVisibleCharacter);

      while (!visibleText.isEmpty() && FontAsset.INTER_SEMI_BOLD.measureText(visibleText, 6.0F) > textWidth) {
         visibleText = visibleText.substring(0, visibleText.length() - 1);
      }

      renderer.drawText(FontAsset.INTER_SEMI_BOLD, visibleText, inputX + 4.0F, inputY + 6.0F - 4.0F, 6.0F, ColorTheme.multiplyAlpha(textColor, opacity));
      if (ScreenManager.focusedSetting == this.setting) {
         if (this.caretPulse.isFinished()) {
            this.caretPulse.start(this.caretPulse.targetValue(), 1.0 - this.caretPulse.targetValue());
         }

         float caretX = inputX + 4.0F + FontAsset.INTER_SEMI_BOLD.measureText(text.substring(this.firstVisibleCharacter, visibleCaret), 6.0F);
         int alpha = (int)(this.caretPulse.value() * 255.0);
         renderer.drawRoundedRect(
            caretX, inputY + 2.0F, 1.0F, 8.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLIDER_FILL, alpha).getRGB(), opacity)
         );
      }

      if (this.setting.isListMode() && progress > ColorTheme.INPUT_ANIMATION_THRESHOLD && !this.setting.getEntries().isEmpty()) {
         List<String> entries = new ArrayList<>(this.setting.getEntries());
         int first = Math.max(0, this.firstVisibleEntry);
         int end = Math.min(entries.size(), first + 5);
         float entryY = y + this.baseHeight() + ColorTheme.CONTENT_PADDING;
         float entryHeight = 14.0F;

         for (int index = first; index < end; index++) {
            String entry = entries.get(index);
            boolean rowHovered = ColorTheme.contains(
               rowX + ColorTheme.CONTENT_PADDING, entryY, rowWidth - ColorTheme.CONTENT_PADDING * 2.0F, entryHeight, mouseX, mouseY
            );
            if (rowHovered) {
               renderer.drawRoundedRect(
                  rowX + ColorTheme.CONTENT_PADDING,
                  entryY,
                  rowWidth - ColorTheme.CONTENT_PADDING * 2.0F,
                  entryHeight,
                  ColorTheme.SLOT_RADIUS,
                  ColorTheme.multiplyAlpha(ColorTheme.ROW_HOVER.getRGB(), opacity)
               );
            }

            float removeWidth = 14.0F;
            float removeX = rowX + rowWidth - ColorTheme.CONTENT_PADDING - removeWidth - 2.0F;
            float entryX = rowX + ColorTheme.CONTENT_PADDING + 2.0F;
            float entryRight = removeX - 4.0F;
            float availableWidth = Math.max(0.0F, entryRight - entryX);
            String visibleEntry = this.fitVisibleText(entry, availableWidth, 6.0F);
            renderer.drawText(
               FontAsset.INTER_SEMI_BOLD,
               visibleEntry,
               entryX,
               entryY + (entryHeight - 6.0F) / 2.0F,
               6.0F,
               ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
            );
            if (FontAsset.LUCIDE != null) {
               boolean removeHovered = ColorTheme.contains(removeX, entryY, removeWidth, entryHeight, mouseX, mouseY);
               if (removeHovered) {
                  renderer.drawRoundedRect(
                     removeX,
                     entryY + 1.0F,
                     removeWidth,
                     entryHeight - 2.0F,
                     ColorTheme.SLOT_RADIUS,
                     ColorTheme.multiplyAlpha(ColorTheme.SLOT_BACKGROUND.getRGB(), opacity)
                  );
               }

               renderer.drawText(
                  FontAsset.LUCIDE,
                  "\ue1b2",
                  removeX + (removeWidth - FontAsset.LUCIDE.measureText("\ue1b2", 10.0F)) / 2.0F,
                  entryY + (entryHeight - 10.0F) / 2.0F,
                  10.0F,
                  ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
               );
            }

            entryY += entryHeight + ColorTheme.SEARCH_GAP;
         }
      }

      if (this.setting.isListMode() && !this.setting.getEntries().isEmpty() && FontAsset.LUCIDE != null) {
         float toggleX = rowX + rowWidth - ColorTheme.CONTENT_PADDING - 14.0F;
         float toggleY = y + 2.0F;
         String glyph = this.expanded ? "\ue06d" : "\ue070";
         renderer.drawText(FontAsset.LUCIDE, glyph, toggleX, toggleY, 10.0F, ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity));
      }
   }

   private float baseHeight() {
      return ColorTheme.ROW_HEIGHT + 10.0F + (this.expanded ? 0 : 5);
   }

   private float listHeight() {
      if (this.setting.isListMode() && !this.setting.getEntries().isEmpty()) {
         int count = Math.min(5, this.setting.getEntries().size());
         return count * 14.0F + Math.max(0, count - 1) * ColorTheme.SEARCH_GAP + ColorTheme.CONTENT_PADDING * 2.0F;
      } else {
         return 0.0F;
      }
   }

   private String fitVisibleText(String text, float width, float size) {
      if (!(width <= 0.0F) && text != null && !text.isEmpty()) {
         if (FontAsset.INTER_SEMI_BOLD == null) {
            return text.length() > 10 ? text.substring(0, 10) + "…" : text;
         } else if (FontAsset.INTER_SEMI_BOLD.measureText(text, size) <= width) {
            return text;
         } else {
            String ellipsis = "…";
            if (FontAsset.INTER_SEMI_BOLD.measureText(ellipsis, size) > width) {
               return "";
            } else {
               for (int end = text.length(); end > 0; end--) {
                  String candidate = text.substring(0, end) + ellipsis;
                  if (FontAsset.INTER_SEMI_BOLD.measureText(candidate, size) <= width) {
                     return candidate;
                  }
               }

               return ellipsis;
            }
         }
      } else {
         return "";
      }
   }

   @Override
   public float height() {
      float progress = (float)this.expansion.value();
      float extra = this.listHeight() * progress;
      return this.baseHeight() + extra;
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         float rowX = this.x + ColorTheme.ROW_INDENT;
         float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
         float inputY = this.y + ColorTheme.ROW_HEIGHT - 2.0F;
         float inputX = rowX + ColorTheme.CONTENT_PADDING;
         float inputWidth = rowWidth - ColorTheme.CONTENT_PADDING * 2.0F;
         if (ColorTheme.contains(inputX, inputY, inputWidth, 12.0F, (float)mouseX, (float)mouseY)) {
            ScreenManager.focusedSetting = this.setting;
            this.caretPulse.start(0.0, 1.0);
            String text = this.setting.getText();
            float relativeX = (float)mouseX - inputX - 4.0F;
            this.caret = this.firstVisibleCharacter;

            for (int index = this.firstVisibleCharacter; index <= text.length(); this.caret = index++) {
               float width = FontAsset.INTER_SEMI_BOLD.measureText(text.substring(this.firstVisibleCharacter, index), 6.0F);
               if (relativeX <= width) {
                  break;
               }
            }

            this.caret = Math.min(this.caret, text.length());
            return true;
         } else {
            if (this.setting.isListMode() && !this.setting.getEntries().isEmpty()) {
               float toggleX = rowX + rowWidth - ColorTheme.CONTENT_PADDING - 14.0F;
               if (ColorTheme.contains(toggleX, this.y, 10.0F, 16.0F, (float)mouseX, (float)mouseY)) {
                  this.expanded = !this.expanded;
                  return true;
               }
            }

            float progress = (float)this.expansion.value();
            if (this.expanded && progress > ColorTheme.INPUT_ANIMATION_THRESHOLD && !this.setting.getEntries().isEmpty()) {
               List<String> entries = new ArrayList<>(this.setting.getEntries());
               int first = Math.max(0, this.firstVisibleEntry);
               int end = Math.min(entries.size(), first + 5);
               float entryY = this.y + ColorTheme.SLIDER_ROW_HEIGHT + ColorTheme.CONTENT_PADDING;

               for (int indexx = first; indexx < end; indexx++) {
                  String entry = entries.get(indexx);
                  float entryHeight = 14.0F;
                  float removeWidth = 14.0F;
                  float removeX = rowX + rowWidth - ColorTheme.CONTENT_PADDING - removeWidth - 2.0F;
                  if (ColorTheme.contains(removeX, entryY, removeWidth, entryHeight, (float)mouseX, (float)mouseY)) {
                     this.setting.removeEntry(entry);
                     return true;
                  }

                  entryY += entryHeight + ColorTheme.SEARCH_GAP;
               }
            }

            ScreenManager.focusedSetting = null;
            return false;
         }
      }
   }

   @Override
   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (ScreenManager.focusedSetting != this.setting) {
         return false;
      } else {
         String text = this.setting.getText();
         if (keyCode == InputKey.BACKSPACE.code()) {
            if (KeyModifier.CONTROL.isSet(modifiers)) {
               int previous = previousWordStart(text, this.caret);
               this.setting.setText(text.substring(0, previous) + text.substring(this.caret));
               this.caret = previous;
            } else if (this.caret > 0) {
               int previous = this.caret - 1;
               this.setting.setText(text.substring(0, previous) + text.substring(this.caret));
               this.caret = previous;
            }
         } else if (keyCode == InputKey.DELETE.code()) {
            if (this.caret < text.length()) {
               this.setting.setText(text.substring(0, this.caret) + text.substring(this.caret + 1));
            }
         } else if (keyCode == InputKey.LEFT.code()) {
            this.caret = Math.max(0, this.caret - 1);
         } else if (keyCode == InputKey.RIGHT.code()) {
            this.caret = Math.min(text.length(), this.caret + 1);
         } else if (keyCode == InputKey.HOME.code()) {
            this.caret = 0;
         } else {
            if (keyCode != InputKey.END.code()) {
               if (keyCode != InputKey.ENTER.code()) {
                  if (keyCode == InputKey.ESCAPE.code()) {
                     ScreenManager.focusedSetting = null;
                     return true;
                  }

                  return false;
               }

               if (this.setting.isListMode() && !text.trim().isEmpty()) {
                  this.setting.addEntry(text);
                  this.setting.setText("");
                  this.caret = 0;
               } else {
                  ScreenManager.focusedSetting = null;
               }

               return true;
            }

            this.caret = text.length();
         }

         this.caretPulse.start(0.0, 1.0);
         return true;
      }
   }

   @Override
   public void charTyped(char character, int modifiers) {
      if (ScreenManager.focusedSetting == this.setting && character >= ' ' && character != 127) {
         String text = this.setting.getText();
         if (text.length() < this.setting.getMaximumLength()) {
            int position = Math.min(this.caret, text.length());
            String updated = text.substring(0, position) + character + text.substring(position);
            this.setting.setText(updated);
            this.caret = position + 1;
            this.caretPulse.start(0.0, 1.0);
         }
      }
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
      if (this.expanded && this.setting.getEntries().size() > 5) {
         float top = this.y + this.baseHeight();
         float listHeight = this.listHeight();
         if (!(mouseY < top) && !(mouseY > top + listHeight)) {
            this.firstVisibleEntry = Math.clamp((long)(this.firstVisibleEntry - (int)amount), 0, this.setting.getEntries().size() - 5);
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
   }

   private static int previousWordStart(String text, int caret) {
      int index = caret;

      while (index > 0 && text.charAt(index - 1) == ' ') {
         index--;
      }

      while (index > 0 && text.charAt(index - 1) != ' ') {
         index--;
      }

      return index;
   }

   public TextSetting setting() {
      return this.setting;
   }
}
