package dev.koth.combatengine.client.gui.panels;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gui.CategoryPanelScreen;
import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.ScrollTween;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.internals.ClickGui;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.ui.ColorTheme;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;

public class CategoryPanel implements MinecraftAccess {
   private static final float HEADER_ICON_SIZE = 8.0F;
   private static final float ICON_GAP = 4.0F;
   private final ModuleCategory moduleCategory;
   private final List<FeatureCard> cards = new ObjectArrayList();
   private float x;
   private float y;
   private final float width = ColorTheme.PANEL_WIDTH;
   private float height;
   private float scroll = 0.0F;
   private float scrollTarget = 0.0F;
   private float maxScroll = 0.0F;
   private static final float SCROLL_DURATION_MILLIS = 320.0F;
   private final Tween scrolling = new Tween(Easing.EASE_OUT_BACK, 320.0);
   public boolean expanded = true;
   private FeatureCard expandedCard = null;
   private int index;
   private final CategoryPanelScreen screen;
   private final ScrollTween position;
   private final Tween expansion = new Tween(Easing.EASE_OUT_CUBIC, 400.0);

   public CategoryPanel(CategoryPanelScreen screen, ModuleCategory moduleCategory, float x, float y, int index) {
      this.screen = screen;
      this.moduleCategory = moduleCategory;
      this.x = x;
      this.y = y;
      this.height = ColorTheme.PANEL_HEADER_HEIGHT;
      this.position = new ScrollTween(Easing.EASE_OUT_CUBIC, 500.0F);
      this.position.start(this.x, this.y, screen.panelSlotX(index), y);
      this.index = index;

      for (Module feature : KothCombatClient.ModuleManager.featuresInCategory(moduleCategory)) {
         this.cards.add(new FeatureCard(screen, feature));
      }

      this.updateExpansion();
   }

   public void addFeature(Module feature) {
      this.cards.add(new FeatureCard(this.screen, feature));
      this.updateExpansion();
   }

   public void removeFeature(Module feature) {
      this.cards.removeIf(card -> card.getFeature() == feature);
      this.updateExpansion();
   }

   public void animatePosition(float x, float y) {
      this.position.start(this.x, this.y, x, y);
   }

   public void render(UiRenderer renderer, int mouseX, int mouseY, float opacity, TextureView backdrop) {
      if (!this.position.isFinished() && this.screen.draggedPanelIndex != this.index) {
         this.x = this.position.x();
         this.y = this.position.y();
      }

      this.updateExpansion();
      this.height = (float)this.expansion.value();
      int background = ColorTheme.multiplyAlpha(ColorTheme.PANEL_FOREGROUND.getRGB(), opacity);
      if (backdrop != null) {
         renderer.drawBackdrop(backdrop, this.x, this.y, this.width, this.height, ColorTheme.CATEGORY_BODY_RADIUS, opacity);
      }

      renderer.drawRoundedRect(this.x, this.y, this.width, this.height, ColorTheme.CATEGORY_BODY_RADIUS, background);
      int foreground = ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         this.moduleCategory.name,
         this.x + ColorTheme.CONTENT_PADDING,
         this.y + ColorTheme.PANEL_HEADER_HEIGHT / 2.0F - 5.0F,
         8.0F,
         foreground
      );
      float right = this.x + ColorTheme.PANEL_WIDTH - ColorTheme.CONTENT_PADDING;
      if (!this.moduleCategory.icon.isEmpty() && FontAsset.LUCIDE != null) {
         float glyphWidth = FontAsset.LUCIDE.measureText(this.moduleCategory.icon, 8.0F);
         float glyphX = right - glyphWidth;
         renderer.drawText(FontAsset.LUCIDE, this.moduleCategory.icon, glyphX, this.y + ColorTheme.PANEL_HEADER_HEIGHT / 2.0F - 4.0F, 8.0F, foreground);
         right = glyphX - 4.0F;
      }

      if (this.showLock(mouseX, mouseY) && FontAsset.LUCIDE != null) {
         float glyphWidth = FontAsset.LUCIDE.measureText("\ue1f9", 8.0F);
         int lockColor = this.screen.isLayoutLocked(this)
            ? ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
            : ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity);
         renderer.drawText(FontAsset.LUCIDE, "\ue1f9", right - glyphWidth, this.y + ColorTheme.PANEL_HEADER_HEIGHT / 2.0F - 4.0F, 8.0F, lockColor);
      }

      if (!(this.height - ColorTheme.PANEL_HEADER_HEIGHT - 4.0F <= 0.0F)) {
         renderer.pushScissor(this.x, this.y + ColorTheme.PANEL_HEADER_HEIGHT, ColorTheme.PANEL_WIDTH, this.height - ColorTheme.PANEL_HEADER_HEIGHT);
         this.renderCards(renderer, this.x, this.y, mouseX, mouseY, opacity);
         renderer.popScissor();
      }
   }

   private void renderCards(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      List<FeatureCard> visibleCards = this.visibleCards();
      float contentHeight = 0.0F;

      for (FeatureCard card : visibleCards) {
         card.layout(x, 0.0F);
         contentHeight += this.cardHeight(card) + ColorTheme.CATEGORY_ROW_GAP;
      }

      this.maxScroll = Math.max(0.0F, contentHeight - (this.height - ColorTheme.PANEL_HEADER_HEIGHT - 4.0F));
      this.scroll = (float)this.scrolling.value();
      if (this.scroll > this.maxScroll) {
         this.scroll = this.maxScroll;
         this.scrollTarget = this.maxScroll;
         this.scrolling.start(this.maxScroll, this.maxScroll);
      }

      float cardY = y + ColorTheme.PANEL_HEADER_HEIGHT + 2.0F - this.scroll;
      boolean locked = this.screen.isLayoutLocked(this);

      for (FeatureCard card : visibleCards) {
         card.layout(x, cardY);
         float cardHeight = this.cardHeight(card);
         if (cardY + cardHeight >= y + ColorTheme.PANEL_HEADER_HEIGHT && cardY <= y + this.height) {
            card.render(renderer, mouseX, mouseY, opacity, locked);
         }

         cardY += cardHeight + ColorTheme.CATEGORY_ROW_GAP;
      }
   }

   public void updateExpansion() {
      float target = ColorTheme.PANEL_HEADER_HEIGHT;
      if (this.expanded) {
         target += 2.0F;

         for (FeatureCard card : this.visibleCards()) {
            target += this.cardHeight(card) + ColorTheme.CATEGORY_ROW_GAP;
            if (target >= ColorTheme.MAX_PANEL_HEIGHT) {
               target = ColorTheme.MAX_PANEL_HEIGHT;
               break;
            }
         }
      }

      this.expansion.setTarget(target);
   }

   public boolean mouseClicked(Click click) {
      if (!this.expanded) {
         return false;
      } else {
         boolean locked = this.screen.isLayoutLocked(this);

         for (FeatureCard card : this.visibleCards()) {
            float cardHeight = this.cardHeight(card);
            if (ColorTheme.contains(card.getX(), card.getY(), card.getWidth(), cardHeight, (float)click.x(), (float)click.y())) {
               if (locked) {
                  return this.clickVisibility(card, click);
               }

               if (click.y() <= card.getY() + ColorTheme.FEATURE_ROW_HEIGHT) {
                  return this.clickHeader(card, click);
               }

               return card.mouseClicked(click);
            }
         }

         return false;
      }
   }

   private boolean clickVisibility(FeatureCard card, Click click) {
      if (!InputKey.MOUSE_LEFT.matches(click.button())) {
         return true;
      } else {
         boolean visible = !card.getFeature().isVisible();
         card.getFeature().setVisible(visible);
         if (!visible && this.expandedCard == card) {
            this.expandedCard.expanded = false;
            this.expandedCard = null;
         }

         this.updateExpansion();
         return true;
      }
   }

   private boolean clickHeader(FeatureCard card, Click click) {
      if (InputKey.MOUSE_LEFT.matches(click.button())) {
         Module feature = card.getFeature();
         if (feature.getKey() != InputKey.NONE && InputKey.LEFT_SHIFT.isPressed()) {
            feature.setHoldMode(!feature.isHoldMode());
            return true;
         } else if (card.isKeyHovered((float)click.x())) {
            this.screen.bindingCard = card;
            return true;
         } else {
            feature.toggle();
            return true;
         }
      } else if (InputKey.MOUSE_RIGHT.matches(click.button()) && !card.getFeature().settings.isEmpty()) {
         boolean open = !card.expanded;
         if (open && this.expandedCard != null && this.expandedCard != card) {
            this.expandedCard.expanded = false;
         }

         card.expanded = open;
         this.expandedCard = open ? card : null;
         this.updateExpansion();
         return true;
      } else if (InputKey.MOUSE_MIDDLE.matches(click.button())) {
         this.screen.bindingCard = card;
         return true;
      } else {
         return false;
      }
   }

   public void mouseReleased(double mouseX, double mouseY, int button) {
      this.cards.stream().anyMatch(card -> card.mouseReleased(mouseX, mouseY, button));
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double vertical) {
      if (!this.screen.isLayoutLocked(this)) {
         float cardY = this.y + ColorTheme.PANEL_HEADER_HEIGHT + 2.0F - this.scroll;

         for (FeatureCard card : this.visibleCards()) {
            float cardHeight = this.cardHeight(card);
            if (card.expanded && mouseY >= cardY && mouseY <= cardY + cardHeight && card.mouseScrolled(mouseX, mouseY, vertical)) {
               return true;
            }

            cardY += cardHeight + ColorTheme.CATEGORY_ROW_GAP;
         }
      }

      float speed;
      if (this.screen.ClickGui != null) {
         ClickGui present = this.screen.ClickGui;
         speed = ClickGui.scrollSpeed.getValue();
      } else {
         speed = ColorTheme.SCROLL_SPEED;
      }

      float from = (float)this.scrolling.value();
      float target = (float)Math.clamp(this.scrollTarget - vertical * speed, 0.0, (double)this.maxScroll);
      if (target == this.scrollTarget) {
         return false;
      } else {
         this.scrollTarget = target;
         this.scrolling.start(from, this.scrollTarget);
         return true;
      }
   }

   public void charTyped(char character, int modifiers) {
      this.cards.stream().anyMatch(card -> card.charTyped(character, modifiers));
   }

   public boolean keyPressed(int key, int scanCode, int modifiers) {
      return this.cards.stream().anyMatch(card -> card.keyPressed(key, scanCode, modifiers));
   }

   public boolean isLockHovered(double mouseX, double mouseY) {
      if (FontAsset.LUCIDE == null) {
         return false;
      } else if (!this.screen.isLayoutLocked(this)
         && !ColorTheme.contains(this.x, this.y, this.width, ColorTheme.PANEL_HEADER_HEIGHT, (float)mouseX, (float)mouseY)) {
         return false;
      } else {
         float categoryWidth = this.moduleCategory.icon.isEmpty() ? 0.0F : FontAsset.LUCIDE.measureText(this.moduleCategory.icon, 8.0F);
         float lockWidth = FontAsset.LUCIDE.measureText("\ue1f9", 8.0F);
         float gap = categoryWidth > 0.0F ? 4.0F : 0.0F;
         float lockX = this.x + ColorTheme.PANEL_WIDTH - ColorTheme.CONTENT_PADDING - categoryWidth - gap - lockWidth;
         float lockY = this.y + ColorTheme.PANEL_HEADER_HEIGHT / 2.0F - 4.0F;
         return ColorTheme.contains(lockX - 2.0F, lockY - 1.0F, lockWidth + 4.0F, 10.0F, (float)mouseX, (float)mouseY);
      }
   }

   private boolean showLock(int mouseX, int mouseY) {
      if (FontAsset.LUCIDE == null) {
         return false;
      } else {
         return this.screen.isLayoutLocked(this) ? true : ColorTheme.contains(this.x, this.y, this.width, this.height, mouseX, mouseY);
      }
   }

   private List<FeatureCard> visibleCards() {
      if (this.screen.isLayoutLocked(this)) {
         return this.cards;
      } else {
         List<FeatureCard> visible = new ObjectArrayList(this.cards);
         visible.removeIf(card -> !card.getFeature().isVisible());
         return visible;
      }
   }

   private float cardHeight(FeatureCard card) {
      return this.screen.isLayoutLocked(this) ? ColorTheme.FEATURE_ROW_HEIGHT : card.getHeight();
   }

   public ModuleCategory getCategory() {
      return this.moduleCategory;
   }

   public float getX() {
      return this.x;
   }

   public void setX(float x) {
      this.x = x;
   }

   public float getY() {
      return this.y;
   }

   public void setY(float y) {
      this.y = y;
   }

   public float getWidth() {
      return this.width;
   }

   public float getHeight() {
      return this.height;
   }

   public void setIndex(int index) {
      this.index = index;
   }

   public ScrollTween getPositionTween() {
      return this.position;
   }
}
