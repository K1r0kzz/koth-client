package dev.koth.combatengine.client.modules.impl.world;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.StopwatchTimer;
import dev.koth.combatengine.client.utils.inventory.SlotAction;
import dev.koth.combatengine.client.utils.inventory.SlotPackets;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ArrowItem;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.FishingRodItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PotionItem;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;

public class ChestStealer extends Module {
   public static IntSetting initialDelay;
   public static IntSetting takeDelay;
   public static IntSetting closeDelay;
   public static BooleanSetting onlyImportant;
   private StopwatchTimer openDelayTimer;
   private StopwatchTimer transferDelayTimer;
   private StopwatchTimer closeDelayTimer;
   private boolean hasTransferredItems;

   public ChestStealer() {
      super(new ModuleInfo(CatalogText.literal("Chest Stealer"), CatalogText.literal("Automatically loots chests"), ModuleCategory.WORLD));
   }

   @Override
   public void postInitialize() {
      this.openDelayTimer = new StopwatchTimer();
      this.transferDelayTimer = new StopwatchTimer();
      this.closeDelayTimer = new StopwatchTimer();
      this.hasTransferredItems = false;
      initialDelay.tooltip("Timing");
      takeDelay.tooltip("Timing");
      closeDelay.tooltip("Timing");
   }

   @Subscribe
   public void onClientTick(ClientTickEvent event) {
      if (client.player != null && client.world != null) {
         if (this.isEnabled()) {
            if (client.player.currentScreenHandler instanceof GenericContainerScreenHandler container) {
               if (!this.openDelayTimer.hasElapsedMillis(initialDelay.getValue())) {
                  this.transferDelayTimer.reset();
               } else if (this.hasNoEligibleItems(container)) {
                  if (this.hasTransferredItems && this.closeDelayTimer.hasElapsedMillis(closeDelay.getValue())) {
                     client.player.closeHandledScreen();
                  }
               } else {
                  int containerSize = container.getInventory().size();

                  for (int slotIndex = 0; slotIndex < containerSize; slotIndex++) {
                     Slot slot = container.getSlot(slotIndex);
                     if (slot.hasStack()) {
                        ItemStack stack = slot.getStack();
                        if (this.isEligibleItem(stack) && this.transferDelayTimer.hasElapsedMillis(takeDelay.getValue())) {
                           SlotPackets.clickSlot(client.player.currentScreenHandler.syncId, slotIndex, 0, SlotAction.QUICK_MOVE, client.player);
                           this.hasTransferredItems = true;
                           this.transferDelayTimer.reset();
                           this.closeDelayTimer.reset();
                        }
                     }
                  }
               }
            } else {
               this.openDelayTimer.reset();
               this.transferDelayTimer.reset();
               this.closeDelayTimer.reset();
               this.hasTransferredItems = false;
            }
         }
      }
   }

   public boolean hasNoEligibleItems(GenericContainerScreenHandler container) {
      int containerSize = container.getInventory().size();

      for (int slotIndex = 0; slotIndex < containerSize; slotIndex++) {
         Slot slot = container.getSlot(slotIndex);
         if (slot.hasStack() && this.isEligibleItem(slot.getStack())) {
            return false;
         }
      }

      return true;
   }

   private boolean isEligibleItem(ItemStack stack) {
      return !onlyImportant.getValue()
         ? true
         : InventoryItems.isAxe(stack)
            || stack.contains(DataComponentTypes.FOOD)
            || stack.getItem() instanceof BlockItem
            || InventoryItems.isLegacySword(stack.getItem())
            || stack.contains(DataComponentTypes.WEAPON)
            || stack.contains(DataComponentTypes.TOOL)
            || stack.contains(DataComponentTypes.EQUIPPABLE)
            || stack.getItem() instanceof EnderPearlItem
            || stack.getItem() instanceof BowItem
            || stack.getItem() instanceof ArrowItem
            || stack.getItem() instanceof FishingRodItem
            || stack.getItem() instanceof PotionItem;
   }

   @Override
   public void onDisable() {
      this.openDelayTimer.reset();
      this.transferDelayTimer.reset();
      this.closeDelayTimer.reset();
      this.hasTransferredItems = false;
      super.onDisable();
   }
}
