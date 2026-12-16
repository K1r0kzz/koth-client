package dev.koth.combatengine.client.gui.panels;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gui.CategoryPanelScreen;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.internals.ClickGui;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.runtime.ScriptFeature;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

public class ScriptsPanel {
   private static final float ROW_HEIGHT = 44.0F;
   private static final float BUTTON_WIDTH = 54.0F;
   private static final float BUTTON_HEIGHT = 18.0F;
   private static final float SEARCH_WIDTH = 130.0F;
   private static final float SEARCH_HEIGHT = 14.0F;
   private static final Color LOADED_OVERLAY = new Color(120, 230, 165, 20);
   private final CategoryPanelScreen screen;
   private float x;
   private float y;
   private float scroll;
   private float maxScroll;
   private final List<ScriptActionButton> buttons = new ArrayList<>();
   private boolean positioned;
   private boolean dragging;
   private float dragOffsetX;
   private float dragOffsetY;
   private boolean searchFocused;
   private String search = "";
   private static final String RELOAD_LABEL = "Reload";
   private static final String NOT_LOADED = "not loaded";
   private static final String LOAD_LABEL = "Load";
   private static final String NO_MATCHES = "No matches";
   private static final String DROP_HINT = "Drop .js files into KOTH/scripts";
   private static final String UNLOAD_LABEL = "Unload";
   private static final String NO_SCRIPTS = "No scripts found";
   private static final String SEARCH_HINT = "Search...";
   private static final String TITLE = "Scripts";
   private static final String ELLIPSIS = "...";

   public ScriptsPanel(CategoryPanelScreen screen) {
      this.screen = screen;
   }

   public void render(UiRenderer renderer, float viewportWidth, int mouseX, int mouseY, float opacity, TextureView backdrop, float topOffset) {
      this.initializePosition(viewportWidth, topOffset);
      this.renderBackground(renderer, backdrop, opacity);
      this.renderHeader(renderer, mouseX, mouseY, opacity);
      this.renderScripts(renderer, mouseX, mouseY, opacity);
      this.renderScrollbar(renderer, opacity);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
      if (!ColorTheme.contains(this.x, this.y, 344.0F, 232.0F, (float)mouseX, (float)mouseY)) {
         return false;
      } else if (!(this.maxScroll <= 0.0F) && amount != 0.0) {
         this.scroll = Math.clamp(this.scroll - (float)amount * this.scrollSpeed(), 0.0F, this.maxScroll);
         return true;
      } else {
         return true;
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else if (ColorTheme.contains(this.searchX(), this.searchY(), 130.0F, 14.0F, (float)mouseX, (float)mouseY)) {
         this.searchFocused = true;
         return true;
      } else {
         this.searchFocused = false;
         if (ColorTheme.contains(this.x, this.y, 344.0F, 24.0F, (float)mouseX, (float)mouseY)) {
            this.dragging = true;
            this.dragOffsetX = this.x - (float)mouseX;
            this.dragOffsetY = this.y - (float)mouseY;
            return true;
         } else {
            for (ScriptActionButton action : this.buttons) {
               if (ColorTheme.contains(action.x, action.y, action.width, action.height, (float)mouseX, (float)mouseY)) {
                  return this.performAction(action);
               }
            }

            return ColorTheme.contains(this.x, this.y, 344.0F, 232.0F, (float)mouseX, (float)mouseY);
         }
      }
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, int viewportWidth, int viewportHeight) {
      if (InputKey.MOUSE_LEFT.matches(button) && this.dragging) {
         this.x = PanelGeometry.clampPosition((float)mouseX + this.dragOffsetX, 344.0F, viewportWidth);
         this.y = PanelGeometry.clampPosition((float)mouseY + this.dragOffsetY, 232.0F, viewportHeight);
         return true;
      } else {
         return false;
      }
   }

   public boolean mouseReleased(int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         boolean wasDragging = this.dragging;
         this.dragging = false;
         return wasDragging;
      }
   }

   public boolean charTyped(CharInput input) {
      if (!this.searchFocused) {
         return false;
      } else {
         char character = (char)input.codepoint();
         if (Character.isISOControl(character)) {
            return false;
         } else {
            this.search = this.search + character;
            return true;
         }
      }
   }

   public boolean keyPressed(KeyInput input) {
      if (!this.searchFocused) {
         return false;
      } else if (input.key() == InputKey.ESCAPE.code()) {
         this.searchFocused = false;
         return true;
      } else if (input.key() == InputKey.BACKSPACE.code()) {
         if (!this.search.isEmpty()) {
            this.search = this.search.substring(0, this.search.length() - 1);
         }

         return true;
      } else {
         return false;
      }
   }

   private void renderBackground(UiRenderer renderer, TextureView backdrop, float opacity) {
      if (backdrop != null) {
         renderer.drawBackdrop(backdrop, this.x, this.y, 344.0F, 232.0F, 10.0F, opacity);
      }

      renderer.drawRoundedRect(this.x, this.y, 344.0F, 232.0F, 10.0F, ColorTheme.multiplyAlpha(ColorTheme.PANEL_FOREGROUND.getRGB(), opacity));
   }

   private void renderHeader(UiRenderer renderer, int mouseX, int mouseY, float opacity) {
      if (FontAsset.INTER_SEMI_BOLD != null) {
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD, "Scripts", this.x + 10.0F, this.y + 7.0F, 10.0F, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
      }

      float fieldX = this.searchX();
      float fieldY = this.searchY();
      boolean hovered = ColorTheme.contains(fieldX, fieldY, 130.0F, 14.0F, mouseX, mouseY);
      int background = ColorTheme.multiplyAlpha((!this.searchFocused && !hovered ? ColorTheme.ROW_BACKGROUND : ColorTheme.ROW_HOVER).getRGB(), opacity);
      renderer.drawRoundedRect(fieldX, fieldY, 130.0F, 14.0F, 6.0F, background);
      if (FontAsset.INTER_SEMI_BOLD != null) {
         String label = this.search.isEmpty() ? "Search..." : this.search;
         int foreground = ColorTheme.multiplyAlpha(this.search.isEmpty() ? ColorTheme.SECONDARY_TEXT : ColorTheme.SELECTED_OPTION_TEXT, opacity);
         renderer.drawText(FontAsset.INTER_SEMI_BOLD, this.truncate(label, 118.0F, 6.0F), fieldX + 6.0F, fieldY + 7.0F - 3.0F, 6.0F, foreground);
         if (this.searchFocused && this.caretVisible()) {
            float caretX = Math.min(fieldX + 6.0F + FontAsset.INTER_SEMI_BOLD.measureText(this.search, 6.0F), fieldX + 130.0F - 4.0F);
            renderer.drawRoundedRect(caretX, fieldY + 3.0F, 1.0F, 8.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity));
         }
      }
   }

   private void renderScripts(UiRenderer renderer, int mouseX, int mouseY, float opacity) {
      this.buttons.clear();
      List<String> filenames = this.filteredFilenames();
      if (filenames.isEmpty()) {
         this.renderEmptyState(renderer, opacity);
      } else {
         float listX = this.x + 10.0F;
         float listY = this.y + 24.0F + 10.0F;
         float listWidth = 314.0F;
         float listHeight = 188.0F;
         this.maxScroll = Math.max(0.0F, PanelGeometry.scriptListHeight(filenames.size()) - listHeight);
         this.scroll = Math.clamp(this.scroll, 0.0F, this.maxScroll);
         renderer.pushScissor(listX, listY, listWidth, listHeight);

         for (int index = 0; index < filenames.size(); index++) {
            float rowY = listY + index * 50.0F - this.scroll;
            if (!(rowY + 44.0F < listY) && !(rowY > listY + listHeight)) {
               String filename = filenames.get(index);
               ScriptFeature loaded = KothCombatClient.scriptManager.loadedScripts().get(filename);
               boolean hovered = ColorTheme.contains(listX, rowY, listWidth, 44.0F, mouseX, mouseY);
               this.renderRow(renderer, listX, rowY, listWidth, opacity, hovered, filename, loaded, mouseX, mouseY);
            }
         }

         renderer.popScissor();
      }
   }

   private void renderRow(
      UiRenderer renderer, float rowX, float rowY, float width, float opacity, boolean hovered, String filename, ScriptFeature Module, int mouseX, int mouseY
   ) {
      boolean loaded = Module != null;
      int background = ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity);
      renderer.drawRoundedRect(rowX, rowY, width, 44.0F, 8.0F, background);
      if (loaded) {
         renderer.drawRoundedRect(rowX, rowY, width, 44.0F, 8.0F, ColorTheme.multiplyAlpha(LOADED_OVERLAY.getRGB(), opacity));
      }

      float iconSize = 22.0F;
      float iconX = rowX + 8.0F;
      float iconY = rowY + (44.0F - iconSize) / 2.0F;
      renderer.drawRoundedRect(iconX, iconY, iconSize, iconSize, 5.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_HOVER.getRGB(), opacity));
      if (FontAsset.LUCIDE != null) {
         float fontSize = 8.0F;
         String glyph = "\ue0c0";
         float glyphWidth = FontAsset.LUCIDE.measureText(glyph, fontSize);
         renderer.drawText(
            FontAsset.LUCIDE,
            glyph,
            iconX + (iconSize - glyphWidth) / 2.0F,
            iconY + iconSize / 2.0F - fontSize / 2.0F,
            fontSize,
            ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
         );
      }

      float buttonY = rowY + 13.0F;
      float reloadX = rowX + width - 8.0F - 54.0F;
      float unloadX = reloadX - 6.0F - 54.0F;
      float textX = iconX + iconSize + 6.0F;
      float textWidth = unloadX - textX - 6.0F;
      if (FontAsset.INTER_SEMI_BOLD != null) {
         CharSequence name = (CharSequence)(loaded ? Module.getName() : this.filenameStem(filename));
         CharSequence description = (CharSequence)(loaded ? Module.getDescription() : "not loaded");
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.truncate(name, textWidth, 8.0F),
            textX,
            rowY + 10.0F,
            8.0F,
            ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.truncate(description, textWidth, 6.0F),
            textX,
            rowY + 25.0F,
            6.0F,
            ColorTheme.multiplyAlpha(loaded ? ColorTheme.PRIMARY_TEXT : ColorTheme.SECONDARY_TEXT, opacity)
         );
      }

      boolean unloadHovered = loaded && ColorTheme.contains(unloadX, buttonY, 54.0F, 18.0F, mouseX, mouseY);
      boolean reloadHovered = ColorTheme.contains(reloadX, buttonY, 54.0F, 18.0F, mouseX, mouseY);
      this.renderButton(renderer, unloadX, buttonY, opacity, "Unload", unloadHovered, loaded);
      this.renderButton(renderer, reloadX, buttonY, opacity, loaded ? "Reload" : "Load", reloadHovered, true);
      if (loaded) {
         this.buttons.add(new ScriptActionButton(filename, ScriptAction.UNLOAD, unloadX, buttonY, 54.0F, 18.0F));
      }

      this.buttons.add(new ScriptActionButton(filename, ScriptAction.RELOAD, reloadX, buttonY, 54.0F, 18.0F));
   }

   private void renderButton(UiRenderer renderer, float buttonX, float buttonY, float opacity, String label, boolean hovered, boolean enabled) {
      int background = !enabled
         ? ColorTheme.multiplyAlpha(ColorTheme.ROW_BACKGROUND.getRGB(), opacity * 0.6F)
         : ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.REGISTRY_SURFACE).getRGB(), opacity);
      renderer.drawRoundedRect(buttonX, buttonY, 54.0F, 18.0F, 4.0F, background);
      if (FontAsset.INTER_SEMI_BOLD != null) {
         float textWidth = FontAsset.INTER_SEMI_BOLD.measureText(label, 7.0F);
         int foreground = ColorTheme.multiplyAlpha(enabled ? ColorTheme.SELECTED_OPTION_TEXT : ColorTheme.SECONDARY_TEXT, opacity);
         renderer.drawText(FontAsset.INTER_SEMI_BOLD, label, buttonX + (54.0F - textWidth) / 2.0F, buttonY + 9.0F - 3.5F, 7.0F, foreground);
      }
   }

   private void renderScrollbar(UiRenderer renderer, float opacity) {
      if (!(this.maxScroll <= 0.0F)) {
         float trackX = this.x + 344.0F - 10.0F - 4.0F;
         float trackY = this.y + 24.0F + 10.0F;
         float trackHeight = 188.0F;
         renderer.drawRoundedRect(trackX, trackY, 4.0F, trackHeight, 2.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_BACKGROUND.getRGB(), opacity));
         float fraction = trackHeight / (trackHeight + this.maxScroll);
         float thumbHeight = Math.max(18.0F, trackHeight * fraction);
         float thumbOffset = (trackHeight - thumbHeight) * (this.scroll / this.maxScroll);
         renderer.drawRoundedRect(trackX, trackY + thumbOffset, 4.0F, thumbHeight, 2.0F, ColorTheme.multiplyAlpha(ColorTheme.SLIDER_FILL.getRGB(), opacity));
      }
   }

   private void renderEmptyState(UiRenderer renderer, float opacity) {
      this.maxScroll = 0.0F;
      this.scroll = 0.0F;
      if (FontAsset.INTER_SEMI_BOLD != null) {
         float textX = this.x + 10.0F;
         float textY = this.y + 24.0F + 10.0F + 10.0F;
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.search.isBlank() ? "No scripts found" : "No matches",
            textX,
            textY,
            8.0F,
            ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            "Drop .js files into KOTH/scripts",
            textX,
            textY + 12.0F,
            6.0F,
            ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
         );
      }
   }

   private boolean performAction(ScriptActionButton action) {
      if (KothCombatClient.scriptManager == null) {
         return true;
      } else {
         switch (action.action) {
            case UNLOAD:
               KothCombatClient.scriptManager.unload(action.scriptName);
               break;
            case RELOAD:
               KothCombatClient.scriptManager.reload(action.scriptName);
         }

         return true;
      }
   }

   private void initializePosition(float viewportWidth, float topOffset) {
      if (!this.positioned) {
         this.x = (viewportWidth - 344.0F) / 2.0F;
         this.y = topOffset + 8.0F;
         this.positioned = true;
      }
   }

   private float searchX() {
      return this.x + 344.0F - 10.0F - 130.0F;
   }

   private float searchY() {
      return this.y + 5.0F - 1.0F;
   }

   private float scrollSpeed() {
      ClickGui clickGui = this.screen.ClickGui;
      return clickGui == null ? ColorTheme.SCROLL_SPEED : clickGui.getScrollSpeed();
   }

   private boolean caretVisible() {
      return System.currentTimeMillis() / 500L % 2L == 0L;
   }

   private List<String> filteredFilenames() {
      if (KothCombatClient.scriptManager == null) {
         return List.of();
      } else {
         List<String> filenames = KothCombatClient.scriptManager.listFilenames();
         Collections.sort(filenames);
         if (this.search.isBlank()) {
            return filenames;
         } else {
            String query = this.search.toLowerCase();
            List<String> result = new ArrayList<>();

            for (String filename : filenames) {
               if (this.matchesSearch(filename, query)) {
                  result.add(filename);
               }
            }

            return result;
         }
      }
   }

   private boolean matchesSearch(String filename, String query) {
      if (filename.toLowerCase().contains(query)) {
         return true;
      } else {
         ScriptFeature Module = KothCombatClient.scriptManager.loadedScripts().get(filename);
         return Module == null ? false : Concat.containsLowercase(Module.getName(), query) || Concat.containsLowercase(Module.getDescription(), query);
      }
   }

   private String filenameStem(String filename) {
      int dot = filename.lastIndexOf(46);
      return dot > 0 ? filename.substring(0, dot) : filename;
   }

   private CharSequence truncate(CharSequence text, float width, float size) {
      if (FontAsset.INTER_SEMI_BOLD == null) {
         return text;
      } else if (FontAsset.INTER_SEMI_BOLD.measureText(text, size) <= width) {
         return text;
      } else {
         for (int end = text.length() - 1; end > 0; end--) {
            CharSequence shortened = Concat.sequences(text.subSequence(0, end), "...");
            if (FontAsset.INTER_SEMI_BOLD.measureText(shortened, size) <= width) {
               return shortened;
            }
         }

         return "...";
      }
   }
}
