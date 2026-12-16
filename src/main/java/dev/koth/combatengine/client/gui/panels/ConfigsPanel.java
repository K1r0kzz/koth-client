package dev.koth.combatengine.client.gui.panels;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.config.StoreMeta;
import dev.koth.combatengine.client.gfx.ImageDecoder;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gui.CategoryPanelScreen;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.internals.ClickGui;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.utils.chat.ChatHudMessages;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

public class ConfigsPanel {
   static final float WIDTH = 344.0F;
   static final float HEIGHT = 232.0F;
   static final float PADDING = 10.0F;
   static final float RADIUS = 10.0F;
   static final float HEADER_HEIGHT = 24.0F;
   static final float HEADER_BUTTON_SIZE = 18.0F;
   static final float CARD_HEIGHT = 72.0F;
   static final float CARD_RADIUS = 8.0F;
   static final float CARD_GAP = 6.0F;
   static final float ACTION_HEIGHT = 14.0F;
   static final float ACTION_GAP = 6.0F;
   static final float ACTION_RADIUS = 4.0F;
   static final float SCROLLBAR_WIDTH = 4.0F;
   static final float SCROLLBAR_RADIUS = 2.0F;
   static final int COLUMNS = 3;
   static final float POPUP_WIDTH = 230.0F;
   static final float POPUP_HEIGHT = 76.0F;
   static final float POPUP_RADIUS = 12.0F;
   static final float POPUP_ICON_SIZE = 28.0F;
   static final float POPUP_FIELD_HEIGHT = 16.0F;
   static final float POPUP_BUTTON_SIZE = 18.0F;
   static final float POPUP_DRAG_HEIGHT = 32.0F;
   private static final String TITLE = "Configs";
   private static final String NEW_TITLE = "New Config";
   private static final String NAME_HINT = "Config name";
   private static final String SAVE = "Save";
   private static final String LOAD = "Load";
   private static final String LOCAL = "local";
   private static final String EMPTY_TITLE = "No saved configs yet";
   private static final String EMPTY_HINT = "Use the top-right button later.";
   private static final String SAVED_PREFIX = "saved ";
   private static final String SAVED_NEW_PREFIX = "saved ";
   private static final String LOADED_PREFIX = "loaded ";
   private static final String FAILED_PREFIX = "failed to ";
   private static final String SAVE_PREFIX = "save ";
   private static final String LOAD_PREFIX = "load ";
   private static final String FAILED_SAVE_PREFIX = "failed to save ";
   private static final String NAME_REQUIRED = "enter a config name";
   private static final String SINGLEPLAYER = "singleplayer";
   private static final String ICON_ERROR = "Failed to decode glass config icon for profile '{}': {}";
   private static final String ELLIPSIS = "...";
   private static final String AUTOSAVE = "_autosave";
   private final CategoryPanelScreen screen;
   private float x;
   private float y;
   private float scroll;
   private float maxScroll;
   private final Map<String, TextureView> iconTextures = new HashMap<>();
   private final List<ConfigActionButton> actionButtons = new ArrayList<>();
   private TextureView serverIcon;
   private byte[] serverIconBytes;
   private boolean positionInitialized;
   private boolean dragging;
   private float dragOffsetX;
   private float dragOffsetY;
   private boolean createPopupOpen;
   private boolean popupPositionInitialized;
   private float popupX;
   private float popupY;
   private boolean popupDragging;
   private float popupDragOffsetX;
   private float popupDragOffsetY;
   private boolean nameFocused;
   private String configName = "";
   private int nameCursor = 0;

   public ConfigsPanel(CategoryPanelScreen screen) {
      this.screen = screen;
   }

   public void render(UiRenderer renderer, float viewportWidth, int mouseX, int mouseY, float opacity, TextureView backdrop, float baselineY) {
      this.initializePosition(viewportWidth, baselineY);
      this.initializePopupPosition();
      int contentMouseX = mouseX;
      int contentMouseY = mouseY;
      if (this.createPopupOpen && ColorTheme.contains(this.popupX, this.popupY, 230.0F, 76.0F, mouseX, mouseY)) {
         contentMouseX = Integer.MIN_VALUE;
         contentMouseY = Integer.MIN_VALUE;
      }

      this.drawBackground(renderer, backdrop, opacity);
      this.drawHeader(renderer, contentMouseX, contentMouseY, opacity);
      this.drawCards(renderer, contentMouseX, contentMouseY, opacity);
      this.drawScrollbar(renderer, opacity);
      if (this.createPopupOpen) {
         this.drawCreatePopup(renderer, backdrop, mouseX, mouseY, opacity);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double vertical) {
      if (this.createPopupOpen && ColorTheme.contains(this.popupX, this.popupY, 230.0F, 76.0F, (float)mouseX, (float)mouseY)) {
         return true;
      } else if (!ColorTheme.contains(this.x, this.y, 344.0F, 232.0F, (float)mouseX, (float)mouseY)) {
         return false;
      } else if (!(this.maxScroll <= 0.0F) && vertical != 0.0) {
         float speed = this.scrollSpeed();
         float nextScroll = Math.clamp(this.scroll - (float)vertical * speed, 0.0F, this.maxScroll);
         this.scroll = nextScroll;
         return true;
      } else {
         return true;
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else if (this.createPopupOpen && this.clickPopup((float)mouseX, (float)mouseY)) {
         return true;
      } else if (this.clickCreateButton((float)mouseX, (float)mouseY)) {
         return true;
      } else if (ColorTheme.contains(this.x, this.y, 344.0F, 24.0F, (float)mouseX, (float)mouseY)) {
         this.dragging = true;
         this.dragOffsetX = this.x - (float)mouseX;
         this.dragOffsetY = this.y - (float)mouseY;
         this.nameFocused = false;
         return true;
      } else {
         for (ConfigActionButton action : this.actionButtons) {
            if (ColorTheme.contains(action.x, action.y, action.width, action.height, (float)mouseX, (float)mouseY)) {
               return this.performAction(action);
            }
         }

         return ColorTheme.contains(this.x, this.y, 344.0F, 232.0F, (float)mouseX, (float)mouseY);
      }
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, int viewportWidth, int viewportHeight) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else if (this.popupDragging) {
         this.popupX = PanelGeometry.clampPosition((float)mouseX + this.popupDragOffsetX, 230.0F, viewportWidth);
         this.popupY = PanelGeometry.clampPosition((float)mouseY + this.popupDragOffsetY, 76.0F, viewportHeight);
         return true;
      } else if (this.dragging) {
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
         boolean captured = this.dragging || this.popupDragging;
         this.dragging = false;
         this.popupDragging = false;
         return captured;
      }
   }

   public boolean charTyped(CharInput input) {
      if (this.createPopupOpen && this.nameFocused) {
         char character = (char)input.codepoint();
         if (Character.isISOControl(character)) {
            return false;
         } else {
            int cursor = Math.clamp((long)this.nameCursor, 0, this.configName.length());
            this.configName = PanelTextEditing.insertCharacter(this.configName, cursor, character);
            this.nameCursor = cursor + 1;
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean keyPressed(KeyInput input) {
      if (!this.createPopupOpen) {
         return false;
      } else if (input.key() == InputKey.ESCAPE.code()) {
         this.createPopupOpen = false;
         this.nameFocused = false;
         return true;
      } else if (!this.nameFocused) {
         return false;
      } else if (input.key() == InputKey.BACKSPACE.code()) {
         if ((input.modifiers() & 2) != 0) {
            int start = this.previousWordStart(this.configName, this.nameCursor);
            this.configName = this.configName.substring(0, start) + this.configName.substring(this.nameCursor);
            this.nameCursor = start;
         } else if (this.nameCursor > 0 && !this.configName.isEmpty()) {
            this.configName = this.configName.substring(0, this.nameCursor - 1) + this.configName.substring(this.nameCursor);
            this.nameCursor--;
         }

         return true;
      } else if (input.key() == InputKey.DELETE.code()) {
         if (this.nameCursor < this.configName.length()) {
            this.configName = this.configName.substring(0, this.nameCursor) + this.configName.substring(this.nameCursor + 1);
         }

         return true;
      } else if (input.key() == InputKey.LEFT.code()) {
         this.nameCursor = Math.max(0, this.nameCursor - 1);
         return true;
      } else if (input.key() == InputKey.RIGHT.code()) {
         this.nameCursor = Math.min(this.configName.length(), this.nameCursor + 1);
         return true;
      } else if (input.key() == InputKey.HOME.code()) {
         this.nameCursor = 0;
         return true;
      } else if (input.key() == InputKey.END.code()) {
         this.nameCursor = this.configName.length();
         return true;
      } else if (input.key() != InputKey.ENTER.code() && input.key() != InputKey.KEYPAD_ENTER.code()) {
         return false;
      } else {
         this.submitConfig();
         return true;
      }
   }

   private void drawBackground(UiRenderer renderer, TextureView backdrop, float opacity) {
      if (backdrop != null) {
         renderer.drawBackdrop(backdrop, this.x, this.y, 344.0F, 232.0F, 10.0F, opacity);
      }

      renderer.drawRoundedRect(this.x, this.y, 344.0F, 232.0F, 10.0F, ColorTheme.multiplyAlpha(ColorTheme.PANEL_FOREGROUND.getRGB(), opacity));
   }

   private void drawHeader(UiRenderer renderer, int mouseX, int mouseY, float opacity) {
      if (FontAsset.INTER_SEMI_BOLD != null) {
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD, "Configs", this.x + 10.0F, this.y + 7.0F, 10.0F, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
      }

      float buttonX = this.x + 344.0F - 10.0F - 18.0F;
      float buttonY = this.y + 3.0F;
      boolean hovered = ColorTheme.contains(buttonX, buttonY, 18.0F, 18.0F, mouseX, mouseY);
      renderer.drawRoundedRect(
         buttonX, buttonY, 18.0F, 18.0F, 5.0F, ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      if (FontAsset.LUCIDE != null) {
         float size = 8.0F;
         String glyph = "\ue13d";
         float width = FontAsset.LUCIDE.measureText(glyph, size);
         float textX = buttonX + (18.0F - width) / 2.0F;
         float textY = buttonY + 9.0F - size / 2.0F;
         renderer.drawText(FontAsset.LUCIDE, glyph, textX, textY, size, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity));
      }
   }

   private void drawCreatePopup(UiRenderer renderer, TextureView backdrop, int mouseX, int mouseY, float opacity) {
      if (backdrop != null) {
         renderer.drawBackdrop(backdrop, this.popupX, this.popupY, 230.0F, 76.0F, 12.0F, opacity);
      }

      renderer.drawRoundedRect(this.popupX, this.popupY, 230.0F, 76.0F, 12.0F, ColorTheme.multiplyAlpha(ColorTheme.PANEL_FOREGROUND.getRGB(), opacity));
      float iconX = this.popupX + 10.0F;
      float iconY = this.popupY + 10.0F;
      renderer.drawRoundedRect(iconX, iconY, 28.0F, 28.0F, 8.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_HOVER.getRGB(), opacity));
      TextureView icon = this.currentServerIcon();
      if (icon != null) {
         renderer.drawImage(icon, iconX, iconY, 28.0F, 28.0F, 8.0F, opacity);
      } else if (FontAsset.LUCIDE != null) {
         float size = 10.0F;
         String glyph = "\ue0cf";
         float width = FontAsset.LUCIDE.measureText(glyph, size);
         float textX = iconX + (28.0F - width) / 2.0F;
         float textY = iconY + 14.0F - size / 2.0F;
         renderer.drawText(FontAsset.LUCIDE, glyph, textX, textY, size, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity));
      }

      if (FontAsset.INTER_SEMI_BOLD != null) {
         String title = this.configName.isBlank() ? "New Config" : this.configName;
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.ellipsize(title, 130.0F, 8.0F),
            this.popupX + 48.0F,
            this.popupY + 18.0F,
            8.0F,
            ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
      }

      float fieldX = this.popupX + 10.0F;
      float fieldY = this.popupY + 76.0F - 16.0F - 10.0F;
      float fieldWidth = 184.0F;
      boolean hovered = ColorTheme.contains(fieldX, fieldY, fieldWidth, 16.0F, mouseX, mouseY);
      renderer.drawRoundedRect(
         fieldX,
         fieldY,
         fieldWidth,
         16.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLOT_BACKGROUND, this.nameFocused ? 220 : (hovered ? 190 : 160)), opacity)
      );
      if (FontAsset.INTER_SEMI_BOLD != null) {
         String label = this.configName.isBlank() ? "Config name" : this.configName;
         int color = ColorTheme.multiplyAlpha(this.configName.isBlank() ? ColorTheme.SECONDARY_TEXT : ColorTheme.SELECTED_OPTION_TEXT, opacity);
         renderer.drawText(FontAsset.INTER_SEMI_BOLD, this.ellipsize(label, fieldWidth - 12.0F, 6.0F), fieldX + 6.0F, fieldY + 4.0F, 6.0F, color);
         if (this.nameFocused && this.caretVisible()) {
            int cursor = Math.clamp((long)this.nameCursor, 0, this.configName.length());
            float caret = fieldX + 6.0F + FontAsset.INTER_SEMI_BOLD.measureText(this.configName.substring(0, cursor), 6.0F);
            float right = fieldX + fieldWidth - 6.0F;
            caret = Math.min(caret, right);
            renderer.drawRoundedRect(caret, fieldY + 3.0F, 1.0F, 10.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.SLIDER_FILL, opacity));
         }
      }

      float buttonX = fieldX + fieldWidth + 8.0F;
      float buttonY = fieldY - 1.0F;
      boolean buttonHovered = ColorTheme.contains(buttonX, buttonY, 18.0F, 18.0F, mouseX, mouseY);
      renderer.drawRoundedRect(
         buttonX, buttonY, 18.0F, 18.0F, 6.0F, ColorTheme.multiplyAlpha((buttonHovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      if (FontAsset.LUCIDE != null) {
         float size = 9.0F;
         String glyph = "\ue06c";
         float width = FontAsset.LUCIDE.measureText(glyph, size);
         float textX = buttonX + (18.0F - width) / 2.0F;
         float textY = buttonY + 9.0F - size / 2.0F;
         renderer.drawText(FontAsset.LUCIDE, glyph, textX, textY, size, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity));
      }
   }

   private void drawCards(UiRenderer renderer, int mouseX, int mouseY, float opacity) {
      this.actionButtons.clear();
      List<StoreMeta> profiles = this.getProfiles();
      if (profiles.isEmpty()) {
         this.drawEmptyCards(renderer, opacity);
      } else {
         float listX = this.x + 10.0F;
         float listY = this.y + 24.0F + 10.0F;
         float listWidth = 314.0F;
         float listHeight = 188.0F;
         float cardWidth = (listWidth - 12.0F) / 3.0F;
         float contentHeight = PanelGeometry.configGridHeight(profiles.size());
         this.maxScroll = Math.max(0.0F, contentHeight - listHeight);
         this.scroll = Math.clamp(this.scroll, 0.0F, this.maxScroll);
         renderer.pushScissor(listX, listY, listWidth, listHeight);

         for (int index = 0; index < profiles.size(); index++) {
            int column = index % 3;
            int row = index / 3;
            float cardX = listX + column * (cardWidth + 6.0F);
            float cardY = listY + row * 78.0F - this.scroll;
            if (!(cardY + 72.0F < listY) && !(cardY > listY + listHeight)) {
               StoreMeta profile = profiles.get(index);
               boolean hovered = ColorTheme.contains(cardX, cardY, cardWidth, 72.0F, mouseX, mouseY);
               this.drawCard(renderer, cardX, cardY, cardWidth, opacity, hovered, profile, mouseX, mouseY);
            }
         }

         renderer.popScissor();
      }
   }

   private void drawCard(UiRenderer renderer, float cardX, float cardY, float width, float opacity, boolean hovered, StoreMeta profile, int mouseX, int mouseY) {
      renderer.drawRoundedRect(
         cardX, cardY, width, 72.0F, 8.0F, ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      float iconSize = 22.0F;
      float iconX = cardX + 8.0F;
      float iconY = cardY + 8.0F;
      renderer.drawRoundedRect(iconX, iconY, iconSize, iconSize, 5.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_HOVER.getRGB(), opacity));
      TextureView icon = this.profileIcon(profile);
      if (icon != null) {
         renderer.drawImage(icon, iconX, iconY, iconSize, iconSize, 5.0F, opacity);
      } else if (FontAsset.LUCIDE != null) {
         float size = 8.0F;
         String glyph = "\ue1f3";
         float glyphWidth = FontAsset.LUCIDE.measureText(glyph, size);
         float textX = iconX + (iconSize - glyphWidth) / 2.0F;
         float textY = iconY + iconSize / 2.0F - size / 2.0F;
         renderer.drawText(FontAsset.LUCIDE, glyph, textX, textY, size, ColorTheme.multiplyAlpha(ColorTheme.TAB_ACTIVE_TEXT, opacity));
      }

      float titleX = iconX + iconSize + 6.0F;
      float textWidth = width - (titleX - cardX) - 8.0F;
      if (FontAsset.INTER_SEMI_BOLD != null) {
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.ellipsize(profile.name(), textWidth, 8.0F),
            titleX,
            cardY + 9.0F,
            8.0F,
            ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.ellipsize(this.serverLabel(profile), textWidth, 6.0F),
            cardX + 8.0F,
            cardY + 31.0F,
            6.0F,
            ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
         );
         renderer.drawText(FontAsset.INTER_SEMI_BOLD, "local", cardX + 8.0F, cardY + 40.0F, 6.0F, ColorTheme.multiplyAlpha(ColorTheme.SECONDARY_TEXT, opacity));
      }

      float buttonX = cardX + 8.0F;
      float buttonY = cardY + 72.0F - 14.0F - 8.0F;
      float buttonWidth = (width - 16.0F - 6.0F) / 2.0F;
      boolean saveHovered = ColorTheme.contains(buttonX, buttonY, buttonWidth, 14.0F, mouseX, mouseY);
      boolean loadHovered = ColorTheme.contains(buttonX + buttonWidth + 6.0F, buttonY, buttonWidth, 14.0F, mouseX, mouseY);
      this.drawActionButton(renderer, buttonX, buttonY, buttonWidth, opacity, "Save", saveHovered);
      this.drawActionButton(renderer, buttonX + buttonWidth + 6.0F, buttonY, buttonWidth, opacity, "Load", loadHovered);
      this.actionButtons.add(new ConfigActionButton(profile.name(), ConfigAction.SAVE, buttonX, buttonY, buttonWidth, 14.0F));
      this.actionButtons.add(new ConfigActionButton(profile.name(), ConfigAction.LOAD, buttonX + buttonWidth + 6.0F, buttonY, buttonWidth, 14.0F));
   }

   private void drawActionButton(UiRenderer renderer, float buttonX, float buttonY, float width, float opacity, String label, boolean hovered) {
      renderer.drawRoundedRect(
         buttonX, buttonY, width, 14.0F, 4.0F, ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.REGISTRY_SURFACE).getRGB(), opacity)
      );
      if (FontAsset.INTER_SEMI_BOLD != null) {
         float textWidth = FontAsset.INTER_SEMI_BOLD.measureText(label, 6.0F);
         float textX = buttonX + (width - textWidth) / 2.0F;
         float textY = buttonY + 7.0F - 3.0F;
         renderer.drawText(FontAsset.INTER_SEMI_BOLD, label, textX, textY, 6.0F, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity));
      }
   }

   private void drawScrollbar(UiRenderer renderer, float opacity) {
      if (!(this.maxScroll <= 0.0F)) {
         float barX = this.x + 344.0F - 10.0F - 4.0F;
         float barY = this.y + 24.0F + 10.0F;
         float height = 188.0F;
         renderer.drawRoundedRect(barX, barY, 4.0F, height, 2.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_BACKGROUND.getRGB(), opacity));
         float fraction = height / (height + this.maxScroll);
         float thumbHeight = Math.max(18.0F, height * fraction);
         float travel = height - thumbHeight;
         float offset = this.maxScroll <= 0.0F ? 0.0F : travel * (this.scroll / this.maxScroll);
         renderer.drawRoundedRect(barX, barY + offset, 4.0F, thumbHeight, 2.0F, ColorTheme.multiplyAlpha(ColorTheme.SLIDER_FILL.getRGB(), opacity));
      }
   }

   private void drawEmptyCards(UiRenderer renderer, float opacity) {
      this.maxScroll = 0.0F;
      this.scroll = 0.0F;
      float textX = this.x + 10.0F;
      float textY = this.y + 24.0F + 10.0F + 10.0F;
      if (FontAsset.INTER_SEMI_BOLD != null) {
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD, "No saved configs yet", textX, textY, 8.0F, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            "Use the top-right button later.",
            textX,
            textY + 12.0F,
            6.0F,
            ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
         );
      }
   }

   private boolean performAction(ConfigActionButton action) {
      if (KothCombatClient.ModuleConfig == null) {
         return true;
      } else {
         boolean success = switch (action.action) {
            case SAVE -> KothCombatClient.ModuleConfig.save(action.configName);
            case LOAD -> KothCombatClient.ModuleConfig.load(action.configName);
         };
         if (success) {
            ChatHudMessages.addMessage(Text.literal(Concat.strings(action.action == ConfigAction.SAVE ? "saved " : "loaded ", action.configName).toString()));
         } else {
            ChatHudMessages.addMessage(
               Text.literal(Concat.strings("failed to ", action.action == ConfigAction.SAVE ? "save " : "load ", action.configName).toString())
            );
         }

         return true;
      }
   }

   private boolean clickCreateButton(float mouseX, float mouseY) {
      if (!ColorTheme.contains(this.createButtonX(), this.createButtonY(), 18.0F, 18.0F, mouseX, mouseY)) {
         return false;
      } else {
         this.createPopupOpen = true;
         this.nameFocused = true;
         this.nameCursor = this.configName.length();
         this.initializePopupPosition();
         return true;
      }
   }

   private boolean clickPopup(float mouseX, float mouseY) {
      if (!ColorTheme.contains(this.popupX, this.popupY, 230.0F, 76.0F, mouseX, mouseY)) {
         this.nameFocused = false;
         return false;
      } else {
         float buttonX = this.popupSubmitX();
         if (ColorTheme.contains(buttonX, this.popupSubmitY(), 18.0F, 18.0F, mouseX, mouseY)) {
            this.submitConfig();
            return true;
         } else {
            float fieldX = this.popupFieldX();
            if (ColorTheme.contains(fieldX, this.popupFieldY(), this.popupFieldWidth(), 16.0F, mouseX, mouseY)) {
               this.nameFocused = true;
               this.nameCursor = this.cursorAt(mouseX, fieldX + 6.0F);
               return true;
            } else if (ColorTheme.contains(this.popupX, this.popupY, 230.0F, 32.0F, mouseX, mouseY)) {
               this.popupDragging = true;
               this.popupDragOffsetX = this.popupX - mouseX;
               this.popupDragOffsetY = this.popupY - mouseY;
               this.nameFocused = false;
               return true;
            } else {
               this.nameFocused = false;
               return true;
            }
         }
      }
   }

   private void submitConfig() {
      String name = this.configName.trim();
      if (name.isEmpty()) {
         ChatHudMessages.addMessage(Text.literal("enter a config name"));
      } else if (KothCombatClient.ModuleConfig != null) {
         boolean saved = KothCombatClient.ModuleConfig.save(name);
         if (!saved) {
            ChatHudMessages.addMessage(Text.literal(Concat.strings("failed to save ", name).toString()));
         } else {
            this.createPopupOpen = false;
            this.nameFocused = false;
            this.configName = "";
            this.nameCursor = 0;
            ChatHudMessages.addMessage(Text.literal(Concat.strings("saved ", name).toString()));
         }
      }
   }

   private float scrollSpeed() {
      ClickGui Module = this.screen.ClickGui;
      return Module == null ? ColorTheme.SCROLL_SPEED : Module.getScrollSpeed();
   }

   private void initializePosition(float viewportWidth, float baselineY) {
      if (!this.positionInitialized) {
         this.x = (viewportWidth - 344.0F) / 2.0F;
         this.y = baselineY + 8.0F;
         this.positionInitialized = true;
      }
   }

   private void initializePopupPosition() {
      if (!this.popupPositionInitialized) {
         this.popupX = this.x + 344.0F + 12.0F;
         this.popupY = this.y + 18.0F;
         this.popupPositionInitialized = true;
      }
   }

   private float createButtonX() {
      return this.x + 344.0F - 10.0F - 18.0F;
   }

   private float createButtonY() {
      return this.y + 3.0F;
   }

   private float popupFieldX() {
      return this.popupX + 10.0F;
   }

   private float popupFieldY() {
      return this.popupY + 76.0F - 16.0F - 10.0F;
   }

   private float popupFieldWidth() {
      return 184.0F;
   }

   private float popupSubmitX() {
      return this.popupFieldX() + this.popupFieldWidth() + 8.0F;
   }

   private float popupSubmitY() {
      return this.popupFieldY() - 1.0F;
   }

   private String serverLabel(StoreMeta profile) {
      if (profile.serverIp() != null && !profile.serverIp().isBlank()) {
         return profile.serverIp();
      } else {
         return profile.serverName() != null && !profile.serverName().isBlank() ? profile.serverName() : "singleplayer";
      }
   }

   private TextureView profileIcon(StoreMeta profile) {
      byte[] bytes = profile.serverIcon();
      if (bytes != null && bytes.length != 0) {
         try {
            return this.iconTextures.computeIfAbsent(profile.name(), ignored -> ImageDecoder.decodeTexture(KothCombatClient.renderDevice, bytes));
         } catch (Exception var4) {
            KothCombatClient.LOGGER.warn("Failed to decode glass config icon for profile '{}': {}", profile.name(), var4.getMessage());
            return null;
         }
      } else {
         return null;
      }
   }

   private TextureView currentServerIcon() {
      ServerInfo server = MinecraftClient.getInstance().getCurrentServerEntry();
      if (server == null) {
         return null;
      } else {
         byte[] bytes = server.getFavicon();
         if (bytes == null || bytes.length == 0) {
            return null;
         } else if (this.serverIcon != null && Arrays.equals(this.serverIconBytes, bytes)) {
            return this.serverIcon;
         } else {
            this.serverIconBytes = (byte[])bytes.clone();
            this.serverIcon = ImageDecoder.decodeTexture(KothCombatClient.renderDevice, this.serverIconBytes);
            return this.serverIcon;
         }
      }
   }

   private boolean caretVisible() {
      return System.currentTimeMillis() / 500L % 2L == 0L;
   }

   private int cursorAt(float mouseX, float textX) {
      if (FontAsset.INTER_SEMI_BOLD == null) {
         return this.configName.length();
      } else {
         float offset = mouseX - textX;
         if (offset <= 0.0F) {
            return 0;
         } else {
            for (int index = 0; index <= this.configName.length(); index++) {
               float width = FontAsset.INTER_SEMI_BOLD.measureText(this.configName.substring(0, index), 6.0F);
               if (offset <= width) {
                  return index;
               }
            }

            return this.configName.length();
         }
      }
   }

   private int previousWordStart(String text, int cursor) {
      int index = Math.clamp((long)cursor, 0, text.length());

      while (index > 0 && text.charAt(index - 1) == ' ') {
         index--;
      }

      while (index > 0 && text.charAt(index - 1) != ' ') {
         index--;
      }

      return index;
   }

   private CharSequence ellipsize(String text, float width, float size) {
      if (FontAsset.INTER_SEMI_BOLD == null) {
         return text;
      } else if (FontAsset.INTER_SEMI_BOLD.measureText(text, size) <= width) {
         return text;
      } else {
         for (int index = text.length() - 1; index > 0; index--) {
            String shortened = text.substring(0, index) + "...";
            if (FontAsset.INTER_SEMI_BOLD.measureText(shortened, size) <= width) {
               return shortened;
            }
         }

         return "...";
      }
   }

   private List<StoreMeta> getProfiles() {
      if (KothCombatClient.ModuleConfig == null) {
         return List.of();
      } else {
         ArrayList<StoreMeta> result = new ArrayList<>(KothCombatClient.ModuleConfig.list());
         result.removeIf(profile -> "_autosave".equals(profile.name()));
         result.sort(Comparator.comparing(StoreMeta::name));
         return result;
      }
   }
}
