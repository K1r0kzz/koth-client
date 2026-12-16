package dev.koth.engine.categories.settings;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.utils.IconsPngType;

public class SelfDestruct extends Module {
   private final BooleanSetting booleanBase;
   private final BooleanSetting scrubLogTraces = new BooleanSetting(
      "Scrub Log Traces",
      "Also rewrite .minecraft/logs/latest.log to remove this client's traces (mod list, mixin and console lines) for a screenshare. Your own local file only — no network, nothing else touched.",
      true
   );

   public SelfDestruct() {
      super("Self Destruct", IconsPngType.SETTING);
      this.addSettings(new ConfigSetting[]{this.scrubLogTraces});
      this.booleanBase = new BooleanSetting(
         "Delete Jar On Exit",
         "Hide the client jar from the mods folder now, then delete it from disk when Minecraft closes (crash-free). WARNING: the client is GONE afterwards and must be reinstalled — turn this off to keep the relaunch-restore behaviour instead.",
         true
      );
      this.addSettings(new ConfigSetting[]{this.booleanBase});
      this.addSettings(
         new ConfigSetting[]{
            new ButtonBase(
                  "Self Destruct",
                  "Instantly hide the whole client for a screenshare: disable-all + purge from memory, scrub logs, and (by default) delete the jar on close.",
                  "Self Destruct",
                  this::updateSelfdestructKoth
               )
               .getFlagButtonActive()
         }
      );
   }

   @Override
   public boolean isHiddenModule() {
      return true;
   }

   @Override
   public void toggle() {
   }

   private void updateSelfdestructKoth() {
   }
}
