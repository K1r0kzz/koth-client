package dev.koth.combatengine.client.runtime.api;

import dev.koth.combatengine.client.event.interaction.HandSwingEvent;

public class HandSwingEventView extends EventView {
   private final HandSwingEvent swingEvent;

   public HandSwingEventView(HandSwingEvent event) {
      super(event);
      this.swingEvent = event;
   }

   public PlayerView getPlayer() {
      return new PlayerView(this.swingEvent.getPlayer());
   }

   public String getHand() {
      return this.swingEvent.getHand().name();
   }
}
