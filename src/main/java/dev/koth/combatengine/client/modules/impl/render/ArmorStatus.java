package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudLayout;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import net.minecraft.item.ItemStack;

public class ArmorStatus extends HudElement {
   public ArmorStatus() {
      super(
         new ModuleInfo(CatalogText.literal("Armor Status"), CatalogText.literal("Equipped helmet, chest, legs and boots"), ModuleCategory.RENDER),
         HudElementType.ARMOR_STATUS
      );
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      float x = HudElementType.ARMOR_STATUS.defaultX();
      float y = HudElementType.ARMOR_STATUS.defaultY();
      hud.drawPanel(layout, x, y, HudElementType.ARMOR_STATUS.defaultWidth(), HudElementType.ARMOR_STATUS.defaultHeight(), 12.0F, 1.0F, 14.0F);

      for (int separator = 0; separator < 3; separator++) {
         float separatorX = x + 43.0F + 39.0F * HudLayout.slotIndex(separator, 3);
         layout.drawRoundedRect(separatorX, y + 17.0F, 1.0F, 10.0F, 0.0F, 788529151, 1.0F);
      }

      for (int slot = 0; slot < 4; slot++) {
         ItemStack stack = hud.getEquippedArmor(slot);
         float slotX = x + 8.0F + 39.0F * HudLayout.slotIndex(slot, 4);
         if (stack != null && !stack.isEmpty()) {
            layout.drawItem(stack, slotX + 8.0F, HudLayout.armorItemY(y), 16.0F, 20 + slot);
         } else {
            float glyphWidth = layout.textWidth(FontAsset.INTER_MULTIPLY, "×", 11.0F);
            float glyphHeight = layout.fontHeight(FontAsset.INTER_MULTIPLY, 11.0F);
            layout.drawText(FontAsset.INTER_MULTIPLY, "×", slotX + (32.0F - glyphWidth) * 0.5F, y + (44.0F - glyphHeight) * 0.5F, 11.0F, 1509949439, 1.0F);
         }
      }
   }
}
