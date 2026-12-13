package dev.koth.config;

import java.util.List;

/**
 * Adaptive accent: the interface accent follows the album art of the song playing in Spotify, or the menu
 * wallpaper, instead of the theme. The colour glides to the new one over about half a second, and without album
 * art (or with the Nebula wallpaper, which is painted from the accent) your own accent is used.
 */
public final class KothAdaptiveAccent {
    public static final String OFF = "Off", ALBUM = "Album art", WALLPAPER = "Wallpaper";
    public static final List<String> MODES = List.of(OFF, ALBUM, WALLPAPER);

    /** The colour on screen, per channel as floats so slow glides never stall on rounding. */
    private static final float[] shown = new float[3];
    private static boolean started;
    private static long shownAt;

    private KothAdaptiveAccent() {}

    // ---- accent animation: the accent keeps moving (red themes turn it on by themselves) ----------------------
    public static final String ANIM_OFF = "Off", SHIFT = "Color Shift", PULSE = "Pulse", RAINBOW = "Rainbow", SILK = "Dual-Tone Silk";
    public static final List<String> ANIMATIONS = List.of(ANIM_OFF, PULSE, SILK, SHIFT, RAINBOW);
    /** The theme's secondary accent, kept up to date by the theme engine; Dual-Tone Silk drifts towards it. */
    public static volatile int partner;

    public static String animation(KothSettings.Preferences prefs) {
        String mode = prefs.accentAnimation;
        return ANIMATIONS.contains(mode) ? mode : ANIM_OFF;
    }

    /**
     * The accent at this instant with the chosen animation applied. Color Shift sways the hue to both sides
     * (red drifts between crimson-pink and orange-red), Pulse breathes the brightness, Rainbow walks the whole wheel.
     */
    public static int animate(KothSettings.Preferences prefs, int color) {
        String mode = animation(prefs);
        if (mode.equals(ANIM_OFF)) return color;
        double t = System.nanoTime() / 1e9 * Math.clamp(prefs.accentAnimationSpeed, .2f, 3f);
        float[] hsb = java.awt.Color.RGBtoHSB(color >> 16 & 255, color >> 8 & 255, color & 255, null);
        float hue = hsb[0], saturation = hsb[1], brightness = hsb[2];
        switch (mode) {
            case SHIFT -> {
                hue += (float)(.05 * Math.sin(t * 1.5));
                brightness = Math.clamp(brightness * (float)(.93 + .07 * Math.sin(t * 2.2 + 1)), 0f, 1f);
            }
            case PULSE -> brightness = Math.clamp(brightness * (float)(.74 + .26 * (.5 + .5 * Math.sin(t * 2.4))), 0f, 1f);
            case SILK -> {
                // Very slow drift between the accent and the theme's secondary colour (never fully reaching it).
                int other = partner == 0 ? color : partner;
                float amount = (float)(.42 * (.5 - .5 * Math.cos(t * .55)));
                int r = Math.round((color >> 16 & 255) + ((other >> 16 & 255) - (color >> 16 & 255)) * amount);
                int g = Math.round((color >> 8 & 255) + ((other >> 8 & 255) - (color >> 8 & 255)) * amount);
                int b = Math.round((color & 255) + ((other & 255) - (color & 255)) * amount);
                return (color & 0xFF000000) | r << 16 | g << 8 | b;
            }
            case RAINBOW -> {
                hue += (float)(t * .07 % 1.0);
                saturation = Math.max(saturation, .55f);
                brightness = Math.max(brightness, .8f);
            }
            default -> { return color; }
        }
        hue = hue - (float)Math.floor(hue);
        return (color & 0xFF000000) | (java.awt.Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF);
    }

    public static String mode(KothSettings.Preferences prefs) {
        String mode = prefs.adaptiveAccent;
        return MODES.contains(mode) ? mode : OFF;
    }

    /** The accent to draw with, given the one you picked. Called many times a frame: cheap. */
    public static int apply(KothSettings.Preferences prefs, int chosen) {
        String mode = mode(prefs);
        if (mode.equals(OFF) && !started) return chosen;
        int target = target(mode, chosen);
        long now = System.nanoTime();
        float[] goal = {target >> 16 & 255, target >> 8 & 255, target & 255};
        if (!started) {
            System.arraycopy(goal, 0, shown, 0, 3);
            started = true;
        } else {
            double seconds = Math.min(.1, (now - shownAt) / 1e9);
            float step = (float) (1 - Math.exp(-9 * seconds));
            boolean arrived = true;
            for (int i = 0; i < 3; i++) {
                shown[i] += (goal[i] - shown[i]) * step;
                if (Math.abs(goal[i] - shown[i]) < .6f) shown[i] = goal[i];
                else arrived = false;
            }
            // Back on Off and arrived at your accent: stop gliding until the mode changes again.
            if (arrived && mode.equals(OFF)) started = false;
        }
        shownAt = now;
        return 0xFF000000 | Math.round(shown[0]) << 16 | Math.round(shown[1]) << 8 | Math.round(shown[2]);
    }

    private static int target(String mode, int chosen) {
        try {
            if (mode.equals(ALBUM)) {
                int cover = dev.koth.module.KothSpotifyBridge.coverAccent();
                return cover != 0 ? cover : chosen;
            }
            if (mode.equals(WALLPAPER)) {
                var wallpaper = dev.koth.ui.menu.KothWallpapers.current();
                if (wallpaper == dev.koth.ui.menu.KothWallpapers.Wallpaper.NEBULA) return chosen;
                return tame(wallpaper.palette(chosen)[2]);
            }
        } catch (RuntimeException | LinkageError unavailable) {
            // Fall back to your own accent.
        }
        return chosen;
    }

    /**
     * The most present vivid colour of an image (ARGB pixels), made readable as an accent; 0 when the image is
     * grey or too dark to have one.
     */
    public static int dominant(int[] pixels, int width, int height) {
        if (pixels == null || width < 1 || height < 1) return 0;
        final int bins = 24;
        double[] weight = new double[bins], red = new double[bins], green = new double[bins], blue = new double[bins];
        int stepX = Math.max(1, width / 48), stepY = Math.max(1, height / 48);
        float[] hsb = new float[3];
        for (int y = 0; y < height; y += stepY) {
            for (int x = 0; x < width; x += stepX) {
                int argb = pixels[y * width + x];
                int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
                java.awt.Color.RGBtoHSB(r, g, b, hsb);
                if (hsb[1] < .25f || hsb[2] < .22f) continue;
                double w = hsb[1] * hsb[2];
                int bin = Math.min(bins - 1, (int) (hsb[0] * bins));
                weight[bin] += w;
                red[bin] += r * w;
                green[bin] += g * w;
                blue[bin] += b * w;
            }
        }
        int best = -1;
        double total = 0;
        for (int i = 0; i < bins; i++) {
            total += weight[i];
            // Neighbouring hues count a little, so a colour split across two bins still wins.
            double score = weight[i] + .5 * (weight[(i + 1) % bins] + weight[(i + bins - 1) % bins]);
            double bestScore = best < 0 ? -1 : weight[best] + .5 * (weight[(best + 1) % bins] + weight[(best + bins - 1) % bins]);
            if (score > bestScore) best = i;
        }
        if (best < 0 || weight[best] <= 0 || total < 3) return 0;
        int r = (int) Math.round(red[best] / weight[best]), g = (int) Math.round(green[best] / weight[best]),
            b = (int) Math.round(blue[best] / weight[best]);
        return tame(0xFF000000 | r << 16 | g << 8 | b);
    }

    /** Keeps a colour vivid and light enough to read on the dark interface. */
    private static int tame(int argb) {
        float[] hsb = java.awt.Color.RGBtoHSB(argb >> 16 & 255, argb >> 8 & 255, argb & 255, null);
        float saturation = Math.clamp(hsb[1], .42f, .85f);
        float brightness = Math.clamp(hsb[2], .78f, .97f);
        return 0xFF000000 | java.awt.Color.HSBtoRGB(hsb[0], saturation, brightness) & 0xFFFFFF;
    }
}
