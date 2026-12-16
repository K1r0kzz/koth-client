package dev.koth.engine.categories.socials;

import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.FriendListBase;
import dev.koth.engine.utils.IconsPngType;

public class Friends extends Module {
   private final FriendListBase friendListBase = new FriendListBase("Friends", "Players your modules will never target.");

   public Friends() {
      super("Friends", IconsPngType.SOCIALS);
      this.addSettings(new ConfigSetting[]{this.friendListBase});
      this.setEnabled(true);
   }

   @Override
   public boolean isHiddenModule() {
      return true;
   }
}
