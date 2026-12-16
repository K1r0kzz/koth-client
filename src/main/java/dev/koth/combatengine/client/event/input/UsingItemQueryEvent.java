package dev.koth.combatengine.client.event.input;

import dev.koth.combatengine.client.event.Event;

public class UsingItemQueryEvent extends Event {
   private boolean usingItem;

   public UsingItemQueryEvent(boolean usingItem) {
      this.usingItem = usingItem;
   }

   public boolean isUsingItem() {
      return this.usingItem;
   }

   public void setUsingItem(boolean usingItem) {
      this.usingItem = usingItem;
   }
}
