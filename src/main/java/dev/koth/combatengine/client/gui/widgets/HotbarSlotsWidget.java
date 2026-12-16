package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.awt.Color;

public class HotbarSlotsWidget implements SettingWidget {
   private static final float SLOT_GAP = 1.5F;
   private static final float SLOT_ROW_PADDING = 1.5F;
   private final HotbarSlotsSetting setting;
   private float x;
   private float y;
   private int lastClickedSlot = -1;
   private final Tween clickHighlight = new Tween(Easing.EASE_OUT_CUBIC, 150.0);

   public HotbarSlotsWidget(HotbarSlotsSetting setting) {
      this.setting = setting;
      this.clickHighlight.start(0.0, 0.0);
   }

   private float innerWidth(float rowWidth) {
      return rowWidth - 2.0F * ColorTheme.CONTENT_PADDING;
   }

   private float slotWidth(float rowWidth) {
      return (this.innerWidth(rowWidth) - 12.0F) / 9.0F;
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
      float rowX = x + ColorTheme.ROW_INDENT;
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      float height = this.height();
      float slotSize = this.slotWidth(rowWidth);
      float slotY = y + ColorTheme.ROW_HEIGHT + 1.5F;
      float firstSlotX = rowX + ColorTheme.CONTENT_PADDING;
      float highlight = (float)this.clickHighlight.value();
      boolean hovered = ColorTheme.contains(rowX, y, rowWidth, height, mouseX, mouseY);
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
         this.setting.getLabel(),
         rowX + ColorTheme.CONTENT_PADDING,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      int selectedCount = 0;

      for (int slot = 0; slot < 9; slot++) {
         if (this.setting.isSelected(slot)) {
            selectedCount++;
         }
      }

      Concat countLabel = Concat.sequences(Concat.integer(selectedCount), CatalogText.literal("/9"));
      float countWidth = FontAsset.INTER_SEMI_BOLD.measureText(countLabel, 6.0F);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         countLabel,
         rowX + rowWidth - ColorTheme.CONTENT_PADDING - countWidth,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.TOGGLE_ON.getRGB(), opacity)
      );

      for (int slotx = 0; slotx < 9; slotx++) {
         float slotX = firstSlotX + slotx * (slotSize + 1.5F);
         boolean slotHovered = ColorTheme.contains(slotX, slotY, slotSize, slotSize, mouseX, mouseY);
         Color color = this.setting.isSelected(slotx) ? ColorTheme.TOGGLE_ON : ColorTheme.SLOT_BACKGROUND;
         if (slotHovered) {
            color = ColorTheme.blend(color, ColorTheme.ROW_HOVER, 0.3F);
         }

         if (slotx == this.lastClickedSlot) {
            color = ColorTheme.blend(color, ColorTheme.TOGGLE_KNOB, highlight * 0.25F);
         }

         renderer.drawRoundedRect(slotX, slotY, slotSize, slotSize, ColorTheme.SLOT_RADIUS, ColorTheme.multiplyAlpha(color.getRGB(), opacity));
      }
   }

   @Override
   public float height() {
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      return ColorTheme.ROW_HEIGHT + 1.5F + this.slotWidth(rowWidth) + 1.5F;
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
         float rowX = this.x + ColorTheme.ROW_INDENT;
         float slotSize = this.slotWidth(rowWidth);
         float slotY = this.y + ColorTheme.ROW_HEIGHT + 1.5F;
         float firstSlotX = rowX + ColorTheme.CONTENT_PADDING;

         for (int slot = 0; slot < 9; slot++) {
            float slotX = firstSlotX + slot * (slotSize + 1.5F);
            if (ColorTheme.contains(slotX, slotY, slotSize, slotSize, (float)mouseX, (float)mouseY)) {
               this.setting.toggle(slot);
               this.lastClickedSlot = slot;
               this.clickHighlight.start(1.0, 0.0);
               return true;
            }
         }

         return false;
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
   }

   public HotbarSlotsSetting setting() {
      return this.setting;
   }
}
