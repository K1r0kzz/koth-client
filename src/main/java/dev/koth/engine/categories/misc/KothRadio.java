package dev.koth.engine.categories.misc;

import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.RadioSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public class KothRadio extends Module {
   private final RadioSetting radioBase = new RadioSetting("Stations", "Staff playlists. Pick a station to open it.");

   @Override
   public void syncSettingHandlers() {
      this.radioBase.setSelectedStationKey("");
      super.syncSettingHandlers();
   }

   public KothRadio() {
      super("Koth Radio", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.radioBase});
   }
}
