package dev.koth.ui;

import dev.koth.config.KothSettings;

/**
 * FPS guard for the KOTH GUIs: when the frame rate stays under the chosen threshold for two seconds, the heavy
 * effects (world blur, liquid glass, particles, ambient glows) switch off until the GUI is closed. They do not come
 * back while it stays open, because turning them back on would only bring the frame rate down again.
 */
public final class KothFpsGuard {
    private static final long LOW_FOR_NS = 2_000_000_000L;

    private static long lowSince;
    private static boolean throttled;
    private static boolean announced;

    private KothFpsGuard() {}

    /** Call when a GUI opens: every GUI session starts with the full effects. */
    public static void reset() {
        lowSince = 0;
        throttled = false;
        announced = false;
    }

    /** Call once per GUI frame with the current FPS; returns true while heavy effects should stay off. */
    public static boolean update(KothSettings settings, int fps) {
        var prefs = settings.preferences;
        if (!prefs.fpsGuard) {
            lowSince = 0;
            throttled = false;
            return false;
        }
        if (throttled) return true;
        long now = System.nanoTime();
        if (fps > 0 && fps < Math.clamp(prefs.fpsGuardThreshold, 20, 240)) {
            if (lowSince == 0) lowSince = now;
            else if (now - lowSince >= LOW_FOR_NS) {
                throttled = true;
                if (!announced) {
                    announced = true;
                    settings.notices.add("fps-guard", "FPS guard: blur, particles and glows paused (under "
                        + prefs.fpsGuardThreshold + " FPS)", false);
                }
            }
        } else {
            lowSince = 0;
        }
        return throttled;
    }

    /** True while the guard has the heavy effects switched off. */
    public static boolean throttled() {
        return throttled;
    }
}
