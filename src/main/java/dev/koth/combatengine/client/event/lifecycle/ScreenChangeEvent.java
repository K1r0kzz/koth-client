package dev.koth.combatengine.client.event.lifecycle;

import dev.koth.combatengine.client.event.Event;
import java.lang.invoke.MethodHandles;
import net.minecraft.client.gui.screen.Screen;

public class ScreenChangeEvent extends Event {
   private Screen screen;

   public ScreenChangeEvent(Screen screen) {
      initializeScreenType();
      this.screen = screen;
   }

   public Screen getScreen() {
      initializeScreenType();
      return this.screen;
   }

   public void setScreen(Screen screen) {
      initializeScreenType();
      this.screen = screen;
   }

   private static void initializeScreenType() {
      try {
         MethodHandles.lookup().ensureInitialized(Screen.class);
      } catch (IllegalAccessException var1) {
         throw new IllegalAccessError(var1.getMessage());
      }
   }
}
