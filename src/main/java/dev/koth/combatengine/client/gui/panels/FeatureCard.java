package dev.koth.combatengine.client.gui.panels;

import dev.koth.combatengine.client.gui.CategoryPanelScreen;
import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.gui.widgets.BooleanGroupWidget;
import dev.koth.combatengine.client.gui.widgets.BooleanToggleWidget;
import dev.koth.combatengine.client.gui.widgets.ChoiceWidget;
import dev.koth.combatengine.client.gui.widgets.ColorPickerWidget;
import dev.koth.combatengine.client.gui.widgets.FloatSliderWidget;
import dev.koth.combatengine.client.gui.widgets.HotbarSlotsWidget;
import dev.koth.combatengine.client.gui.widgets.IntegerSliderWidget;
import dev.koth.combatengine.client.gui.widgets.KeybindWidget;
import dev.koth.combatengine.client.gui.widgets.RangeSliderWidget;
import dev.koth.combatengine.client.gui.widgets.RegistryMultiSelectWidget;
import dev.koth.combatengine.client.gui.widgets.SettingWidget;
import dev.koth.combatengine.client.gui.widgets.TextSettingWidget;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.settings.RegistryListSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.settings.TextSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.Click;

public class FeatureCard {
   private float height = ColorTheme.FEATURE_ROW_HEIGHT;
   private float width;
   private float x;
   private float y;
   private final Module feature;
   private final CategoryPanelScreen screen;
   private final List<SettingWidget> widgets = new ObjectArrayList();
   private final Tween expansion = new Tween(Easing.EASE_OUT_CUBIC, 300.0);
   public boolean expanded = false;
   private static final float VISIBILITY_ICON_SIZE = 9.0F;
   private static final float ICON_GAP = 4.0F;
   private float keyLeft;
   private float keyRight;
   private static final String CAPTURE_LABEL = "...";

   public FeatureCard(CategoryPanelScreen screen, Module feature) {
      this.feature = feature;
      this.screen = screen;

      for (Setting setting : feature.settings) {
         this.widgets.add((SettingWidget)(switch ((Setting)Objects.requireNonNull(setting)) {
            case BooleanSetting value -> new BooleanToggleWidget(value);
            case IntSetting valuex -> new IntegerSliderWidget(valuex);
            case FloatSetting valuexx -> new FloatSliderWidget(valuexx);
            case ChoiceSetting valuexxx -> new ChoiceWidget(valuexxx);
            case KeybindSetting valuexxxx -> new KeybindWidget(valuexxxx);
            case ColorSetting valuexxxxx -> new ColorPickerWidget(valuexxxxx);
            case MultiChoiceSetting valuexxxxxx -> new BooleanGroupWidget(valuexxxxxx);
            case FloatRangeSetting valuexxxxxxx -> new RangeSliderWidget(valuexxxxxxx);
            case TextSetting valuexxxxxxxx -> new TextSettingWidget(valuexxxxxxxx);
            case RegistryListSetting<?> valuexxxxxxxxx -> new RegistryMultiSelectWidget(valuexxxxxxxxx);
            case HotbarSlotsSetting valuexxxxxxxxxx -> new HotbarSlotsWidget(valuexxxxxxxxxx);
            default -> null;
         }));
      }

      this.expansion.start(ColorTheme.FEATURE_ROW_HEIGHT, ColorTheme.FEATURE_ROW_HEIGHT);
   }

   private float preferredHeight() {
      if (!this.expanded) {
         return ColorTheme.FEATURE_ROW_HEIGHT;
      } else {
         float result = ColorTheme.FEATURE_ROW_HEIGHT;

         for (SettingWidget widget : this.widgets) {
            if (widget != null && widget.setting().isVisible()) {
               result += widget.height() + ColorTheme.SEARCH_GAP;
            }
         }

         return result;
      }
   }

   public void updateExpansion() {
      float target = this.preferredHeight();
      if (target != this.expansion.targetValue()) {
         this.expansion.setTarget(target);
      }
   }

   public void layout(float x, float y) {
      this.x = x;
      this.y = y;
      this.width = ColorTheme.PANEL_WIDTH;
      this.updateExpansion();
      this.height = (float)this.expansion.value();
   }

   public void render(UiRenderer renderer, int mouseX, int mouseY, float opacity, boolean layoutLocked) {
      boolean hovered = ColorTheme.contains(this.x, this.y, this.width, ColorTheme.FEATURE_ROW_HEIGHT, mouseX, mouseY);
      if (hovered && !layoutLocked) {
         CharSequence description = this.feature.getDescription();
         if (description != null && description.length() > 0) {
            HintRenderer.offer(this.feature, this.feature.getName(), description, mouseX, mouseY);
         }
      }

      if (layoutLocked) {
         this.renderVisibilityRow(renderer, opacity, hovered);
      } else {
         if (this.feature.isEnabled()) {
            renderer.drawRoundedRect(
               this.x + 2.0F,
               this.y,
               this.width - 4.0F,
               ColorTheme.FEATURE_ROW_HEIGHT,
               ColorTheme.ROW_RADIUS,
               ColorTheme.multiplyAlpha(ColorTheme.ROW_ACCENT.getRGB(), opacity)
            );
         }

         if (hovered) {
            renderer.drawRoundedRect(
               this.x + 2.0F,
               this.y,
               this.width - 4.0F,
               ColorTheme.FEATURE_ROW_HEIGHT,
               ColorTheme.ROW_RADIUS,
               ColorTheme.multiplyAlpha(ColorTheme.FEATURE_CARD_BACKGROUND.getRGB(), opacity)
            );
         }

         int labelColor = ColorTheme.multiplyAlpha(ColorTheme.toArgb(this.feature.isEnabled() ? ColorTheme.TAB_ACTIVE_TEXT : ColorTheme.PRIMARY_TEXT), opacity);
         renderer.drawText(
            FontAsset.INTER_SEMI_BOLD,
            this.feature.getName(),
            this.x + 2.0F + ColorTheme.CONTENT_PADDING,
            this.y + ColorTheme.FEATURE_ROW_HEIGHT / 2.0F - 5.0F,
            8.0F,
            labelColor
         );
         boolean capturing = this.screen.bindingCard == this;
         boolean unbound = !capturing && this.feature.getKey() == InputKey.NONE;
         String keyLabel = "[" + (capturing ? "..." : (unbound ? " " : this.feature.getKey().displayLabel())) + "]";
         float keyWidth = FontAsset.INTER_SEMI_BOLD.measureText(keyLabel, 7.0F);
         float keyX = this.x + this.width - keyWidth - 10.0F;
         this.keyLeft = keyX - 1.0F;
         this.keyRight = keyX + keyWidth + 1.0F;
         boolean keyHovered = !capturing && ColorTheme.contains(this.keyLeft, this.y, keyWidth + 2.0F, ColorTheme.FEATURE_ROW_HEIGHT, mouseX, mouseY);
         if (!unbound || keyHovered) {
            int keyColor = !capturing && !keyHovered ? labelColor : ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity);
            renderer.drawText(FontAsset.INTER_SEMI_BOLD, keyLabel, keyX, this.y + ColorTheme.FEATURE_ROW_HEIGHT / 2.0F - 4.0F, 7.0F, keyColor);
            if (!capturing && !unbound && FontAsset.LUCIDE != null) {
               String glyph = this.feature.isHoldMode() ? "\ue1e8" : "\ue18b";
               renderer.drawText(
                  FontAsset.LUCIDE,
                  glyph,
                  keyX - FontAsset.LUCIDE.measureText(glyph, 8.0F) - 4.0F,
                  this.y + ColorTheme.FEATURE_ROW_HEIGHT / 2.0F - 4.0F,
                  8.0F,
                  labelColor
               );
            }
         }

         if (!this.feature.settings.isEmpty()) {
            String glyph = this.expanded ? "▼" : "▶";
            float glyphWidth = FontAsset.INTER_SEMI_BOLD.measureText(glyph, 8.0F);
            renderer.drawText(
               FontAsset.INTER_SEMI_BOLD,
               glyph,
               this.x + this.width - glyphWidth - 4.0F,
               this.y + ColorTheme.FEATURE_ROW_HEIGHT / 2.0F - 5.0F,
               8.0F,
               labelColor
            );
         }

         if (this.height > ColorTheme.FEATURE_ROW_HEIGHT) {
            float widgetY = this.y + ColorTheme.FEATURE_ROW_HEIGHT + ColorTheme.SEARCH_GAP;
            renderer.pushScissor(this.x, widgetY, ColorTheme.PANEL_WIDTH, this.height - ColorTheme.FEATURE_ROW_HEIGHT);

            for (SettingWidget widget : this.widgets) {
               if (widget != null && widget.setting().isVisible()) {
                  widget.render(renderer, this.x, widgetY, mouseX, mouseY, opacity);
                  widgetY += widget.height() + ColorTheme.SEARCH_GAP;
               }
            }

            renderer.popScissor();
         }

         this.x -= 2.0F;
         this.width -= 4.0F;
      }
   }

   private void renderVisibilityRow(UiRenderer renderer, float opacity, boolean hovered) {
      if (hovered) {
         renderer.drawRoundedRect(
            this.x + 2.0F,
            this.y,
            this.width - 4.0F,
            ColorTheme.FEATURE_ROW_HEIGHT,
            ColorTheme.ROW_RADIUS,
            ColorTheme.multiplyAlpha(ColorTheme.FEATURE_CARD_BACKGROUND.getRGB(), opacity)
         );
      }

      boolean visible = this.feature.isVisible();
      int labelColor = visible
         ? ColorTheme.multiplyAlpha(ColorTheme.SELECTED_OPTION_TEXT, opacity)
         : ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity);
      float labelX = this.x + 2.0F + ColorTheme.CONTENT_PADDING;
      if (FontAsset.LUCIDE != null) {
         String glyph = visible ? "\ue11c" : "\ue13d";
         float glyphWidth = FontAsset.LUCIDE.measureText(glyph, 9.0F);
         float glyphY = this.y + ColorTheme.FEATURE_ROW_HEIGHT / 2.0F - 4.5F;
         renderer.drawText(FontAsset.LUCIDE, glyph, labelX, glyphY, 9.0F, labelColor);
         labelX += glyphWidth + 4.0F;
      }

      renderer.drawText(FontAsset.INTER_SEMI_BOLD, this.feature.getName(), labelX, this.y + ColorTheme.FEATURE_ROW_HEIGHT / 2.0F - 5.0F, 8.0F, labelColor);
   }

   public boolean isKeyHovered(float mouseX) {
      return mouseX >= this.keyLeft && mouseX <= this.keyRight;
   }

   public boolean mouseClicked(Click click) {
      if (!this.expanded) {
         return false;
      } else {
         float widgetY = this.y + ColorTheme.FEATURE_ROW_HEIGHT + ColorTheme.SEARCH_GAP;

         for (SettingWidget widget : this.widgets) {
            if (widget != null && widget.setting().isVisible()) {
               float widgetHeight = widget.height();
               if (click.y() >= widgetY && click.y() <= widgetY + widgetHeight && widget.mouseClicked(click.x(), click.y(), click.button())) {
                  return true;
               }

               widgetY += widgetHeight + ColorTheme.SEARCH_GAP;
            }
         }

         return false;
      }
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      if (!this.expanded) {
         return false;
      } else {
         for (SettingWidget widget : this.widgets) {
            if (widget != null) {
               widget.mouseReleased(mouseX, mouseY, button);
            }
         }

         return false;
      }
   }

   public boolean keyPressed(int key, int scanCode, int modifiers) {
      if (!this.expanded) {
         return false;
      } else {
         for (SettingWidget widget : this.widgets) {
            if (widget != null && widget.setting().isVisible() && widget.keyPressed(key, scanCode, modifiers)) {
               return true;
            }
         }

         return false;
      }
   }

   public boolean charTyped(char character, int modifiers) {
      if (!this.expanded) {
         return false;
      } else {
         for (SettingWidget widget : this.widgets) {
            if (widget != null && widget.setting().isVisible()) {
               widget.charTyped(character, modifiers);
            }
         }

         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double vertical) {
      if (!this.expanded) {
         return false;
      } else {
         float widgetY = this.y + ColorTheme.FEATURE_ROW_HEIGHT + ColorTheme.SEARCH_GAP;

         for (SettingWidget widget : this.widgets) {
            if (widget != null && widget.setting().isVisible()) {
               float widgetHeight = widget.height();
               if (mouseY >= widgetY
                  && mouseY <= widgetY + widgetHeight
                  && mouseX >= this.x
                  && mouseX <= this.x + ColorTheme.PANEL_WIDTH
                  && widget.mouseScrolled(mouseX, mouseY, vertical)) {
                  return true;
               }

               widgetY += widgetHeight + ColorTheme.SEARCH_GAP;
            }
         }

         return false;
      }
   }

   public float getHeight() {
      return this.height;
   }

   public float getWidth() {
      return this.width;
   }

   public float getX() {
      return this.x;
   }

   public float getY() {
      return this.y;
   }

   public Module getFeature() {
      return this.feature;
   }
}
