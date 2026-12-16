package dev.koth.combatengine.client.keyboard;

import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;

public final class CursorControls {
   private CursorControls() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   public static void showCursor(Window window, double x, double y) {
      InputUtil.setCursorParameters(window, 212993, x, y);
   }
}
