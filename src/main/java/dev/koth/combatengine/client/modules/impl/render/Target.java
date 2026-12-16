package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudLayout;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.ui.UiSize;
import net.minecraft.item.ItemStack;

public class Target extends HudElement {
   public Target() {
      super(new ModuleInfo(CatalogText.literal("Target"), CatalogText.literal("Target health and armor"), ModuleCategory.RENDER), HudElementType.TARGET);
   }

   @Override
   protected boolean shouldRender() {
      return HudRenderer.INSTANCE.getTargetVisibility() > 0.002F;
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      boolean inGame = client.currentScreen == null;
      float visibility = inGame ? hud.getTargetVisibility() : 1.0F;
      float textOpacity = inGame ? hud.getTargetTextOpacity() : 1.0F;
      layout.setAnimation(0.92F + 0.08F * visibility, visibility);
      String name = hud.getTargetName();
      String healthText = HudRenderer.formatTargetHealth(hud.getTargetHealth());
      float panelWidth = layout.getWidth();
      float contentWidth = Math.max(96.0F, panelWidth - 62.0F - 10.0F);
      float right = 932.0F + contentWidth;
      hud.drawPanel(layout, 870.0F, 511.0F, panelWidth, 58.0F, 12.0F, 1.0F, 14.0F);
      TextureView skin = hud.getTargetSkin();
      if (skin == null) {
         layout.drawTexture(hud.getFallbackTargetPortrait(), 877.0F, 518.0F, 44.0F, 44.0F, 8.0F, 1.0F);
      } else {
         layout.drawTextureRegion(skin, 877.0F, 518.0F, 44.0F, 44.0F, 8.0F, 1.0F, 0.125F, 0.125F, 0.25F, 0.25F);
         layout.drawTextureRegion(skin, 877.0F, 518.0F, 44.0F, 44.0F, 8.0F, 1.0F, 0.625F, 0.125F, 0.75F, 0.25F);
      }

      float nameY = HudLayout.centeredLeft(530.0F, layout.fontHeight(FontAsset.INTER_SEMI_BOLD, 13.0F));
      float healthY = HudLayout.centeredLeft(530.0F, layout.fontHeight(FontAsset.INTER, 12.0F));
      layout.drawText(FontAsset.INTER_SEMI_BOLD, name, 932.0F, nameY, 13.0F, -1, textOpacity);
      layout.drawText(
         FontAsset.INTER,
         healthText,
         HudLayout.rightAlignedLeft(right, layout.textWidth(FontAsset.INTER, healthText, 12.0F)),
         healthY,
         12.0F,
         -1929379841,
         textOpacity
      );

      for (int slot = 0; slot < 4; slot++) {
         drawArmorSlot(layout, slot, slotX(slot), 539.0F);
      }

      ItemStack mainHand = hud.getTargetMainHand();
      if (mainHand.isEmpty()) {
         drawEmptySlot(layout, slotX(4), 539.0F);
      } else {
         layout.drawItem(mainHand, slotX(4), 539.0F, 16.0F, 44);
      }

      layout.drawRoundedRect(932.0F, 555.5F, contentWidth, 2.0F, 1.0F, 654311423, 1.0F);
      float fraction = HudLayout.clampFraction(hud.getTargetHealth() / Math.max(1.0F, hud.getTargetMaximumHealth()));
      layout.drawAccentRect(932.0F, 555.5F, contentWidth * fraction, 2.0F, 1.0F, 1.0F);
   }

   private static float slotX(int slot) {
      return 932.0F + 18.0F * HudLayout.slotIndex(slot, 5);
   }

   private static void drawArmorSlot(HudElementLayout layout, int slot, float x, float y) {
      ItemStack stack = HudRenderer.INSTANCE.getTargetArmor(slot);
      if (stack.isEmpty()) {
         drawEmptySlot(layout, x, y);
      } else {
         layout.drawItem(stack, x, y, 16.0F, 40 + slot);
      }
   }

   private static void drawEmptySlot(HudElementLayout layout, float x, float y) {
      float width = layout.textWidth(FontAsset.INTER, "×", 9.0F);
      float height = layout.fontHeight(FontAsset.INTER, 9.0F);
      layout.drawText(FontAsset.INTER, "×", x + (16.0F - width) * 0.5F, y + (16.0F - height) * 0.5F, 9.0F, 1509949439, 1.0F);
   }

   @Override
   public UiSize measure(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      String health = HudRenderer.formatTargetHealth(hud.getTargetHealth());
      float nameWidth = layout.textWidth(FontAsset.INTER_SEMI_BOLD, hud.getTargetName(), 13.0F);
      float healthWidth = layout.textWidth(FontAsset.INTER, health, 12.0F);
      return new UiSize(HudLayout.targetPanelWidth(HudLayout.targetContentWidth(nameWidth, healthWidth)), 58.0F);
   }
}
