package dev.koth.module.combat;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

/** MouseManager's module-bind decision; source toggleMode=true means Hold. */
public final class KothPvpCrystalInput {
    public static boolean toggle(boolean hold, boolean enabled, boolean screen, int bound, int pressed, int action, boolean mouse) {
        // MouseManager's table supports precisely buttons 0..4 (source codes 9999..9995).
        if (mouse && (bound < 1000 || bound > 1004)) return false;
        if (hold) {
            if (!mouse && enabled && screen) return true;
            if (bound != pressed) return false;
            if (action == 0 && enabled) return true;
            return action == 1 && !screen && !enabled;
        }
        return bound != -1 && bound == pressed && action == 1 && !screen;
    }
}
