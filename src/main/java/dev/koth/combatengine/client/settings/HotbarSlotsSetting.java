package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.utils.MathRng;

public class HotbarSlotsSetting extends Setting implements MinecraftAccess {
   private final boolean[] selectedSlots = new boolean[9];

   public HotbarSlotsSetting(CharSequence label) {
      super(label);
   }

   public boolean isSelected(int slot) {
      return this.selectedSlots[slot];
   }

   public void select(int slot) {
      this.selectedSlots[slot] = true;
   }

   public void setSelected(int slot, boolean selected) {
      this.selectedSlots[slot] = selected;
   }

   public void toggle(int slot) {
      this.selectedSlots[slot] = !this.selectedSlots[slot];
   }

   public boolean permitsCurrentSlot() {
      boolean anySelected = false;

      for (boolean selected : this.selectedSlots) {
         if (selected) {
            anySelected = true;
            break;
         }
      }

      if (!anySelected) {
         return true;
      } else {
         return CLIENT.player == null ? false : this.selectedSlots[CLIENT.player.getInventory().getSelectedSlot()];
      }
   }

   public int chooseSelectedSlot() {
      int[] slots = new int[this.selectedSlots.length];
      int count = 0;

      for (int slot = 0; slot < this.selectedSlots.length; slot++) {
         if (this.selectedSlots[slot]) {
            slots[count++] = slot;
         }
      }

      return count == 0 ? -1 : slots[MathRng.randomInt(0, count)];
   }
}
