package dev.koth.combatengine.client.event.input;

import dev.koth.combatengine.client.event.Event;

public class KeyboardEvent extends Event {
   private int key;
   private int action;

   public KeyboardEvent(int key, int action) {
      this.key = key;
      this.action = action;
   }

   public int getKey() {
      return this.key;
   }

   public int getAction() {
      return this.action;
   }
}
