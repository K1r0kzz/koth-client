package dev.koth.addon.fx.module.impl.misc;

import dev.koth.addon.fx.module.ClientModule;
import dev.koth.addon.fx.module.ModuleCategory;

/** KOTH has no KothVisuals Freecam; ported visuals only check whether one is active (never). */
public final class FreecamModule extends ClientModule {
   public static volatile FreecamModule active;
   private FreecamModule() { super("Freecam", "", ModuleCategory.MISC); }
}
