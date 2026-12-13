package dev.koth.ui;

import net.minecraft.client.MinecraftClient;

/**
 * One size for the KOTH interface on every screen. The menus and the HUD are drawn for a 1920x1080 window; on another
 * resolution everything grows or shrinks with the window, and the GUI scale option never changes it (that option only
 * resizes vanilla's own parts). On small windows the KOTH interface shrinks less than the window, so text stays readable.
 */
public final class KothUiScale {
    /** Smallest factor, for windows under 1080p (1366x768 gives this). */
    private static final float MIN = .8f;
    private static final float MAX = 4f;

    private KothUiScale() {}

    /** Size of the KOTH interface compared to a 1080p window: 1 at 1080p, 1.33 at 1440p, 2 at 4K, .8 at 720p. */
    public static float resolution() {
        var window = MinecraftClient.getInstance().getWindow();
        return resolution(window.getFramebufferWidth(), window.getFramebufferHeight());
    }

    public static float resolution(int framebufferWidth, int framebufferHeight) {
        if (framebufferWidth <= 0 || framebufferHeight <= 0) return 1f;
        float fit = Math.min(framebufferWidth / 1920f, framebufferHeight / 1080f);
        return Math.clamp(fit, MIN, MAX);
    }

    /**
     * Multiplier for something drawn in GUI coordinates and sized for GUI scale 2 at 1080p: keeps it the same size on
     * screen whatever the GUI scale, and grows it with the window like the rest of the KOTH interface.
     */
    public static float gui() {
        var window = MinecraftClient.getInstance().getWindow();
        double factor = Math.max(1, window.getScaleFactor());
        return (float)(2.0 / factor) * resolution();
    }
}
