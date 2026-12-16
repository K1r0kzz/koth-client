package dev.koth.combatengine.client.init;

import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.settings.Setting;

public final class CatalogSettings {
   private CatalogSettings() {
   }

   public static void append(Module Module, Object value) {
      if (value instanceof Setting setting && !Module.settings.contains(setting)) {
         Module.settings.add(setting);
      }
   }
}
