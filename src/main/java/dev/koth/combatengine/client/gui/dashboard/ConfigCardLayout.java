package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.ui.UiRect;

public final class ConfigCardLayout {
   private ConfigCardLayout() {
   }

   public static UiRect primaryButton(float cardX, float cardY, ConfigPrimaryAction action) {
      float width = action == null ? 461.0F : 461.0F - action.secondaryWidth - 8.0F;
      return new UiRect(cardX + 16.0F, cardY + 97.0F, width, 31.0F);
   }

   public static UiRect secondaryButton(float cardX, float cardY, ConfigPrimaryAction action) {
      return new UiRect(cardX + 477.0F - action.secondaryWidth, cardY + 97.0F, action.secondaryWidth, 31.0F);
   }
}
