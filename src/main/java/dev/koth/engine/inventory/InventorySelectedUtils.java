package dev.koth.engine.inventory;

import dev.koth.engine.categories.combat.ObsidianOptimizer;
import dev.koth.engine.mixins.AccessorClientPlayerInteractionManager;
import net.minecraft.client.MinecraftClient;

public final class InventorySelectedUtils {
   public static void handleSelectedSlot(int selectedSlot) {
      MinecraftClient instance = MinecraftClient.getInstance();
      if (instance.player != null
         && instance.interactionManager != null
         && selectedSlot >= 0
         && selectedSlot <= 8
         && instance.player.getInventory().getSelectedSlot() != selectedSlot) {
         instance.player.getInventory().setSelectedSlot(selectedSlot);
         ObsidianOptimizer.syncSelectedSlot(selectedSlot);
         ((AccessorClientPlayerInteractionManager)instance.interactionManager).kothSyncSelectedSlot();
      }
   }

   private InventorySelectedUtils() {
   }
}
