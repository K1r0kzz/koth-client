package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.keyboard.KeyModifier;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.Concat;
import dev.koth.combatengine.client.utils.strings.TextBuffers;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;

public class BooleanGroupWidget implements SettingWidget {
   private final MultiChoiceSetting setting;
   private float x;
   private float y;
   private boolean expanded = false;
   private final Tween expansion;
   private static final int VISIBLE_ROWS = 8;
   private int scrollOffset = 0;
   private String search = "";
   private int caret = 0;
   private final Tween caretPulse;

   public BooleanGroupWidget(MultiChoiceSetting setting) {
      this.expansion = new Tween(Easing.EASE_OUT_CUBIC, 200.0);
      this.caretPulse = new Tween(Easing.EASE_IN_OUT_QUART, 400.0);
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
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         TextBuffers.abbreviate(this.setting.getLabel(), 14),
         rowX + ColorTheme.CONTENT_PADDING,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      int selected = 0;

      for (Boolean value : this.setting.getOptions().values()) {
         if (Boolean.TRUE.equals(value)) {
            selected++;
         }
      }

      CharSequence count = selected == 0 ? CatalogText.literal("None") : Concat.sequences(Concat.integer(selected), CatalogText.literal(" sel."));
      float countWidth = FontAsset.INTER_SEMI_BOLD.measureText(count, 6.0F);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         count,
         rowX + rowWidth - ColorTheme.CONTENT_PADDING - countWidth,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity)
      );
      if (progress > ColorTheme.VISIBLE_ANIMATION_THRESHOLD) {
         int alpha = (int)(progress * 255.0F);
         float optionY = y + ColorTheme.ROW_HEIGHT;
         if (this.setting.isSelectionMode()) {
            renderer.drawRoundedRect(
               rowX + ColorTheme.CONTENT_PADDING,
               optionY,
               rowWidth - ColorTheme.CONTENT_PADDING * 2.0F,
               ColorTheme.ROW_HEIGHT,
               ColorTheme.SLOT_RADIUS,
               ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLOT_BACKGROUND, alpha), opacity)
            );
            if (FontAsset.INTER_SEMI_BOLD != null) {
               CharSequence text = (CharSequence)(this.search.isEmpty() ? CatalogText.literal("Search...") : this.search);
               Color color = this.search.isEmpty() ? ColorTheme.SECONDARY_TEXT : ColorTheme.SELECTED_OPTION_TEXT;
               renderer.drawText(
                  FontAsset.INTER_SEMI_BOLD,
                  text,
                  rowX + ColorTheme.CONTENT_PADDING + 4.0F,
                  optionY + ColorTheme.ROW_HEIGHT / 2.0F - 3.0F,
                  6.0F,
                  ColorTheme.multiplyAlpha(ColorTheme.withAlpha(color, alpha), opacity)
               );
               if (ScreenManager.focusedSetting == this.setting) {
                  if (this.caretPulse.isFinished()) {
                     this.caretPulse.start(this.caretPulse.targetValue(), 1.0 - this.caretPulse.targetValue());
                  }

                  int position = Math.min(this.caret, this.search.length());
                  float caretX = rowX + ColorTheme.CONTENT_PADDING + 4.0F + FontAsset.INTER_SEMI_BOLD.measureText(this.search.substring(0, position), 6.0F);
                  int caretAlpha = (int)(this.caretPulse.value() * alpha);
                  renderer.drawRoundedRect(
                     caretX,
                     optionY + 2.0F,
                     1.0F,
                     ColorTheme.ROW_HEIGHT - 4.0F,
                     0.0F,
                     ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLIDER_FILL, caretAlpha), opacity)
                  );
               }
            }

            optionY += ColorTheme.ROW_HEIGHT + ColorTheme.SEARCH_GAP;
         }

         List<Entry<CharSequence, Boolean>> entries = this.filteredEntries();
         int size = entries.size();
         int first = size > 8 ? this.scrollOffset : 0;
         int end = size > 8 ? Math.min(this.scrollOffset + 8, size) : size;

         for (int index = first; index < end; index++) {
            Entry<CharSequence, Boolean> entry = entries.get(index);
            Color color = Boolean.TRUE.equals(entry.getValue()) ? ColorTheme.SELECTED_OPTION_TEXT : ColorTheme.SECONDARY_TEXT;
            renderer.drawText(
               FontAsset.INTER_SEMI_BOLD,
               entry.getKey(),
               rowX + ColorTheme.CONTENT_PADDING + 4.0F,
               optionY + (ColorTheme.ROW_HEIGHT - 2.0F) / 2.0F - 4.0F,
               6.0F,
               ColorTheme.multiplyAlpha(ColorTheme.withAlpha(color, alpha), opacity)
            );
            optionY += ColorTheme.ROW_HEIGHT - 2.0F;
         }
      }
   }

   private List<Entry<CharSequence, Boolean>> filteredEntries() {
      List<Entry<CharSequence, Boolean>> entries = new ArrayList<>(this.setting.getOptions().entrySet());
      if (this.setting.isSelectionMode() && !this.search.isEmpty()) {
         String query = this.search.toLowerCase();
         List<Entry<CharSequence, Boolean>> filtered = new ArrayList<>();

         for (Entry<CharSequence, Boolean> entry : entries) {
            if (Concat.containsLowercase(entry.getKey(), query)) {
               filtered.add(entry);
            }
         }

         return filtered;
      } else {
         return entries;
      }
   }

   private float searchHeight() {
      return this.setting.isSelectionMode() ? ColorTheme.ROW_HEIGHT + ColorTheme.SEARCH_GAP : 0.0F;
   }

   @Override
   public float height() {
      float progress = (float)this.expansion.value();
      float height = ColorTheme.ROW_HEIGHT;
      if (progress > ColorTheme.VISIBLE_ANIMATION_THRESHOLD) {
         float rows = Math.min(this.setting.getOptions().size(), 8) * (ColorTheme.ROW_HEIGHT - 2.0F);
         height += (this.searchHeight() + rows) * progress;
      }

      return height;
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         float rowX = this.x + ColorTheme.ROW_INDENT;
         float width = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
         if (ColorTheme.contains(rowX, this.y, width, ColorTheme.ROW_HEIGHT, (float)mouseX, (float)mouseY)) {
            this.expanded = !this.expanded;
            if (this.expanded) {
               this.scrollOffset = 0;
               ScreenManager.focusedSetting = null;
            }

            return true;
         } else {
            float progress = (float)this.expansion.value();
            if (this.expanded && progress > ColorTheme.INPUT_ANIMATION_THRESHOLD) {
               if (this.setting.isSelectionMode()
                  && ColorTheme.contains(
                     rowX + ColorTheme.CONTENT_PADDING,
                     this.y + ColorTheme.ROW_HEIGHT,
                     width - ColorTheme.CONTENT_PADDING * 2.0F,
                     ColorTheme.ROW_HEIGHT,
                     (float)mouseX,
                     (float)mouseY
                  )) {
                  ScreenManager.focusedSetting = this.setting;
                  this.caretPulse.start(0.0, 1.0);
                  float relativeX = (float)mouseX - rowX - ColorTheme.CONTENT_PADDING - 4.0F;
                  this.caret = 0;
                  int index = 0;

                  while (index <= this.search.length() && !(relativeX <= FontAsset.INTER_SEMI_BOLD.measureText(this.search.substring(0, index), 6.0F))) {
                     this.caret = index++;
                  }

                  this.caret = Math.min(this.caret, this.search.length());
                  return true;
               } else {
                  List<Entry<CharSequence, Boolean>> entries = this.filteredEntries();
                  int size = entries.size();
                  float visibleHeight = Math.min(size * (ColorTheme.ROW_HEIGHT - 2.0F), 8.0F * (ColorTheme.ROW_HEIGHT - 2.0F));
                  float top = this.y + ColorTheme.ROW_HEIGHT + this.searchHeight();
                  int first = size > 8 ? this.scrollOffset : 0;
                  int end = size > 8 ? Math.min(this.scrollOffset + 8, size) : size;
                  float optionY = top;
                  if (mouseY >= top && mouseY <= top + visibleHeight) {
                     for (int index = first; index < end; index++) {
                        Entry<CharSequence, Boolean> entry = entries.get(index);
                        if (ColorTheme.contains(
                           rowX + ColorTheme.CONTENT_PADDING,
                           optionY,
                           width - ColorTheme.CONTENT_PADDING * 2.0F,
                           ColorTheme.ROW_HEIGHT - 2.0F,
                           (float)mouseX,
                           (float)mouseY
                        )) {
                           this.setting.toggle(entry.getKey());
                           return true;
                        }

                        optionY += ColorTheme.ROW_HEIGHT - 2.0F;
                     }
                  }

                  if (this.setting.isSelectionMode()) {
                     ScreenManager.focusedSetting = null;
                  }

                  return false;
               }
            } else {
               return false;
            }
         }
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
   }

   @Override
   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.setting.isSelectionMode() && ScreenManager.focusedSetting == this.setting) {
         if (keyCode == InputKey.BACKSPACE.code()) {
            if (KeyModifier.CONTROL.isSet(modifiers)) {
               int previous = previousWordStart(this.search, this.caret);
               this.search = this.search.substring(0, previous) + this.search.substring(this.caret);
               this.caret = previous;
               this.scrollOffset = 0;
            } else if (this.caret > 0) {
               this.search = this.search.substring(0, this.caret - 1) + this.search.substring(this.caret);
               this.caret--;
               this.scrollOffset = 0;
            }
         } else if (keyCode == InputKey.DELETE.code()) {
            if (this.caret < this.search.length()) {
               this.search = this.search.substring(0, this.caret) + this.search.substring(this.caret + 1);
               this.scrollOffset = 0;
            }
         } else if (keyCode == InputKey.LEFT.code()) {
            this.caret = Math.max(0, this.caret - 1);
         } else if (keyCode == InputKey.RIGHT.code()) {
            this.caret = Math.min(this.search.length(), this.caret + 1);
         } else if (keyCode == InputKey.HOME.code()) {
            this.caret = 0;
         } else {
            if (keyCode != InputKey.END.code()) {
               if (keyCode == InputKey.ESCAPE.code()) {
                  ScreenManager.focusedSetting = null;
                  return true;
               }

               return false;
            }

            this.caret = this.search.length();
         }

         this.caretPulse.start(0.0, 1.0);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public void charTyped(char character, int modifiers) {
      if (this.setting.isSelectionMode() && ScreenManager.focusedSetting == this.setting && character >= ' ' && character != 127) {
         int position = Math.min(this.caret, this.search.length());
         this.search = this.search.substring(0, position) + character + this.search.substring(position);
         this.caret = position + 1;
         this.scrollOffset = 0;
         this.caretPulse.start(0.0, 1.0);
      }
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
      float progress = (float)this.expansion.value();
      if (this.expanded && progress > ColorTheme.INPUT_ANIMATION_THRESHOLD) {
         float rowX = this.x + ColorTheme.ROW_INDENT;
         float width = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
         int size = this.filteredEntries().size();
         if (size > 8 && ColorTheme.contains(rowX, this.y, width, this.height(), (float)mouseX, (float)mouseY)) {
            float top = this.y + ColorTheme.ROW_HEIGHT + this.searchHeight();
            float visibleHeight = Math.min(size * (ColorTheme.ROW_HEIGHT - 2.0F), 8.0F * (ColorTheme.ROW_HEIGHT - 2.0F));
            if (!(mouseY < top) && !(mouseY > top + visibleHeight)) {
               if (amount > 0.0) {
                  this.scrollOffset = Math.max(0, this.scrollOffset - 1);
               } else if (amount < 0.0) {
                  this.scrollOffset = Math.min(size - 8, this.scrollOffset + 1);
               }

               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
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

   public MultiChoiceSetting setting() {
      return this.setting;
   }
}
