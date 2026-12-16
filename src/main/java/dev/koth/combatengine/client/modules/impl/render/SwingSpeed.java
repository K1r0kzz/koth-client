package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.IntSetting;

public class SwingSpeed extends Module {
   public static IntSetting swingSpeed;

   public SwingSpeed() {
      super(
         new ModuleInfo(CatalogText.literal("Swing Speed"), CatalogText.literal("Increases the speed of your swing animation"), ModuleCategory.RENDER, false)
      );
   }

   @Override
   public void postInitialize() {
      swingSpeed.tooltip("Timing");
   }
}
