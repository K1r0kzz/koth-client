package dev.koth.engine.categories.settings;

import dev.koth.engine.config.FriendNameStore;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.Button;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.utils.IconsPngType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;

public class MiddleClickFriend extends Module {
   @Override
   protected void onButtonClick(Button button) {
      if (button.getValue() == 1
         && button.getButton() == 2
         && mc.currentScreen == null
         && mc.player != null
         && mc.crosshairTarget instanceof EntityHitResult entityHitResult) {
         Entity entity = entityHitResult.getEntity();
         if (entity instanceof PlayerEntity && entity != mc.player) {
            String middleClickText = entity.getName().getString();
            boolean rootLinked = FriendNameStore.containsFriendIgnoreCase(middleClickText);
            FriendNameStore.toggleFriend(middleClickText);
            DisabledEnabled.getInstance().handleDisabledEnabled(rootLinked ? "Friend Removed" : "Friend Added", middleClickText, !rootLinked);
         }
      }
   }

   public MiddleClickFriend() {
      super("Quick Friend", IconsPngType.SETTING);
   }
}
