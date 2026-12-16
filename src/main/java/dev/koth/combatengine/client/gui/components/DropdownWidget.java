package dev.koth.combatengine.client.gui.components;

import java.util.List;

public final class DropdownWidget {
   public final String label;
   private final List<String> options;
   private int selectedIndex;
   private boolean open;

   public DropdownWidget(String label, List<String> options, int initial) {
      this.label = label;
      this.options = List.copyOf(options);
      this.selectedIndex = Math.max(0, Math.min(initial, this.options.size() - 1));
   }

   public String getSelected() {
      return this.options.isEmpty() ? "" : this.options.get(this.selectedIndex);
   }

   public int getSelectedIndex() {
      return this.selectedIndex;
   }

   public void setSelectedIndex(int index) {
      if (index >= 0 && index < this.options.size()) {
         this.selectedIndex = index;
      }
   }

   public List<String> getOptions() {
      return this.options;
   }

   public boolean isOpen() {
      return this.open;
   }

   public void setOpen(boolean open) {
      this.open = open;
   }

   public void toggle() {
      this.open = !this.open;
   }
}
