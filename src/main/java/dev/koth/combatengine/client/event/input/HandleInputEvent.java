package dev.koth.combatengine.client.event.input;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.EventPhase;

public class HandleInputEvent extends Event {
   public HandleInputEvent(EventPhase phase) {
      super(phase);
   }

   public static class Post extends HandleInputEvent {
      public Post() {
         super(EventPhase.POST);
      }
   }

   public static class Pre extends HandleInputEvent {
      public Pre() {
         super(EventPhase.EARLY);
      }
   }
}
