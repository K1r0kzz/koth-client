package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.UsingItemQueryEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;

public class MultiUse extends Module {
   public MultiUse() {
      super(new ModuleInfo(CatalogText.literal("Multi Use"), CatalogText.literal("Attack and use items in the same tick"), ModuleCategory.UTILITY, false));
   }

   @Subscribe
   private void onUsingItemQuery(UsingItemQueryEvent event) {
      if (!this.isOutsideWorld()) {
         event.setUsingItem(false);
      }
   }
}
