package dev.koth.combatengine.client.gui.panels;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.TextureResources;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gui.CategoryPanelScreen;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.internals.ClickGui;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.utils.interaction.EntityInteractions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.PlayerListEntry;

public class FriendsPanel {
   private static final float WIDTH = 238.0F;
   private static final float HEIGHT = 250.0F;
   private static final float PADDING = 10.0F;
   private static final float RADIUS = 14.0F;
   private static final float HEADER_HEIGHT = 24.0F;
   private static final float HEADER_BUTTON_SIZE = 18.0F;
   private static final float SEARCH_HEIGHT = 16.0F;
   private static final float ROW_HEIGHT = 18.0F;
   private static final float ROW_RADIUS = 5.0F;
   private static final float ROW_GAP = 4.0F;
   private static final float HEAD_SIZE = 12.0F;
   private static final float ROW_BUTTON_SIZE = 14.0F;
   private static final float SCROLLBAR_WIDTH = 4.0F;
   private static final float SCROLLBAR_RADIUS = 2.0F;
   private static final float POPUP_WIDTH = 202.0F;
   private static final float POPUP_HEIGHT = 74.0F;
   private static final float POPUP_RADIUS = 12.0F;
   private static final float POPUP_DRAG_HEIGHT = 32.0F;
   private static final float POPUP_HEAD_SIZE = 28.0F;
   private static final float POPUP_FIELD_HEIGHT = 16.0F;
   private static final float POPUP_BUTTON_SIZE = 18.0F;
   private static final String TITLE = "Friends";
   private static final String SEARCH_HINT = "Search";
   private static final String ADD_TITLE = "Add friend";
   private static final String NAME_HINT = "Player name";
   private static final String EMPTY_TITLE = "No players found";
   private static final String EMPTY_HINT = "Try search or add one manually.";
   private static final String ELLIPSIS = "...";
   private final CategoryPanelScreen screen;
   private final List<FriendActionButton> actionButtons = new ArrayList<>();
   private float x;
   private float y;
   private float scroll;
   private float maxScroll;
   private boolean positionInitialized;
   private boolean dragging;
   private float dragOffsetX;
   private float dragOffsetY;
   private boolean searchFocused;
   private String searchQuery = "";
   private int searchCursor = 0;
   private boolean addFriendPopupOpen;
   private boolean popupPositionInitialized;
   private float popupX;
   private float popupY;
   private boolean popupDragging;
   private float popupDragOffsetX;
   private float popupDragOffsetY;
   private boolean addFriendFieldFocused;
   private String addFriendName = "";
   private int addFriendCursor = 0;

   public FriendsPanel(CategoryPanelScreen screen) {
      this.screen = screen;
   }

   public void render(UiRenderer renderer, float viewportWidth, int mouseX, int mouseY, float opacity, TextureView backdrop, float baselineY) {
      this.initializePosition(viewportWidth, baselineY);
      this.initializePopupPosition();
      int contentMouseX = mouseX;
      int contentMouseY = mouseY;
      if (this.addFriendPopupOpen && ColorTheme.contains(this.popupX, this.popupY, 202.0F, 74.0F, mouseX, mouseY)) {
         contentMouseX = Integer.MIN_VALUE;
         contentMouseY = Integer.MIN_VALUE;
      }

      this.drawBackground(renderer, backdrop, opacity);
      this.drawHeader(renderer, contentMouseX, contentMouseY, opacity);
      this.drawRows(renderer, contentMouseX, contentMouseY, opacity);
      this.drawScrollbar(renderer, opacity);
      if (this.addFriendPopupOpen) {
         this.drawAddFriendPopup(renderer, backdrop, mouseX, mouseY, opacity);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double vertical) {
      if (this.addFriendPopupOpen && ColorTheme.contains(this.popupX, this.popupY, 202.0F, 74.0F, (float)mouseX, (float)mouseY)) {
         return true;
      } else if (!ColorTheme.contains(this.x, this.y, 238.0F, 250.0F, (float)mouseX, (float)mouseY)) {
         return false;
      } else if (vertical != 0.0 && !(this.maxScroll <= 0.0F)) {
         this.scroll = Math.clamp(this.scroll - (float)vertical * this.scrollSpeed(), 0.0F, this.maxScroll);
         return true;
      } else {
         return true;
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         float pointerX = (float)mouseX;
         float pointerY = (float)mouseY;
         if (this.addFriendPopupOpen && this.clickPopup(pointerX, pointerY)) {
            return true;
         } else if (this.clickAddButton(pointerX, pointerY)) {
            return true;
         } else if (this.clickSearch(pointerX, pointerY)) {
            return true;
         } else {
            for (FriendActionButton action : this.actionButtons) {
               if (ColorTheme.contains(action.x, action.y, action.width, action.height, pointerX, pointerY)) {
                  this.toggleFriend(action.playerName);
                  return true;
               }
            }

            if (ColorTheme.contains(this.x, this.y, 238.0F, 24.0F, pointerX, pointerY)) {
               this.dragging = true;
               this.dragOffsetX = this.x - pointerX;
               this.dragOffsetY = this.y - pointerY;
               this.searchFocused = false;
               this.addFriendFieldFocused = false;
               return true;
            } else if (ColorTheme.contains(this.x, this.y, 238.0F, 250.0F, pointerX, pointerY)) {
               this.searchFocused = false;
               return true;
            } else {
               return false;
            }
         }
      }
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, int viewportWidth, int viewportHeight) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else if (this.popupDragging) {
         this.popupX = PanelGeometry.clampPosition((float)mouseX + this.popupDragOffsetX, 202.0F, viewportWidth);
         this.popupY = PanelGeometry.clampPosition((float)mouseY + this.popupDragOffsetY, 74.0F, viewportHeight);
         return true;
      } else if (this.dragging) {
         this.x = PanelGeometry.clampPosition((float)mouseX + this.dragOffsetX, 238.0F, viewportWidth);
         this.y = PanelGeometry.clampPosition((float)mouseY + this.dragOffsetY, 250.0F, viewportHeight);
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
      char character = (char)input.codepoint();
      if (Character.isISOControl(character)) {
         return false;
      } else if (this.addFriendPopupOpen && this.addFriendFieldFocused) {
         this.addFriendName = PanelTextEditing.insertCharacter(this.addFriendName, this.addFriendCursor, character);
         this.addFriendCursor = Math.min(this.addFriendName.length(), this.addFriendCursor + 1);
         return true;
      } else if (!this.searchFocused) {
         return false;
      } else {
         this.searchQuery = PanelTextEditing.insertCharacter(this.searchQuery, this.searchCursor, character);
         this.searchCursor = Math.min(this.searchQuery.length(), this.searchCursor + 1);
         return true;
      }
   }

   public boolean keyPressed(KeyInput input) {
      if (this.addFriendPopupOpen) {
         if (input.key() == InputKey.ESCAPE.code()) {
            this.addFriendPopupOpen = false;
            this.addFriendFieldFocused = false;
            return true;
         }

         if (this.addFriendFieldFocused && this.handleTextKey(input, true)) {
            return true;
         }
      }

      if (!this.searchFocused) {
         return false;
      } else if (input.key() == InputKey.ESCAPE.code()) {
         this.searchFocused = false;
         return true;
      } else {
         return this.handleTextKey(input, false);
      }
   }

   private void drawBackground(UiRenderer renderer, TextureView backdrop, float opacity) {
      if (backdrop != null) {
         renderer.drawBackdrop(backdrop, this.x, this.y, 238.0F, 250.0F, 14.0F, opacity);
      }

      renderer.drawRoundedRect(this.x, this.y, 238.0F, 250.0F, 14.0F, ColorTheme.multiplyAlpha(ColorTheme.PANEL_FOREGROUND.getRGB(), opacity));
   }

   private void drawHeader(UiRenderer renderer, int mouseX, int mouseY, float opacity) {
      if (FontAsset.INTER_SEMI_BOLD != null) {
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD, "Friends", this.x + 10.0F, this.y + 7.0F, 10.0F, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
      }

      float buttonX = this.addButtonX();
      float buttonY = this.addButtonY();
      boolean hovered = ColorTheme.contains(buttonX, buttonY, 18.0F, 18.0F, mouseX, mouseY);
      renderer.drawRoundedRect(
         buttonX, buttonY, 18.0F, 18.0F, 5.0F, ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      this.drawIcon(renderer, "\ue13d", buttonX, buttonY, 18.0F, 8.0F, opacity);
      float fieldX = this.searchX();
      float fieldY = this.searchY();
      float fieldWidth = this.searchWidth();
      boolean fieldHovered = ColorTheme.contains(fieldX, fieldY, fieldWidth, 16.0F, mouseX, mouseY);
      int fill = ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLOT_BACKGROUND, this.searchFocused ? 220 : (fieldHovered ? 190 : 160)), opacity);
      renderer.drawRoundedRect(fieldX, fieldY, fieldWidth, 16.0F, 6.0F, fill);
      if (FontAsset.INTER_SEMI_BOLD != null) {
         String label = this.searchQuery.isBlank() ? "Search" : this.searchQuery;
         int color = ColorTheme.multiplyAlpha(this.searchQuery.isBlank() ? ColorTheme.SECONDARY_TEXT : ColorTheme.SELECTED_OPTION_TEXT, opacity);
         renderer.drawText(FontAsset.INTER_SEMI_BOLD, this.ellipsize(label, fieldWidth - 12.0F, 6.0F), fieldX + 6.0F, fieldY + 4.0F, 6.0F, color);
         if (this.searchFocused && this.caretVisible()) {
            float caret = this.caretX(this.searchQuery, this.searchCursor, fieldX + 6.0F, fieldWidth - 12.0F, 6.0F);
            renderer.drawRoundedRect(caret, fieldY + 3.0F, 1.0F, 10.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.SLIDER_FILL, opacity));
         }
      }
   }

   private void drawRows(UiRenderer renderer, int mouseX, int mouseY, float opacity) {
      this.actionButtons.clear();
      List<FriendRow> rows = this.getRows();
      float listX = this.x + 10.0F;
      float listY = this.y + 24.0F + 10.0F;
      float listWidth = 208.0F;
      float listHeight = 206.0F;
      float contentHeight = rows.isEmpty() ? 0.0F : rows.size() * 18.0F + Math.max(0, rows.size() - 1) * 4.0F;
      this.maxScroll = Math.max(0.0F, contentHeight - listHeight);
      this.scroll = Math.clamp(this.scroll, 0.0F, this.maxScroll);
      renderer.pushScissor(listX, listY, listWidth, listHeight);
      if (rows.isEmpty()) {
         this.drawEmptyRows(renderer, listX, listY, opacity);
         renderer.popScissor();
      } else {
         for (int index = 0; index < rows.size(); index++) {
            FriendRow row = rows.get(index);
            float rowY = listY + index * 22.0F - this.scroll;
            if (!(rowY + 18.0F < listY) && !(rowY > listY + listHeight)) {
               this.drawRow(renderer, listX, rowY, listWidth, row, mouseX, mouseY, opacity);
            }
         }

         renderer.popScissor();
      }
   }

   private void drawRow(UiRenderer renderer, float rowX, float rowY, float width, FriendRow row, int mouseX, int mouseY, float opacity) {
      boolean hovered = ColorTheme.contains(rowX, rowY, width, 18.0F, mouseX, mouseY);
      renderer.drawRoundedRect(
         rowX, rowY, width, 18.0F, 5.0F, ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      float headX = rowX + 4.0F;
      float headY = rowY + 3.0F;
      renderer.drawRoundedRect(headX, headY, 12.0F, 12.0F, 4.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_HOVER.getRGB(), opacity));
      TextureView head = row.playerEntry == null ? null : TextureResources.playerHead(row.playerEntry);
      if (head != null) {
         renderer.drawImage(head, headX, headY, 12.0F, 12.0F, 4.0F, opacity);
      } else {
         this.drawIcon(renderer, "\ue19f", headX, headY, 12.0F, 6.0F, opacity);
      }

      float buttonX = rowX + width - 4.0F - 14.0F;
      float buttonY = rowY + 2.0F;
      boolean buttonHovered = ColorTheme.contains(buttonX, buttonY, 14.0F, 14.0F, mouseX, mouseY);
      renderer.drawRoundedRect(
         buttonX, buttonY, 14.0F, 14.0F, 4.0F, ColorTheme.multiplyAlpha((buttonHovered ? ColorTheme.ROW_HOVER : ColorTheme.REGISTRY_SURFACE).getRGB(), opacity)
      );
      this.drawIcon(renderer, row.friend ? "\ue11c" : "\ue13d", buttonX, buttonY, 14.0F, 8.0F, opacity);
      if (FontAsset.INTER_SEMI_BOLD != null) {
         float textX = headX + 12.0F + 5.0F;
         float textWidth = buttonX - textX - 5.0F;
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.ellipsize(row.playerName, textWidth, 7.0F),
            textX,
            rowY + 5.0F,
            7.0F,
            ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
      }

      this.actionButtons.add(new FriendActionButton(row.playerName, buttonX, buttonY, 14.0F, 14.0F));
   }

   private void drawScrollbar(UiRenderer renderer, float opacity) {
      if (!(this.maxScroll <= 0.0F)) {
         float barX = this.x + 238.0F - 10.0F - 4.0F;
         float barY = this.y + 24.0F + 10.0F;
         float height = 206.0F;
         renderer.drawRoundedRect(barX, barY, 4.0F, height, 2.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_BACKGROUND.getRGB(), opacity));
         float fraction = height / (height + this.maxScroll);
         float thumbHeight = Math.max(18.0F, height * fraction);
         float travel = height - thumbHeight;
         float offset = this.maxScroll <= 0.0F ? 0.0F : travel * (this.scroll / this.maxScroll);
         renderer.drawRoundedRect(barX, barY + offset, 4.0F, thumbHeight, 2.0F, ColorTheme.multiplyAlpha(ColorTheme.SLIDER_FILL.getRGB(), opacity));
      }
   }

   private void drawAddFriendPopup(UiRenderer renderer, TextureView backdrop, int mouseX, int mouseY, float opacity) {
      if (backdrop != null) {
         renderer.drawBackdrop(backdrop, this.popupX, this.popupY, 202.0F, 74.0F, 12.0F, opacity);
      }

      renderer.drawRoundedRect(this.popupX, this.popupY, 202.0F, 74.0F, 12.0F, ColorTheme.multiplyAlpha(ColorTheme.PANEL_FOREGROUND.getRGB(), opacity));
      float headX = this.popupX + 10.0F;
      float headY = this.popupY + 10.0F;
      renderer.drawRoundedRect(headX, headY, 28.0F, 28.0F, 8.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_HOVER.getRGB(), opacity));
      TextureView head = this.addFriendHead();
      if (head != null) {
         renderer.drawImage(head, headX, headY, 28.0F, 28.0F, 8.0F, opacity);
      } else {
         this.drawIcon(renderer, "\ue19f", headX, headY, 28.0F, 10.0F, opacity);
      }

      if (FontAsset.INTER_SEMI_BOLD != null) {
         String title = this.addFriendName.isBlank() ? "Add friend" : this.addFriendName;
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.ellipsize(title, 120.0F, 8.0F),
            this.popupX + 48.0F,
            this.popupY + 18.0F,
            8.0F,
            ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
      }

      float fieldX = this.popupFieldX();
      float fieldY = this.popupFieldY();
      float fieldWidth = this.popupFieldWidth();
      boolean hovered = ColorTheme.contains(fieldX, fieldY, fieldWidth, 16.0F, mouseX, mouseY);
      renderer.drawRoundedRect(
         fieldX,
         fieldY,
         fieldWidth,
         16.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.withAlpha(ColorTheme.SLOT_BACKGROUND, this.addFriendFieldFocused ? 220 : (hovered ? 190 : 160)), opacity)
      );
      if (FontAsset.INTER_SEMI_BOLD != null) {
         String label = this.addFriendName.isBlank() ? "Player name" : this.addFriendName;
         int color = ColorTheme.multiplyAlpha(this.addFriendName.isBlank() ? ColorTheme.SECONDARY_TEXT : ColorTheme.SELECTED_OPTION_TEXT, opacity);
         renderer.drawText(FontAsset.INTER_SEMI_BOLD, this.ellipsize(label, fieldWidth - 12.0F, 6.0F), fieldX + 6.0F, fieldY + 4.0F, 6.0F, color);
         if (this.addFriendFieldFocused && this.caretVisible()) {
            float caret = this.caretX(this.addFriendName, this.addFriendCursor, fieldX + 6.0F, fieldWidth - 12.0F, 6.0F);
            renderer.drawRoundedRect(caret, fieldY + 3.0F, 1.0F, 10.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.SLIDER_FILL, opacity));
         }
      }

      float buttonX = this.popupSubmitX();
      float buttonY = this.popupSubmitY();
      boolean submitHovered = ColorTheme.contains(buttonX, buttonY, 18.0F, 18.0F, mouseX, mouseY);
      renderer.drawRoundedRect(
         buttonX, buttonY, 18.0F, 18.0F, 6.0F, ColorTheme.multiplyAlpha((submitHovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      this.drawIcon(renderer, "\ue13d", buttonX, buttonY, 18.0F, 9.0F, opacity);
   }

   private void drawEmptyRows(UiRenderer renderer, float listX, float listY, float opacity) {
      this.maxScroll = 0.0F;
      this.scroll = 0.0F;
      if (FontAsset.INTER_SEMI_BOLD != null) {
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD, "No players found", listX, listY + 10.0F, 8.0F, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         );
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            "Try search or add one manually.",
            listX,
            listY + 22.0F,
            6.0F,
            ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
         );
      }
   }

   private boolean clickAddButton(float mouseX, float mouseY) {
      if (!ColorTheme.contains(this.addButtonX(), this.addButtonY(), 18.0F, 18.0F, mouseX, mouseY)) {
         return false;
      } else {
         this.addFriendPopupOpen = true;
         this.addFriendFieldFocused = true;
         this.addFriendCursor = this.addFriendName.length();
         this.initializePopupPosition();
         return true;
      }
   }

   private boolean clickSearch(float mouseX, float mouseY) {
      if (!ColorTheme.contains(this.searchX(), this.searchY(), this.searchWidth(), 16.0F, mouseX, mouseY)) {
         return false;
      } else {
         this.searchFocused = true;
         this.addFriendFieldFocused = false;
         this.searchCursor = this.cursorAt(this.searchQuery, mouseX, this.searchX() + 6.0F, 6.0F);
         return true;
      }
   }

   private boolean clickPopup(float mouseX, float mouseY) {
      if (!ColorTheme.contains(this.popupX, this.popupY, 202.0F, 74.0F, mouseX, mouseY)) {
         this.addFriendFieldFocused = false;
         return false;
      } else if (ColorTheme.contains(this.popupSubmitX(), this.popupSubmitY(), 18.0F, 18.0F, mouseX, mouseY)) {
         this.submitFriend();
         return true;
      } else if (ColorTheme.contains(this.popupFieldX(), this.popupFieldY(), this.popupFieldWidth(), 16.0F, mouseX, mouseY)) {
         this.addFriendFieldFocused = true;
         this.addFriendCursor = this.cursorAt(this.addFriendName, mouseX, this.popupFieldX() + 6.0F, 6.0F);
         return true;
      } else if (ColorTheme.contains(this.popupX, this.popupY, 202.0F, 32.0F, mouseX, mouseY)) {
         this.popupDragging = true;
         this.popupDragOffsetX = this.popupX - mouseX;
         this.popupDragOffsetY = this.popupY - mouseY;
         this.addFriendFieldFocused = false;
         return true;
      } else {
         this.addFriendFieldFocused = false;
         return true;
      }
   }

   private boolean handleTextKey(KeyInput input, boolean addFriendField) {
      String text = addFriendField ? this.addFriendName : this.searchQuery;
      int cursor = addFriendField ? this.addFriendCursor : this.searchCursor;
      switch (InputKey.fromCode(input.key())) {
         case BACKSPACE:
            if ((input.modifiers() & 2) != 0) {
               int start = this.previousWordStart(text, cursor);
               text = text.substring(0, start) + text.substring(cursor);
               cursor = start;
            } else if (cursor > 0 && !text.isEmpty()) {
               text = text.substring(0, cursor - 1) + text.substring(cursor);
               cursor--;
            }

            this.updateTextField(addFriendField, text, cursor);
            return true;
         case DELETE:
            if (cursor < text.length()) {
               text = text.substring(0, cursor) + text.substring(cursor + 1);
            }

            this.updateTextField(addFriendField, text, cursor);
            return true;
         case LEFT:
            this.updateTextField(addFriendField, text, Math.max(0, cursor - 1));
            return true;
         case RIGHT:
            this.updateTextField(addFriendField, text, Math.min(text.length(), cursor + 1));
            return true;
         case HOME:
            this.updateTextField(addFriendField, text, 0);
            return true;
         case END:
            this.updateTextField(addFriendField, text, text.length());
            return true;
         case ENTER:
         case KEYPAD_ENTER:
            if (addFriendField) {
               this.submitFriend();
               return true;
            }

            return false;
         default:
            return false;
      }
   }

   private void updateTextField(boolean addFriendField, String text, int cursor) {
      int boundedCursor = Math.clamp((long)cursor, 0, text.length());
      if (addFriendField) {
         this.addFriendName = text;
         this.addFriendCursor = boundedCursor;
      } else {
         this.searchQuery = text;
         this.searchCursor = boundedCursor;
      }
   }

   private void submitFriend() {
      String name = this.addFriendName.trim();
      if (!name.isEmpty() && KothCombatClient.friendManager != null) {
         KothCombatClient.friendManager.add(name);
         this.addFriendName = "";
         this.addFriendCursor = 0;
         this.addFriendPopupOpen = false;
         this.addFriendFieldFocused = false;
      }
   }

   private void toggleFriend(String name) {
      if (KothCombatClient.friendManager != null) {
         if (KothCombatClient.friendManager.contains(name)) {
            KothCombatClient.friendManager.remove(name);
         } else {
            KothCombatClient.friendManager.add(name);
         }
      }
   }

   private List<FriendRow> getRows() {
      LinkedHashMap<String, FriendRow> rows = new LinkedHashMap<>();
      if (MinecraftClient.getInstance().getNetworkHandler() != null) {
         for (PlayerListEntry entry : MinecraftClient.getInstance().getNetworkHandler().getPlayerList()) {
            String name = entry.getProfile().name();
            if (name != null
               && !name.isBlank()
               && (MinecraftClient.getInstance().player == null || !name.equalsIgnoreCase(MinecraftClient.getInstance().player.getName().getString()))) {
               rows.put(this.normalizedPlayerName(name), new FriendRow(name, entry, EntityInteractions.isFriend(name)));
            }
         }
      }

      if (KothCombatClient.friendManager != null) {
         for (String name : KothCombatClient.friendManager.names()) {
            String normalized = this.normalizedPlayerName(name);
            if (normalized != null) {
               FriendRow existing = rows.get(normalized);
               if (existing != null) {
                  existing.friend = true;
               } else {
                  rows.put(normalized, new FriendRow(name, this.findPlayerEntry(name), true));
               }
            }
         }
      }

      ArrayList<FriendRow> result = new ArrayList<>(rows.values());
      result.removeIf(row -> !this.matchesSearch(row.playerName));
      result.sort(Comparator.<FriendRow, Boolean>comparing(row -> !row.friend).thenComparing(row -> row.playerName, String.CASE_INSENSITIVE_ORDER));
      return result;
   }

   private PlayerListEntry findPlayerEntry(String name) {
      return MinecraftClient.getInstance().getNetworkHandler() == null ? null : MinecraftClient.getInstance().getNetworkHandler().getPlayerListEntry(name);
   }

   private TextureView addFriendHead() {
      if (this.addFriendName.isBlank()) {
         return null;
      } else {
         PlayerListEntry entry = this.findPlayerEntry(this.addFriendName.trim());
         return entry == null ? null : TextureResources.playerHead(entry);
      }
   }

   private boolean matchesSearch(String name) {
      String query = this.searchQuery.trim();
      return query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
   }

   private float scrollSpeed() {
      ClickGui Module = this.screen.ClickGui;
      return Module == null ? ColorTheme.SCROLL_SPEED : Module.getScrollSpeed();
   }

   private void initializePosition(float viewportWidth, float baselineY) {
      if (!this.positionInitialized) {
         this.x = (viewportWidth - 238.0F) / 2.0F;
         this.y = baselineY + 8.0F;
         this.positionInitialized = true;
      }
   }

   private void initializePopupPosition() {
      if (!this.popupPositionInitialized) {
         this.popupX = this.x + 238.0F + 12.0F;
         this.popupY = this.y + 18.0F;
         this.popupPositionInitialized = true;
      }
   }

   private float searchX() {
      return this.x + 238.0F - 10.0F - 18.0F - 6.0F - this.searchWidth();
   }

   private float searchY() {
      return this.y + 4.0F;
   }

   private float searchWidth() {
      return 88.0F;
   }

   private float addButtonX() {
      return this.x + 238.0F - 10.0F - 18.0F;
   }

   private float addButtonY() {
      return this.y + 3.0F;
   }

   private float popupFieldX() {
      return this.popupX + 10.0F;
   }

   private float popupFieldY() {
      return this.popupY + 74.0F - 16.0F - 10.0F;
   }

   private float popupFieldWidth() {
      return 156.0F;
   }

   private float popupSubmitX() {
      return this.popupFieldX() + this.popupFieldWidth() + 8.0F;
   }

   private float popupSubmitY() {
      return this.popupFieldY() - 1.0F;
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

   private int cursorAt(String text, float mouseX, float textX, float size) {
      if (FontAsset.INTER_SEMI_BOLD == null) {
         return text.length();
      } else {
         float offset = mouseX - textX;
         if (offset <= 0.0F) {
            return 0;
         } else {
            for (int index = 0; index <= text.length(); index++) {
               float width = FontAsset.INTER_SEMI_BOLD.measureText(text.substring(0, index), size);
               if (offset <= width) {
                  return index;
               }
            }

            return text.length();
         }
      }
   }

   private float caretX(String text, int cursor, float textX, float width, float size) {
      if (FontAsset.INTER_SEMI_BOLD == null) {
         return textX;
      } else {
         int bounded = Math.clamp((long)cursor, 0, text.length());
         float caret = textX + FontAsset.INTER_SEMI_BOLD.measureText(text.substring(0, bounded), size);
         return Math.min(caret, textX + width);
      }
   }

   private boolean caretVisible() {
      return System.currentTimeMillis() / 500L % 2L == 0L;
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

   private void drawIcon(UiRenderer renderer, String glyph, float iconX, float iconY, float extent, float size, float opacity) {
      if (FontAsset.LUCIDE != null) {
         float width = FontAsset.LUCIDE.measureText(glyph, size);
         float textX = iconX + (extent - width) / 2.0F;
         float textY = iconY + extent / 2.0F - size / 2.0F;
         renderer.drawText(FontAsset.LUCIDE, glyph, textX, textY, size, ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity));
      }
   }

   private String normalizedPlayerName(String name) {
      if (name == null) {
         return null;
      } else {
         String trimmed = name.trim();
         return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT);
      }
   }
}
