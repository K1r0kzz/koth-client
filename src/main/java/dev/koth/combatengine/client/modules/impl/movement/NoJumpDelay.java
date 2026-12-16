package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.LivingEntityAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;

public class NoJumpDelay extends Module {
   public NoJumpDelay() {
      super(new ModuleInfo(CatalogText.literal("No Jump Delay"), CatalogText.literal("Removes jump cooldown"), ModuleCategory.MOVEMENT));
   }

   @Subscribe
   public void onHandleInput(HandleInputEvent.Pre event) {
      if (client.player != null && client.world != null) {
         ((LivingEntityAccessor)client.player).setJumpingCooldown(0);
      }
   }
}
