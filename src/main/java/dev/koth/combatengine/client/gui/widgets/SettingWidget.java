package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.Setting;

public interface SettingWidget {
   void render(UiRenderer var1, float var2, float var3, int var4, int var5, float var6);

   float height();

   boolean mouseClicked(double var1, double var3, int var5);

   void mouseReleased(double var1, double var3, int var5);

   default boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      return false;
   }

   default void charTyped(char character, int modifiers) {
   }

   default boolean mouseScrolled(double mouseX, double mouseY, double verticalAmount) {
      return false;
   }

   Setting setting();
}
