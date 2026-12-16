package dev.koth.combatengine.client.init;

import net.fabricmc.api.ModInitializer;

public final class Initializer implements ModInitializer {
   public void onInitialize() {
      ClientBootstrap.initializeCatalog();
   }
}
