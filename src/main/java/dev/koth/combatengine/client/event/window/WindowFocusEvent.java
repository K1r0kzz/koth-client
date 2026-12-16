package dev.koth.combatengine.client.event.window;

import dev.koth.combatengine.client.event.Event;

public class WindowFocusEvent extends Event {
   public final boolean focused;

   public WindowFocusEvent(boolean focused) {
      this.focused = focused;
   }
}
