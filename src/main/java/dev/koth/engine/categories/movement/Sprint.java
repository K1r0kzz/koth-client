package dev.koth.engine.categories.movement;

import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.ElytraAutoUtils;
import dev.koth.engine.utils.IconsPngType;

public class Sprint extends Module {
   @Override
   protected void onReset() {
      if (!AutoBuilder.kothGapActive && !Scaffold.isGodBridgeFlag() && mc.player != null && mc.player.forwardSpeed > 0.0F) {
         ElytraAutoUtils.handleRawPressed(mc.options.sprintKey, true);
      }
   }

   public Sprint() {
      super("Sprint", IconsPngType.MOVEMENT);
   }
}
