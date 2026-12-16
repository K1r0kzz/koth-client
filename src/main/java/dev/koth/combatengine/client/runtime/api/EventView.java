package dev.koth.combatengine.client.runtime.api;

import dev.koth.combatengine.client.event.Event;

public class EventView {
   protected final Event event;

   public EventView(Event event) {
      this.event = event;
   }

   public void cancel() {
      this.event.cancel();
   }

   public boolean isCancelled() {
      return this.event.cancelled;
   }
}
