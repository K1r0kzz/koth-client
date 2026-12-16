package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.keyboard.KeyModifier;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.RegistryListSetting;
import dev.koth.combatengine.client.settings.list.RegistryEntryGroup;
import dev.koth.combatengine.client.settings.list.SelectionState;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.Concat;
import dev.koth.combatengine.client.utils.strings.TextBuffers;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class RegistryMultiSelectWidget<T> implements SettingWidget {
   private final RegistryListSetting<T> setting;
   private final List<RegistryEntryGroup<T>> groups;
   private final Function<T, String> entryLabel;
   private float x;
   private float y;
   private boolean expanded = false;
   private final Tween expansion;
   private String search = "";
   private int caret = 0;
   private final Tween caretPulse;
   private boolean showGroups = true;
   private static final int VISIBLE_ROWS = 8;
   private int scrollOffset = 0;
   private static final String SELECTION_SUFFIX = new String(new char[]{' ', 's', 'e', 'l', '.'}).intern();

   public RegistryMultiSelectWidget(RegistryListSetting<T> setting) {
      this.expansion = new Tween(Easing.EASE_OUT_CUBIC, 200.0);
      this.caretPulse = new Tween(Easing.EASE_IN_OUT_QUART, 400.0);
      this.setting = setting;
      this.groups = setting.getGroups();
      this.entryLabel = setting.getEntryLabel();
      this.showGroups = !this.groups.isEmpty();
      this.expansion.start(0.0, 0.0);
   }

   private float popupHeight() {
      if (!this.expanded) {
         return 0.0F;
      } else {
         float rows = 8.0F * (ColorTheme.ROW_HEIGHT - 2.0F);
         if (this.groups.isEmpty()) {
            return ColorTheme.ROW_HEIGHT + ColorTheme.SEARCH_GAP + rows + ColorTheme.CONTENT_PADDING;
         } else {
            float tabHeight = ColorTheme.ROW_HEIGHT * 0.7F;
            return ColorTheme.ROW_HEIGHT + ColorTheme.SEARCH_GAP + tabHeight + ColorTheme.SEARCH_GAP + rows + ColorTheme.CONTENT_PADDING;
         }
      }
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
      this.expansion.setTarget(this.expanded ? 1.0 : 0.0);
      float progress = (float)this.expansion.value();
      float rowX = x + ColorTheme.ROW_INDENT;
      float width = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      float height = this.height();
      boolean hovered = ColorTheme.contains(rowX, y, width, ColorTheme.ROW_HEIGHT, mouseX, mouseY);
      if (hovered) {
         CharSequence description = this.setting.getDescription();
         if (description != null && description.length() > 0) {
            HintRenderer.offer(this.setting, this.setting.getLabel(), description, mouseX, mouseY);
         }
      }

      renderer.drawRoundedRect(
         rowX,
         y,
         width,
         height,
         ColorTheme.ROW_RADIUS,
         ColorTheme.multiplyAlpha((hovered ? ColorTheme.REGISTRY_SURFACE : ColorTheme.REGISTRY_BACKGROUND).getRGB(), opacity)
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
      int count = this.setting.getSelectedCount();
      CharSequence countText = count == 0 ? CatalogText.literal("None") : Concat.strings(String.valueOf(count), SELECTION_SUFFIX);
      float countWidth = FontAsset.INTER_SEMI_BOLD.measureText(countText, 6.0F);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         countText,
         rowX + width - ColorTheme.CONTENT_PADDING - countWidth,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity)
      );
      if (progress > ColorTheme.VISIBLE_ANIMATION_THRESHOLD) {
         int alpha = (int)(progress * 255.0F);
         float rowY = y + ColorTheme.ROW_HEIGHT;
         renderer.drawRoundedRect(
            rowX + ColorTheme.CONTENT_PADDING,
            rowY,
            width - ColorTheme.CONTENT_PADDING * 2.0F,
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
               rowY + ColorTheme.ROW_HEIGHT / 2.0F - 3.0F,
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
                  rowY + 2.0F,
                  1.0F,
                  ColorTheme.ROW_HEIGHT - 4.0F,
                  0.0F,
                  ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLIDER_FILL, caretAlpha), opacity)
               );
            }
         }

         rowY += ColorTheme.ROW_HEIGHT + ColorTheme.SEARCH_GAP;
         if (!this.groups.isEmpty()) {
            float tabHeight = ColorTheme.ROW_HEIGHT * 0.7F;
            float tabWidth = (width - ColorTheme.CONTENT_PADDING * 2.0F - ColorTheme.SEARCH_GAP) / 2.0F;
            int groupColor = ColorTheme.multiplyAlpha(
               ColorTheme.withAlpha(this.showGroups ? ColorTheme.ROW_ACCENT : ColorTheme.REGISTRY_SURFACE, alpha), opacity
            );
            int entryColor = ColorTheme.multiplyAlpha(
               ColorTheme.withAlpha(!this.showGroups ? ColorTheme.ROW_ACCENT : ColorTheme.REGISTRY_SURFACE, alpha), opacity
            );
            renderer.drawRoundedRect(rowX + ColorTheme.CONTENT_PADDING, rowY, tabWidth, tabHeight, ColorTheme.SLOT_RADIUS, groupColor);
            renderer.drawRoundedRect(
               rowX + ColorTheme.CONTENT_PADDING + tabWidth + ColorTheme.SEARCH_GAP, rowY, tabWidth, tabHeight, ColorTheme.SLOT_RADIUS, entryColor
            );
            if (FontAsset.INTER_SEMI_BOLD != null) {
               CharSequence groupsTab = CatalogText.literal("Groups");
               CharSequence entriesTab = CatalogText.literal("Entries");
               renderer.drawText(
                  FontAsset.INTER_SEMI_BOLD,
                  groupsTab,
                  rowX + ColorTheme.CONTENT_PADDING + tabWidth / 2.0F - FontAsset.INTER_SEMI_BOLD.measureText(groupsTab, 5.0F) / 2.0F,
                  rowY + tabHeight / 2.0F - 2.0F,
                  5.0F,
                  ColorTheme.multiplyAlpha(ColorTheme.withAlpha(this.showGroups ? ColorTheme.TAB_ACTIVE_TEXT : ColorTheme.SELECTED_OPTION_TEXT, alpha), opacity)
               );
               renderer.drawText(
                  FontAsset.INTER_SEMI_BOLD,
                  entriesTab,
                  rowX
                     + ColorTheme.CONTENT_PADDING
                     + tabWidth
                     + ColorTheme.SEARCH_GAP
                     + tabWidth / 2.0F
                     - FontAsset.INTER_SEMI_BOLD.measureText(entriesTab, 5.0F) / 2.0F,
                  rowY + tabHeight / 2.0F - 2.0F,
                  5.0F,
                  ColorTheme.multiplyAlpha(
                     ColorTheme.withAlpha(!this.showGroups ? ColorTheme.TAB_ACTIVE_TEXT : ColorTheme.SELECTED_OPTION_TEXT, alpha), opacity
                  )
               );
            }

            rowY += tabHeight + ColorTheme.SEARCH_GAP;
         }

         if (this.showGroups) {
            List<RegistryEntryGroup<T>> visible = this.filteredGroups(this.groups);
            int first = visible.size() > 8 ? this.scrollOffset : 0;
            int end = visible.size() > 8 ? Math.min(this.scrollOffset + 8, visible.size()) : visible.size();

            for (int index = first; index < end; index++) {
               RegistryEntryGroup<T> group = visible.get(index);
               SelectionState state = this.setting.getGroupState(group);
               if (FontAsset.INTER_SEMI_BOLD != null) {
                  CharSequence marker = state == SelectionState.ALL
                     ? CatalogText.literal("[x]")
                     : (state == SelectionState.PARTIAL ? CatalogText.literal("[~]") : CatalogText.literal("[ ]"));
                  Color color = state == SelectionState.ALL ? ColorTheme.ROW_ACCENT : ColorTheme.SECONDARY_TEXT;
                  renderer.drawText(
                     FontAsset.INTER_SEMI_BOLD,
                     marker,
                     rowX + ColorTheme.CONTENT_PADDING + 4.0F,
                     rowY + (ColorTheme.ROW_HEIGHT - 2.0F) / 2.0F - 3.0F,
                     6.0F,
                     ColorTheme.multiplyAlpha(ColorTheme.withAlpha(color, alpha), opacity)
                  );
                  renderer.drawText(
                     FontAsset.INTER_SEMI_BOLD,
                     TextBuffers.abbreviate(group.label(), 18),
                     rowX + ColorTheme.CONTENT_PADDING + 20.0F,
                     rowY + (ColorTheme.ROW_HEIGHT - 2.0F) / 2.0F - 3.0F,
                     6.0F,
                     ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SELECTED_OPTION_TEXT, alpha), opacity)
                  );
               }

               rowY += ColorTheme.ROW_HEIGHT - 2.0F;
            }
         } else {
            List<T> visible = this.filteredEntries();
            int first = visible.size() > 8 ? this.scrollOffset : 0;
            int end = visible.size() > 8 ? Math.min(this.scrollOffset + 8, visible.size()) : visible.size();

            for (int index = first; index < end; index++) {
               T entry = visible.get(index);
               boolean selected = this.setting.isEntrySelected(entry);
               if (FontAsset.INTER_SEMI_BOLD != null) {
                  CharSequence marker = selected ? CatalogText.literal("[x]") : CatalogText.literal("[ ]");
                  Color color = selected ? ColorTheme.ROW_ACCENT : ColorTheme.SECONDARY_TEXT;
                  renderer.drawText(
                     FontAsset.INTER_SEMI_BOLD,
                     marker,
                     rowX + ColorTheme.CONTENT_PADDING + 4.0F,
                     rowY + (ColorTheme.ROW_HEIGHT - 2.0F) / 2.0F - 3.0F,
                     6.0F,
                     ColorTheme.multiplyAlpha(ColorTheme.withAlpha(color, alpha), opacity)
                  );
                  renderer.drawText(
                     FontAsset.INTER_SEMI_BOLD,
                     TextBuffers.abbreviateString(this.entryLabel.apply(entry), 18),
                     rowX + ColorTheme.CONTENT_PADDING + 20.0F,
                     rowY + (ColorTheme.ROW_HEIGHT - 2.0F) / 2.0F - 3.0F,
                     6.0F,
                     ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SELECTED_OPTION_TEXT, alpha), opacity)
                  );
               }

               rowY += ColorTheme.ROW_HEIGHT - 2.0F;
            }
         }
      }
   }

   private List<RegistryEntryGroup<T>> filteredGroups(List<RegistryEntryGroup<T>> source) {
      List<RegistryEntryGroup<T>> result = new ArrayList<>(source);
      result.sort(Comparator.<RegistryEntryGroup<T>, Integer>comparing(group -> {
         SelectionState state = this.setting.getGroupState((RegistryEntryGroup<T>)group);
         return state == SelectionState.ALL ? 0 : (state == SelectionState.PARTIAL ? 1 : 2);
      }).thenComparing((first, second) -> Concat.compareLowercase(first.label(), second.label())));
      if (this.search.isEmpty()) {
         return result;
      } else {
         String query = this.search.toLowerCase();
         return result.stream().filter(group -> Concat.containsLowercase(group.label(), query)).collect(Collectors.toList());
      }
   }

   private List<T> filteredEntries() {
      List<T> result = new ArrayList<>();
      Predicate<T> filter = this.setting.getEntryFilter();

      for (T entry : this.setting.getRegistry()) {
         if (filter.test(entry)) {
            result.add(entry);
         }
      }

      result.sort(
         Comparator.<T, Boolean>comparing(entryx -> !this.setting.isEntrySelected((T)entryx))
            .thenComparing(entryx -> this.entryLabel.apply((T)entryx).toLowerCase())
      );
      if (this.search.isEmpty()) {
         return result;
      } else {
         String query = this.search.toLowerCase();
         return result.stream().filter(entryx -> this.entryLabel.apply((T)entryx).toLowerCase().contains(query)).collect(Collectors.toList());
      }
   }

   @Override
   public float height() {
      float progress = (float)this.expansion.value();
      float height = ColorTheme.ROW_HEIGHT;
      if (progress > ColorTheme.VISIBLE_ANIMATION_THRESHOLD) {
         height += this.popupHeight() * progress;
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
               float searchY = this.y + ColorTheme.ROW_HEIGHT;
               float tabHeight = ColorTheme.ROW_HEIGHT * 0.7F;
               float listY = this.groups.isEmpty()
                  ? searchY + ColorTheme.ROW_HEIGHT + ColorTheme.SEARCH_GAP
                  : searchY + ColorTheme.ROW_HEIGHT + ColorTheme.SEARCH_GAP + tabHeight + ColorTheme.SEARCH_GAP;
               if (ColorTheme.contains(
                  rowX + ColorTheme.CONTENT_PADDING, searchY, width - ColorTheme.CONTENT_PADDING * 2.0F, ColorTheme.ROW_HEIGHT, (float)mouseX, (float)mouseY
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
                  if (!this.groups.isEmpty()) {
                     float tabY = searchY + ColorTheme.ROW_HEIGHT + ColorTheme.SEARCH_GAP;
                     float tabWidth = (width - ColorTheme.CONTENT_PADDING * 2.0F - ColorTheme.SEARCH_GAP) / 2.0F;
                     if (ColorTheme.contains(rowX + ColorTheme.CONTENT_PADDING, tabY, tabWidth, tabHeight, (float)mouseX, (float)mouseY)) {
                        this.showGroups = true;
                        this.scrollOffset = 0;
                        return true;
                     }

                     if (ColorTheme.contains(
                        rowX + ColorTheme.CONTENT_PADDING + tabWidth + ColorTheme.SEARCH_GAP, tabY, tabWidth, tabHeight, (float)mouseX, (float)mouseY
                     )) {
                        this.showGroups = false;
                        this.scrollOffset = 0;
                        return true;
                     }
                  }

                  if (mouseY >= listY) {
                     if (this.showGroups) {
                        List<RegistryEntryGroup<T>> visible = this.filteredGroups(this.groups);
                        int first = visible.size() > 8 ? this.scrollOffset : 0;
                        int end = visible.size() > 8 ? Math.min(this.scrollOffset + 8, visible.size()) : visible.size();
                        float rowY = listY;

                        for (int index = first; index < end; index++) {
                           if (ColorTheme.contains(
                              rowX + ColorTheme.CONTENT_PADDING,
                              rowY,
                              width - ColorTheme.CONTENT_PADDING * 2.0F,
                              ColorTheme.ROW_HEIGHT - 2.0F,
                              (float)mouseX,
                              (float)mouseY
                           )) {
                              RegistryEntryGroup<T> group = visible.get(index);
                              SelectionState state = this.setting.getGroupState(group);
                              this.setting.setGroupSelected(group, state != SelectionState.ALL);
                              return true;
                           }

                           rowY += ColorTheme.ROW_HEIGHT - 2.0F;
                        }
                     } else {
                        List<T> visible = this.filteredEntries();
                        int first = visible.size() > 8 ? this.scrollOffset : 0;
                        int end = visible.size() > 8 ? Math.min(this.scrollOffset + 8, visible.size()) : visible.size();
                        float rowY = listY;

                        for (int index = first; index < end; index++) {
                           if (ColorTheme.contains(
                              rowX + ColorTheme.CONTENT_PADDING,
                              rowY,
                              width - ColorTheme.CONTENT_PADDING * 2.0F,
                              ColorTheme.ROW_HEIGHT - 2.0F,
                              (float)mouseX,
                              (float)mouseY
                           )) {
                              T entry = visible.get(index);
                              this.setting.setEntrySelected(entry, !this.setting.isEntrySelected(entry));
                              return true;
                           }

                           rowY += ColorTheme.ROW_HEIGHT - 2.0F;
                        }
                     }
                  }

                  ScreenManager.focusedSetting = null;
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
      if (ScreenManager.focusedSetting != this.setting) {
         return false;
      } else {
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
      }
   }

   @Override
   public void charTyped(char character, int modifiers) {
      if (ScreenManager.focusedSetting == this.setting && character >= ' ' && character != 127) {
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
         float top = this.y
            + ColorTheme.ROW_HEIGHT
            + ColorTheme.SEARCH_GAP
            + ColorTheme.ROW_HEIGHT
            + ColorTheme.SEARCH_GAP
            + ColorTheme.ROW_HEIGHT * 0.7F
            + ColorTheme.SEARCH_GAP;
         if (!ColorTheme.contains(rowX, top, width, 8.0F * (ColorTheme.ROW_HEIGHT - 2.0F), (float)mouseX, (float)mouseY)) {
            return false;
         } else {
            int count = this.showGroups ? this.filteredGroups(this.groups).size() : this.filteredEntries().size();
            if (count <= 8) {
               return false;
            } else {
               this.scrollOffset = amount > 0.0 ? Math.max(0, this.scrollOffset - 1) : Math.min(count - 8, this.scrollOffset + 1);
               return true;
            }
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

   public RegistryListSetting<T> setting() {
      return this.setting;
   }
}
