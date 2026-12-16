package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;

public class AutoWalk extends Module {
   public AutoWalk() {
      super(new ModuleInfo(CatalogText.literal("Auto Walk"), CatalogText.literal("Automatically walks forward"), ModuleCategory.MOVEMENT, false));
   }

   @Subscribe
   public void onMovementInput(PlayerInputEvent event) {
      if (client.player != null && client.world != null && !client.player.isDead()) {
         event.forward = true;
         event.allowMovementInFreecam = true;
      }
   }
}
