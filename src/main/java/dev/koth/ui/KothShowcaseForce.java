package dev.koth.ui;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.screen.*;

/**
 * Lets the showcase preview a visual module that is switched off. While the dashboard's player
 * preview is being drawn, the chosen engine module answers "enabled" so its renderer (wings, halo,
 * hats, ...) draws on the preview player. The flag is cleared at the end of every frame, so the world,
 * the HUD and ticking never see the module as enabled.
 */
public final class KothShowcaseForce {
    private static volatile Object forced;

    private KothShowcaseForce() {}

    public static void force(Object module) { forced = module; }

    public static boolean forced(Object module) { return module != null && module == forced; }

    public static void clear() { forced = null; }
}
