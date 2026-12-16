package dev.koth.combatengine.client.event.window;

import dev.koth.combatengine.client.event.Event;

public class WindowSizeEvent extends Event {
   public final int width;
   public final int height;

   public WindowSizeEvent(int width, int height) {
      this.width = width;
      this.height = height;
   }
}
