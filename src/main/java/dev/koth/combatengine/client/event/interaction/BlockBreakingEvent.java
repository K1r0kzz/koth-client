package dev.koth.combatengine.client.event.interaction;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.EventPhase;

public class BlockBreakingEvent extends Event {
   public BlockBreakingEvent(EventPhase phase) {
      super(phase);
   }

   public static class Pre extends BlockBreakingEvent {
      public Pre() {
         super(EventPhase.PRE);
      }
   }
}
