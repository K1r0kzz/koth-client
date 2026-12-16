package dev.koth.combatengine.client.gui;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.runtime.ScriptLoadedEvent;
import dev.koth.combatengine.client.event.runtime.ScriptUnloadedEvent;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.gui.panels.CategoryPanel;
import dev.koth.combatengine.client.gui.panels.ConfigsPanel;
import dev.koth.combatengine.client.gui.panels.FeatureCard;
import dev.koth.combatengine.client.gui.panels.FriendsPanel;
import dev.koth.combatengine.client.gui.panels.NavigationPage;
import dev.koth.combatengine.client.gui.panels.NavigationSidebar;
import dev.koth.combatengine.client.gui.panels.PanelGeometry;
import dev.koth.combatengine.client.gui.panels.SidebarPalette;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.internals.ClickGui;
import dev.koth.combatengine.client.platform.Platform;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.ui.GuiDimensions;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

public class CategoryPanelScreen extends ClientScreen implements MinecraftAccess {
   private final Tween visibility = new Tween(Easing.EASE_OUT_BACK, 50.0);
   private final NavigationSidebar navigation = new NavigationSidebar();
   private final ConfigsPanel configs = new ConfigsPanel(this);
   private final FriendsPanel friends = new FriendsPanel(this);
   private final List<CategoryPanel> panels = new ObjectArrayList();
   public int draggedPanelIndex = -1;
   public FeatureCard bindingCard = null;
   private boolean initialized = false;
   private boolean layoutLocked = false;
   private float dragOffsetX;
   private float dragOffsetY;
   private final float[] slotX = new float[ModuleCategory.values().length];
   private final float[] slotY = new float[ModuleCategory.values().length];
   private float scrollOffset = 0.0F;
   private float maximumScroll = 0.0F;
   private static final float PAGE_SCROLL_STEP = 100.0F;
   public ClickGui ClickGui;
   private static final String AUTOSAVE_PROFILE = "_autosave";

   public CategoryPanelScreen() {
      super(Text.literal(""));
   }

   protected void init() {
      super.init();
      if (!this.initialized) {
         this.ClickGui = (ClickGui)KothCombatClient.ModuleManager.findFeature(ClickGui.class);
         ModuleCategory[] categories = ModuleCategory.values();

         for (int index = 0; index < categories.length; index++) {
            this.panels.add(new CategoryPanel(this, categories[index], this.panelSlotX(index), ColorTheme.SCREEN_PADDING, index));
         }

         this.initialized = true;
      }

      this.visibility.start(0.0, 1.0);
      EventBus.register(this);
   }

   public float panelSlotX(int index) {
      return this.slotX[index];
   }

   public float panelSlotY(int index) {
      return this.slotY[index];
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      if (this.visibility.startValue() == 1.0 && this.visibility.isFinished()) {
         this.close();
      } else {
         int logicalX = (int)this.toUiX(mouseX);
         int logicalY = (int)this.toUiY(mouseY);
         this.layoutPanels();
         this.updateDraggedPanel(logicalX, logicalY);
         this.updatePanelPositions();
         this.renderPanels(logicalX, logicalY, (float)this.visibility.value());
      }
   }

   private void layoutPanels() {
      int columns = Math.max(1, (int)((GuiDimensions.width() - 24) / (ColorTheme.PANEL_WIDTH + ColorTheme.PANEL_SPACING)));
      float rowWidth = Math.min(this.panels.size(), columns) * ColorTheme.PANEL_WIDTH + (Math.min(this.panels.size(), columns) - 1) * ColorTheme.PANEL_SPACING;
      float rowStartX = (GuiDimensions.width() - rowWidth) / 2.0F;
      List<Float> rowHeights = new ArrayList<>();
      int column = 0;
      float rowHeight = 0.0F;

      for (CategoryPanel panel : this.panels) {
         rowHeight = Math.max(rowHeight, panel.getHeight());
         if (++column >= columns) {
            rowHeights.add(rowHeight);
            rowHeight = 0.0F;
            column = 0;
         }
      }

      if (column > 0) {
         rowHeights.add(rowHeight);
      }

      float x = rowStartX;
      float y = this.navigation.contentTop() - this.scrollOffset;
      int row = 0;
      column = 0;

      for (int index = 0; index < this.panels.size(); index++) {
         this.slotX[index] = x;
         this.slotY[index] = y;
         if (++column >= columns) {
            column = 0;
            x = rowStartX;
            y += rowHeights.get(row) + ColorTheme.PANEL_SPACING;
            row++;
         } else {
            x += ColorTheme.PANEL_WIDTH + ColorTheme.PANEL_SPACING;
         }
      }

      float contentHeight = this.navigation.contentTop();

      for (Float height : rowHeights) {
         contentHeight += height + ColorTheme.PANEL_SPACING;
      }

      contentHeight += 20.0F;
      this.maximumScroll = Math.max(0.0F, contentHeight - GuiDimensions.height());
      this.scrollOffset = Math.max(0.0F, Math.min(this.scrollOffset, this.maximumScroll));
   }

   private void updatePanelPositions() {
      for (int index = 0; index < this.panels.size(); index++) {
         if (this.draggedPanelIndex != index) {
            CategoryPanel panel = this.panels.get(index);
            float x = this.panelSlotX(index);
            float y = this.panelSlotY(index);
            if (x != panel.getX() || y != panel.getY()) {
               panel.getPositionTween().scrollTo(x, y);
            }
         }
      }
   }

   public void removed() {
      super.removed();
      EventBus.unregister(this);
      ScreenManager.focusedSetting = null;
      HintRenderer.reset();
      if (KothCombatClient.ModuleConfig != null) {
         KothCombatClient.ModuleConfig.saveAsync("_autosave");
      }
   }

   @Subscribe
   private void onScriptLoad(ScriptLoadedEvent event) {
      this.panels
         .stream()
         .filter(panel -> panel.getCategory() == event.getFeature().getCategory())
         .findFirst()
         .ifPresent(panel -> panel.addFeature(event.getFeature()));
   }

   @Subscribe
   private void onScriptUnload(ScriptUnloadedEvent event) {
      this.panels
         .stream()
         .filter(panel -> panel.getCategory() == event.getFeature().getCategory())
         .findFirst()
         .ifPresent(panel -> panel.removeFeature(event.getFeature()));
   }

   private void renderPanels(int mouseX, int mouseY, float opacity) {
      ((Platform.RenderLoop)CLIENT.gameRenderer).renderGuiWithoutFog();
      UiRenderer renderer = KothCombatClient.uiRenderer;
      if (renderer == null) {
         MinecraftRenderState.setScreen(null);
      } else {
         TextureView backdrop = renderer.backdropTexture;
         if (this.navigation.isSelected(NavigationPage.FEATURES)) {
            for (CategoryPanel panel : this.panels) {
               panel.render(renderer, mouseX, mouseY, opacity, backdrop);
            }
         }

         if (this.navigation.isSelected(NavigationPage.CONFIGS)) {
            this.configs.render(renderer, GuiDimensions.width(), mouseX, mouseY, opacity, backdrop, this.navigation.contentTop());
         }

         if (this.navigation.isSelected(NavigationPage.FRIENDS)) {
            this.friends.render(renderer, GuiDimensions.width(), mouseX, mouseY, opacity, backdrop, this.navigation.contentTop());
         }

         this.navigation.renderPage(renderer, GuiDimensions.width(), GuiDimensions.height(), mouseX, mouseY, opacity);
         this.navigation.render(renderer, GuiDimensions.width(), mouseX, mouseY, sidebarPalette(), opacity, backdrop);
         HintRenderer.render(renderer, GuiDimensions.width(), GuiDimensions.height(), backdrop);
      }
   }

   private void updateDraggedPanel(float mouseX, float mouseY) {
      if (this.layoutLocked) {
         this.draggedPanelIndex = -1;
      } else if (this.draggedPanelIndex != -1) {
         CategoryPanel dragged = this.panels.get(this.draggedPanelIndex);
         dragged.setX(mouseX + this.dragOffsetX);
         dragged.setY(mouseY + this.dragOffsetY);
         float centerX = mouseX + this.dragOffsetX + ColorTheme.PANEL_WIDTH / 2.0F;
         float centerY = mouseY + this.dragOffsetY + dragged.getHeight() / 2.0F;
         this.swapWithCloserSlot(this.draggedPanelIndex - 1, centerX, centerY, dragged);
         this.swapWithCloserSlot(this.draggedPanelIndex + 1, centerX, centerY, dragged);
      }
   }

   private void swapWithCloserSlot(int index, float centerX, float centerY, CategoryPanel dragged) {
      if (index >= 0 && index < this.panels.size()) {
         float currentDistance = PanelGeometry.squaredDistance(
            centerX, centerY, this.slotX[this.draggedPanelIndex] + ColorTheme.PANEL_WIDTH / 2.0F, this.slotY[this.draggedPanelIndex]
         );
         float otherDistance = PanelGeometry.squaredDistance(centerX, centerY, this.slotX[index] + ColorTheme.PANEL_WIDTH / 2.0F, this.slotY[index]);
         if (otherDistance < currentDistance) {
            CategoryPanel other = this.panels.get(index);
            other.animatePosition(this.panelSlotX(this.draggedPanelIndex), this.panelSlotY(this.draggedPanelIndex));
            other.setIndex(this.draggedPanelIndex);
            dragged.setIndex(index);
            Collections.swap(this.panels, this.draggedPanelIndex, index);
            this.draggedPanelIndex = index;
         }
      }
   }

   public boolean keyPressed(KeyInput input) {
      if (this.navigation.isSelected(NavigationPage.CONFIGS) && this.configs.keyPressed(input)) {
         return true;
      } else if (this.navigation.isSelected(NavigationPage.FRIENDS) && this.friends.keyPressed(input)) {
         return true;
      } else {
         for (CategoryPanel panel : this.panels) {
            if (panel.keyPressed(input.key(), input.scancode(), input.modifiers())) {
               return true;
            }
         }

         if (input.key() == InputKey.ESCAPE.code()) {
            if (this.bindingCard != null) {
               if (!(this.bindingCard.getFeature() instanceof ClickGui)) {
                  this.bindingCard.getFeature().setKey(InputKey.NONE);
               }

               this.bindingCard = null;
               return true;
            } else if (this.layoutLocked) {
               this.layoutLocked = false;
               return true;
            } else {
               this.visibility.start(1.0, 0.0);
               if (this.draggedPanelIndex != -1) {
                  this.panels.get(this.draggedPanelIndex).animatePosition(this.panelSlotX(this.draggedPanelIndex), this.panelSlotY(this.draggedPanelIndex));
                  this.draggedPanelIndex = -1;
               }

               return true;
            }
         } else if (this.bindingCard != null) {
            this.bindingCard.getFeature().setKey(InputKey.fromCode(input.key()));
            this.bindingCard = null;
            return true;
         } else {
            return super.keyPressed(input);
         }
      }
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      float mouseX = this.toUiX((float)click.x());
      float mouseY = this.toUiY((float)click.y());
      if (this.bindingCard != null) {
         this.bindingCard.getFeature().setKey(InputKey.fromMouseCode(click.button()));
         this.bindingCard = null;
         return true;
      } else if (this.navigation.mouseClicked(mouseX, mouseY, click.button())) {
         return true;
      } else if (this.navigation.isSelected(NavigationPage.CONFIGS)) {
         return this.configs.mouseClicked(mouseX, mouseY, click.button()) || super.mouseClicked(click, doubled);
      } else if (!this.navigation.isSelected(NavigationPage.FRIENDS)) {
         if (!this.navigation.isSelected(NavigationPage.FEATURES)) {
            return super.mouseClicked(click, doubled);
         } else {
            for (int index = this.panels.size() - 1; index >= 0; index--) {
               CategoryPanel panel = this.panels.get(index);
               if (ColorTheme.contains(panel.getX(), panel.getY(), panel.getWidth(), panel.getHeight(), mouseX, mouseY)) {
                  if (panel.isLockHovered(mouseX, mouseY)) {
                     if (InputKey.MOUSE_LEFT.matches(click.button())) {
                        this.toggleLayoutLock();
                     }

                     return true;
                  }

                  if (!(mouseY <= panel.getY() + ColorTheme.PANEL_HEADER_HEIGHT)) {
                     return panel.mouseClicked(new Click(mouseX, mouseY, click.buttonInfo()));
                  }

                  if (InputKey.MOUSE_LEFT.matches(click.button())) {
                     if (this.layoutLocked) {
                        return true;
                     }

                     this.dragOffsetX = panel.getX() - mouseX;
                     this.dragOffsetY = panel.getY() - mouseY;
                     this.draggedPanelIndex = index;
                     return true;
                  }

                  if (InputKey.MOUSE_RIGHT.matches(click.button())) {
                     panel.expanded = !panel.expanded;
                     panel.updateExpansion();
                     return true;
                  }
               }
            }

            return super.mouseClicked(click, doubled);
         }
      } else {
         return this.friends.mouseClicked(mouseX, mouseY, click.button()) || super.mouseClicked(click, doubled);
      }
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      float mouseX = this.toUiX((float)click.x());
      float mouseY = this.toUiY((float)click.y());
      if (this.navigation.mouseDragged(mouseX, mouseY, click.button(), this.width, this.height)) {
         return true;
      } else if (this.navigation.isSelected(NavigationPage.CONFIGS) && this.configs.mouseDragged(mouseX, mouseY, click.button(), this.width, this.height)) {
         return true;
      } else {
         return this.navigation.isSelected(NavigationPage.FRIENDS) && this.friends.mouseDragged(mouseX, mouseY, click.button(), this.width, this.height)
            ? true
            : super.mouseDragged(click, offsetX, offsetY);
      }
   }

   public boolean mouseReleased(Click click) {
      float mouseX = this.toUiX((float)click.x());
      float mouseY = this.toUiY((float)click.y());
      if (this.navigation.mouseReleased(click.button())) {
         return true;
      } else if (this.navigation.isSelected(NavigationPage.CONFIGS) && this.configs.mouseReleased(click.button())) {
         return true;
      } else if (this.navigation.isSelected(NavigationPage.FRIENDS) && this.friends.mouseReleased(click.button())) {
         return true;
      } else {
         if (this.navigation.isSelected(NavigationPage.FEATURES)) {
            if (this.draggedPanelIndex != -1) {
               this.panels.get(this.draggedPanelIndex).animatePosition(this.panelSlotX(this.draggedPanelIndex), this.panelSlotY(this.draggedPanelIndex));
               this.draggedPanelIndex = -1;
            }

            for (CategoryPanel panel : this.panels) {
               panel.mouseReleased(mouseX, mouseY, click.button());
            }
         }

         return super.mouseReleased(click);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      float logicalX = this.toUiX((float)mouseX);
      float logicalY = this.toUiY((float)mouseY);
      if (this.navigation.isSelected(NavigationPage.CONFIGS) && this.configs.mouseScrolled(logicalX, logicalY, verticalAmount)) {
         return true;
      } else if (this.navigation.isSelected(NavigationPage.FRIENDS) && this.friends.mouseScrolled(logicalX, logicalY, verticalAmount)) {
         return true;
      } else {
         if (this.navigation.isSelected(NavigationPage.FEATURES)) {
            for (CategoryPanel panel : this.panels) {
               if (panel.expanded
                  && ColorTheme.contains(panel.getX(), panel.getY(), panel.getWidth(), panel.getHeight(), logicalX, logicalY)
                  && panel.mouseScrolled(logicalX, logicalY, verticalAmount)) {
                  return true;
               }
            }

            if (verticalAmount != 0.0 && this.maximumScroll > 0.0F) {
               this.scrollOffset = Math.max(0.0F, Math.min(this.maximumScroll, this.scrollOffset - (float)verticalAmount * 100.0F));
               return true;
            }
         }

         return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
      }
   }

   public boolean charTyped(CharInput input) {
      if (this.navigation.isSelected(NavigationPage.CONFIGS) && this.configs.charTyped(input)) {
         return true;
      } else if (this.navigation.isSelected(NavigationPage.FRIENDS) && this.friends.charTyped(input)) {
         return true;
      } else if (ScreenManager.focusedSetting == null) {
         return super.charTyped(input);
      } else {
         for (CategoryPanel panel : this.panels) {
            panel.charTyped((char)input.codepoint(), input.modifiers());
         }

         return true;
      }
   }

   private static SidebarPalette sidebarPalette() {
      return new SidebarPalette(
         ColorTheme.TOGGLE_ON,
         ColorTheme.PANEL_FOREGROUND,
         ColorTheme.ROW_BACKGROUND,
         ColorTheme.ROW_HOVER,
         ColorTheme.PRIMARY_TEXT,
         ColorTheme.TAB_ACTIVE_TEXT
      );
   }

   public boolean shouldPause() {
      return false;
   }

   public boolean isLayoutLocked(CategoryPanel panel) {
      return this.layoutLocked;
   }

   private void toggleLayoutLock() {
      this.layoutLocked = !this.layoutLocked;
   }
}
