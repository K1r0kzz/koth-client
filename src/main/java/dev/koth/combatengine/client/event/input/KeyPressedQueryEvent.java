package dev.koth.combatengine.client.event.input;

import dev.koth.combatengine.client.event.Event;

public class KeyPressedQueryEvent extends Event {
   private boolean pressed;
   private boolean overridden;

   public KeyPressedQueryEvent(boolean pressed) {
      this.pressed = pressed;
      this.overridden = false;
   }

   public boolean isPressed() {
      return this.pressed;
   }

   public void setPressed(boolean pressed) {
      this.pressed = pressed;
      this.overridden = true;
   }

   public boolean isOverridden() {
      return this.overridden;
   }
}
