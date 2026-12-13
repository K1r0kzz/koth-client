package dev.koth.module;

import dev.koth.combat.PortModule;
import dev.koth.config.KothSettings;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;

/**
 * Performance (Client settings): an FPS limit while the game window is in the background, a cap on live
 * particles, and a quality preset for the KOTH interface (blur, glass, ambient light and animations).
 */
public final class KothPerformance {
    public static final String NAME = "Performance";
    private static final Module MODULE = new Module();
    private static String appliedPreset = "";

    private KothPerformance() {}

    public static void register(Consumer<PortModule> register) { register.accept(MODULE); }

    private static boolean active() {
        try { return MODULE.isEnabled(); } catch (RuntimeException notReady) { return false; }
    }

    /** FPS limit for an unfocused window, or -1 for none. */
    public static int unfocusedLimit() {
        if (!active()) return -1;
        var client = MinecraftClient.getInstance();
        if (client == null || client.isWindowFocused()) return -1;
        try {
            int limit = MODULE.whole("Unfocused FPS");
            return limit <= 0 ? -1 : limit;
        } catch (RuntimeException missing) { return -1; }
    }

    /** Most particles alive at once, or -1 for vanilla's own limits. */
    public static int particleCap() {
        if (!active()) return -1;
        try { return MODULE.whole("Particle Cap"); } catch (RuntimeException missing) { return -1; }
    }

    /** Every client tick: keeps the interface settings on the chosen preset ("Custom" leaves them alone). */
    public static void tick(KothSettings settings) {
        if (settings == null) return;
        String preset;
        try { preset = active() ? MODULE.choice("UI Quality") : "Custom"; } catch (RuntimeException missing) { preset = "Custom"; }
        if (preset.equals(appliedPreset)) return;
        appliedPreset = preset;
        var prefs = settings.preferences;
        switch (preset) {
            case "Low" -> { prefs.frosted = false; prefs.translucent = false; prefs.ambient = false; prefs.motion = false; }
            case "Balanced" -> { prefs.frosted = false; prefs.translucent = true; prefs.ambient = false; prefs.motion = true; }
            case "High" -> { prefs.frosted = true; prefs.translucent = true; prefs.ambient = true; prefs.motion = true; }
            default -> { return; }
        }
        settings.save();
    }

    static final class Module extends PortModule {
        Module() { super(NAME); }
        int whole(String key) { return integer(key); }
        String choice(String key) { return mode(key); }
    }
}
