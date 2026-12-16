package dev.koth.combatengine.client;

import dev.koth.combatengine.client.init.ClientBootstrap;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

public final class PreLaunch implements PreLaunchEntrypoint {
   public void onPreLaunch() {
      dev.koth.render.KothAwt.prepare();
      ClientBootstrap.prepare();
   }
}
