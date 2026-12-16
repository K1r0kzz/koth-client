package dev.koth.combatengine.client.ui;

import dev.koth.combatengine.client.hud.HudElementType;

public record UiSize(float width, float height) {
   public UiSize(float width, float height) {
      width = Math.max(0.0F, width);
      height = Math.max(0.0F, height);
      this.width = width;
      this.height = height;
   }

   public static UiSize fromDefaults(HudElementType type) {
      return new UiSize(type.defaultWidth(), type.defaultHeight());
   }
}
