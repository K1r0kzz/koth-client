package dev.koth.module;

import dev.koth.combat.PortModule;
import java.util.function.Consumer;

/**
 * Streamer Mode: one keybind hides what a viewer should not see. Nothing else is switched on or off; every place
 * that shows a server address, your coordinates or your name asks this class first, so turning it off (or a
 * crash while it is on) leaves no setting changed.
 *
 * <ul>
 *   <li>Hide Address: HUD status card, pause menu, Discord presence and Quick Join on the title screen.</li>
 *   <li>Hide Coordinates: the Coordinates card and the coordinate lines of the F3 screen.</li>
 *   <li>Hide Name: your name on the HUD status card becomes the alias.</li>
 *   <li>Hide Waypoints: no waypoint beams or labels, and no coordinates in the Waypoints list.</li>
 * </ul>
 */
public final class KothStreamer {
    public static final String NAME = "Streamer Mode";
    private static final Module MODULE = new Module();

    private KothStreamer() {}

    public static void register(Consumer<PortModule> register) { register.accept(MODULE); }

    public static boolean active() {
        try { return MODULE.isEnabled(); } catch (RuntimeException notReady) { return false; }
    }

    public static boolean hideAddress() { return active() && option("Hide Address"); }
    public static boolean hideCoordinates() { return active() && option("Hide Coordinates"); }
    public static boolean hideName() { return active() && option("Hide Name"); }
    public static boolean hideWaypoints() { return active() && option("Hide Waypoints"); }

    public static String alias() {
        try {
            String alias = MODULE.text("Alias").strip();
            return alias.isEmpty() ? "Player" : alias;
        } catch (RuntimeException missing) { return "Player"; }
    }

    /** What to show instead of a server address. */
    public static String address(String real) { return hideAddress() && real != null ? "Hidden server" : real; }

    private static boolean option(String key) {
        try { return MODULE.flag(key); } catch (RuntimeException missing) { return true; }
    }

    static final class Module extends PortModule {
        Module() { super(NAME); }
        boolean flag(String key) { return bool(key); }
        String text(String key) { return mode(key); }
    }
}
