package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudLayout;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

public class Hotbar extends HudElement {
   public Hotbar() {
      super(
         new ModuleInfo(CatalogText.literal("Hotbar"), CatalogText.literal("Nine live inventory slots and counts"), ModuleCategory.RENDER),
         HudElementType.HOTBAR
      );
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      float x = HudElementType.HOTBAR.defaultX();
      float y = HudElementType.HOTBAR.defaultY();
      hud.drawPanel(layout, x, y, HudElementType.HOTBAR.defaultWidth(), HudElementType.HOTBAR.defaultHeight(), 12.0F, 1.0F, 12.0F);
      float indicator = hud.getHotbarIndicatorX(x);
      float target = hud.getHotbarIndicatorTargetX(x);
      float stretch = Math.min(12.0F, Math.abs(indicator - target));
      float indicatorX = indicator >= target ? indicator - stretch : indicator;
      float indicatorWidth = 27.0F + stretch;
      layout.drawRoundedRect(indicatorX, y + 36.0F, indicatorWidth, 1.0F, 0.5F, 654311423, 1.0F);
      float visibleWidth = indicatorWidth * HudLayout.clampFraction(hud.getHotbarIndicatorProgress());
      if (visibleWidth > 0.001F) {
         layout.drawGlow(indicatorX, y + 36.0F, visibleWidth, 1.0F, 0.5F, 5.0F + stretch * 0.15F, 1895825407, 1.0F);
         layout.drawRoundedRect(indicatorX, y + 36.0F, visibleWidth, 1.0F, 0.5F, -1275068417, 1.0F);
      }

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = hud.getHotbarStack(slot);
         float slotX = x + 6.0F + 39.0F * HudLayout.slotIndex(slot, 9);
         if (stack != null && !stack.isEmpty()) {
            layout.drawItem(stack, slotX + 10.5F, HudLayout.hotbarItemY(y), 16.0F, slot + 1);
            if (stack.getCount() > 1) {
               layout.drawItemCount("x" + stack.getCount(), x + 26.0F + 39.0F * HudLayout.slotIndex(slot, 9), y + 26.0F, 9.5F, -419430401);
            }
         } else {
            String label = HudRenderer.HOTBAR_SLOT_LABELS[slot];
            float width = layout.textWidth(FontAsset.INTER_SEMI_BOLD, label, 9.5F);
            float height = layout.fontHeight(FontAsset.INTER_SEMI_BOLD, 9.5F);
            layout.drawText(FontAsset.INTER_SEMI_BOLD, label, slotX + (37.0F - width) * 0.5F, y + (44.0F - height) * 0.5F, 9.5F, 1946157055, 1.0F);
         }
      }
   }

   @Override
   protected boolean shouldRender() {
      return this.canRenderHotbar();
   }

   public static boolean replacesVanillaHotbar() {
      boolean enabled = ModuleManager.find(Hotbar.class).map(Module -> Module.isEnabled() && ((Hotbar)Module).canRenderHotbar()).orElse(false);
      boolean replacing = enabled && KothCombatClient.uiRenderer != null && HudRenderer.INSTANCE.isInitialized();
      HudRenderer.INSTANCE.updateHotbarReplacement(replacing);
      return replacing;
   }

   boolean canRenderHotbar() {
      MinecraftClient client = MinecraftClient.getInstance();
      return client.world != null
         && client.player != null
         && !client.player.isSpectator()
         && client.getCameraEntity() instanceof PlayerEntity
         && MinecraftClient.getInstance().currentScreen == null
         && !MinecraftClient.getInstance().options.hudHidden;
   }
}
