package dev.koth.combatengine.client.modules.impl.world;

import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;

public class NoBreakDelay extends Module {
   public NoBreakDelay() {
      super(new ModuleInfo(CatalogText.literal("No Break Delay"), CatalogText.literal("Removes block break delay"), ModuleCategory.WORLD));
   }
}
