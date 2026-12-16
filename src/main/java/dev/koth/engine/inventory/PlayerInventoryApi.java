package dev.koth.engine.inventory;

import dev.koth.engine.utils.SwapPreferenceData;
import net.minecraft.item.ItemStack;

public interface PlayerInventoryApi {
   boolean isBreachOwnerActive();

   SwapPreferenceData getSwapPreference();

   int getSwapPriority();

   default boolean isMaceSmashReady() {
      return false;
   }

   default boolean isSwapAllowed(Object obj, ItemStack stack) {
      return true;
   }
}
