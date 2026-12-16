package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.modules.hud.HudElement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;

public class Offhand extends HudElement {
   public Offhand() {
      super(
         new ModuleInfo(CatalogText.literal("Offhand"), CatalogText.literal("Live offhand item beside the hotbar"), ModuleCategory.RENDER),
         HudElementType.OFFHAND
      );
   }

   @Override
   protected boolean shouldRender() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return player != null
         && !player.getOffHandStack().isEmpty()
         && ModuleManager.find(Hotbar.class).map(Module -> ((Hotbar)Module).canRenderHotbar()).orElse(false);
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      float x = HudElementType.OFFHAND.defaultX();
      float y = HudElementType.OFFHAND.defaultY();
      hud.drawPanel(layout, x, y, HudElementType.OFFHAND.defaultWidth(), HudElementType.OFFHAND.defaultHeight(), 12.0F, 1.0F, 28.0F);
      ItemStack stack = hud.getOffhandStack();
      if (stack != null && !stack.isEmpty()) {
         layout.drawItem(stack, x + 14.0F, y + 13.5F, 16.0F, 10);
         if (stack.getCount() > 1) {
            layout.drawItemCount("x" + stack.getCount(), x + 25.0F, y + 25.5F, 9.5F, -419430401);
         }
      }
   }
}
