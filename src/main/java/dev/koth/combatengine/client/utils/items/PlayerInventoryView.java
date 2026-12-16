package dev.koth.combatengine.client.utils.items;

import dev.koth.combatengine.client.runtime.api.ItemStackView;
import dev.koth.combatengine.client.utils.inventory.SlotAction;
import dev.koth.combatengine.client.utils.inventory.SlotPackets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.PlayerScreenHandler;

public class PlayerInventoryView {
   private final PlayerInventory inventory;

   public PlayerInventoryView(PlayerInventory inventory) {
      this.inventory = inventory;
   }

   public ItemStackView getStack(int slot) {
      return new ItemStackView(this.inventory.getStack(slot));
   }

   public int size() {
      return this.inventory.size();
   }

   public int getSelectedSlot() {
      return this.inventory.getSelectedSlot();
   }

   public ItemStackView getSelectedStack() {
      return new ItemStackView(this.inventory.getStack(this.inventory.getSelectedSlot()));
   }

   public void swap(int inventorySlot, int button) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.interactionManager != null && client.player != null) {
         PlayerScreenHandler screenHandler = client.player.playerScreenHandler;
         SlotPackets.clickSlot(screenHandler.syncId, this.toScreenSlot(inventorySlot), button, SlotAction.SWAP, client.player);
      }
   }

   private int toScreenSlot(int slot) {
      if (slot <= 8) {
         return 36 + slot;
      } else if (slot <= 35) {
         return slot;
      } else {
         return slot <= 39 ? 44 - slot : 45;
      }
   }
}
