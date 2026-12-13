package dev.koth.ui.theme;

import dev.koth.config.KothAdaptiveAccent;
import dev.koth.config.KothSettings;
import dev.koth.render.KothPaint;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/**
 * The KOTH theme engine. A theme is four colours (accent, glow, background, surface); the engine turns them into
 * every colour the GUIs draw with (window shell, rows, hover, panels, text, hairlines), each dark surface carrying a
 * little of the theme so nothing is flat grey, shaped by the chosen surface material.
 *
 * <p>When the theme, accent or material changes, every one of those colours eases from what is on screen to the new
 * ones together (ease-out cubic, blended in OKLab so the in-between colours stay clean instead of going muddy). Each
 * GUI has its own {@link Channel}, so the Dashboard and Dropdown can wear different themes. Because panels are drawn
 * as tinted masks, a morph costs no texture work.
 */
public final class KothThemeEngine {
    public static final String MORPH = "Smooth Morph", RIPPLE = "Radial Ripple", SWEEP = "Diagonal Sweep";
    public static final List<String> TRANSITIONS = List.of(MORPH, RIPPLE, SWEEP);
    public static final String FROSTED = "Frosted Obsidian", VELVET = "Velvet Matte", OLED = "Obsidian OLED", SOFT = "Elevated Soft";
    public static final List<String> MATERIALS = List.of(FROSTED, VELVET, OLED, SOFT);

    /** One line about each material, for the settings. */
    public static String materialHint(String material) {
        return switch (material) {
            case VELVET -> "Near-opaque matte surfaces, the most contrast";
            case OLED -> "Deepest black with razor-thin borders";
            case SOFT -> "Lighter layered cards with softer depth";
            default -> "Balanced tinted glass with a top sheen";
        };
    }

    /** Every colour a GUI draws with, for one theme and material. */
    public record Look(int accent, int secondary, int base, int surface, int ambient, int ink, int muted,
                       int obsidian, int chrome, int rowFill, int rowHover, int panelFill, int level3, int hairline) {
        private int[] pack() {
            return new int[] {accent, secondary, base, surface, ambient, ink, muted, obsidian, chrome, rowFill, rowHover, panelFill, level3, hairline};
        }

        private static Look unpack(int[] v) {
            return new Look(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12], v[13]);
        }
    }

    /** The live colours of one GUI. */
    public static final class Channel {
        private int[] shown, from, target;
        private long started;
        private String key = "", material = "";
        private int keyBase, keySurface, keyAmbient, keyAccent;
        private int pointerX = Integer.MIN_VALUE, pointerY = Integer.MIN_VALUE;
        private long fxStarted;
        private String fxStyle = MORPH;
        private int fxX, fxY, fxColor;
        private float progress = 1;

        /** Where the last click was, in the GUI's own coordinates: ripples start there. */
        public void pointer(int x, int y) {
            pointerX = x;
            pointerY = y;
        }

        /** 0 .. 1 through the current morph (1 when settled). */
        public float progress() { return progress; }

        public boolean morphing() { return progress < 1; }

        /** The theme the colours are heading to. */
        public String key() { return key; }
    }

    public static final Channel DASHBOARD = new Channel(), DROPDOWN = new Channel();

    private KothThemeEngine() {}

    public static String transition(KothSettings.Preferences prefs) {
        return TRANSITIONS.contains(prefs.themeTransition) ? prefs.themeTransition : MORPH;
    }

    public static String material(KothSettings.Preferences prefs) {
        return MATERIALS.contains(prefs.themeMaterial) ? prefs.themeMaterial : FROSTED;
    }

    /**
     * This frame's colours for a GUI. {@code key} names the theme (a change starts a morph); the colours are the
     * theme's raw accent (already animated), glow, background, surface and ambient.
     */
    public static Look frame(Channel c, KothSettings.Preferences prefs, String key, int accent, int secondary, int base, int surface, int ambient) {
        String material = material(prefs);
        int[] goal = derive(material, accent, secondary, base, surface, ambient).pack();
        long now = System.nanoTime();
        if (c.shown == null) {
            c.shown = goal.clone();
            c.from = goal.clone();
            c.started = now - 10_000_000_000L;
        } else {
            boolean jump = !key.equals(c.key) || !material.equals(c.material) || base != c.keyBase || surface != c.keySurface
                || ambient != c.keyAmbient || distance(accent, c.keyAccent) > 54;
            if (jump) {
                c.from = c.shown.clone();
                c.started = now;
                c.fxStyle = transition(prefs);
            }
        }
        c.key = key;
        c.material = material;
        c.keyBase = base;
        c.keySurface = surface;
        c.keyAmbient = ambient;
        c.keyAccent = accent;
        c.target = goal;
        double duration = Math.clamp(prefs.themeMorphMs, 160, 900) * 1_000_000.0;
        double t = prefs.motion ? Math.clamp((now - c.started) / duration, 0, 1) : 1;
        c.progress = (float) t;
        if (t >= 1) {
            c.shown = goal;
        } else {
            float e = (float) (1 - Math.pow(1 - t, 3));
            int[] next = new int[goal.length];
            for (int i = 0; i < goal.length; i++) next[i] = blend(c.from[i], goal[i], e);
            c.shown = next;
        }
        KothAdaptiveAccent.partner = secondary;
        return Look.unpack(c.shown);
    }

    /** Plays the theme change effect (ripple from the last click, sweep or wash) in the new accent. */
    public static void celebrate(Channel c, int fallbackColor) {
        c.fxStarted = System.nanoTime();
        c.fxColor = c.target != null ? c.target[0] : fallbackColor;
        c.fxX = c.pointerX;
        c.fxY = c.pointerY;
    }

    /**
     * The look a theme settles on: surfaces are a neutral near-black carrying 3 - 8 % of the theme (chroma
     * harmony), with alphas and depth set by the material.
     */
    public static Look derive(String material, int accent, int secondary, int base, int surface, int ambient) {
        int tint = mix(base, accent, .07f);
        int surfaceTint = mix(surface, accent, .06f);
        int shellNeutral, rowNeutral, hoverNeutral, panelNeutral, levelNeutral;
        float shellMix, rowMix;
        int shellA, rowA, hoverA, panelA, levelA, hairA;
        switch (material) {
            case VELVET -> {
                shellNeutral = 0xFF0E0D12; rowNeutral = 0xFF16151B; hoverNeutral = 0xFF1F1E25; panelNeutral = 0xFF131218; levelNeutral = 0xFF1C1C26;
                shellMix = .34f; rowMix = .16f;
                shellA = 0xFA; rowA = 0xF0; hoverA = 0xF6; panelA = 0xFA; levelA = 0xFC; hairA = 0x1C;
            }
            case OLED -> {
                shellNeutral = 0xFF09090B; rowNeutral = 0xFF0F0F12; hoverNeutral = 0xFF17171B; panelNeutral = 0xFF0C0C0E; levelNeutral = 0xFF141419;
                shellMix = .14f; rowMix = .08f;
                shellA = 0xFC; rowA = 0xF4; hoverA = 0xF8; panelA = 0xFC; levelA = 0xFD; hairA = 0x1E;
            }
            case SOFT -> {
                shellNeutral = 0xFF131219; rowNeutral = 0xFF1D1C24; hoverNeutral = 0xFF27262F; panelNeutral = 0xFF18171E; levelNeutral = 0xFF22222E;
                shellMix = .40f; rowMix = .26f;
                shellA = 0xEC; rowA = 0xD6; hoverA = 0xE2; panelA = 0xEE; levelA = 0xF4; hairA = 0x18;
            }
            default -> {
                shellNeutral = 0xFF0C0B0F; rowNeutral = 0xFF141318; hoverNeutral = 0xFF1C1B21; panelNeutral = 0xFF121116; levelNeutral = 0xFF1B1C27;
                shellMix = .30f; rowMix = .18f;
                shellA = 0xF0; rowA = 0xC8; hoverA = 0xD8; panelA = 0xF0; levelA = 0xF6; hairA = 0x16;
            }
        }
        int obsidian = withAlpha(mix(shellNeutral, tint, shellMix), shellA);
        int chrome = 0xFF000000 | mix(mix(shellNeutral, 0xFF111015, .5f), tint, shellMix) & 0xFFFFFF;
        int rowFill = withAlpha(mix(rowNeutral, surfaceTint, rowMix), rowA);
        int rowHover = withAlpha(mix(hoverNeutral, mix(surface, accent, .12f), rowMix + .05f), hoverA);
        int panelFill = withAlpha(mix(panelNeutral, tint, shellMix), panelA);
        int level3 = withAlpha(mix(levelNeutral, surfaceTint, rowMix + .08f), levelA);
        int hairline = withAlpha(mix(0xFFFFFFFF, accent, .16f), hairA);
        int ink = mix(0xFFF3F2F6, accent, .035f);
        int muted = mix(0xFF8E8A98, accent, .12f);
        return new Look(accent, secondary, base, surface, ambient, ink, muted, obsidian, chrome, rowFill, rowHover, panelFill, level3, hairline);
    }

    /**
     * Draws the theme change itself over a GUI's frame: a ripple from the click (Radial Ripple), a diagonal band of
     * the new accent (Diagonal Sweep) or a faint wash (Smooth Morph). Nothing once the morph is over.
     */
    public static void drawTransition(Channel c, KothSettings.Preferences prefs, DrawContext g, KothPaint paint, int x, int y, int w, int h) {
        if (!prefs.motion || c.fxStarted == 0 || w < 4 || h < 4) return;
        String style = transition(prefs);
        double duration = Math.clamp(prefs.themeMorphMs, 160, 900) * 1_000_000.0 * 1.5;
        double t = (System.nanoTime() - c.fxStarted) / duration;
        if (t >= 1 || t < 0) return;
        float fade = (float) (1 - t);
        int color = c.fxColor;
        switch (style) {
            case RIPPLE -> {
                int ox = c.fxX == Integer.MIN_VALUE ? x + w / 2 : Math.clamp(c.fxX, x, x + w);
                int oy = c.fxY == Integer.MIN_VALUE ? y + h / 2 : Math.clamp(c.fxY, y, y + h);
                double far = Math.max(Math.max(Math.hypot(ox - x, oy - y), Math.hypot(x + w - ox, oy - y)),
                    Math.max(Math.hypot(ox - x, y + h - oy), Math.hypot(x + w - ox, y + h - oy)));
                double e = 1 - Math.pow(1 - t, 3);
                g.enableScissor(x, y, x + w, y + h);
                int d1 = (int) Math.round(far * 2.3 * e) + 8;
                paint.softGlow(g, ox, oy, Math.max(8, (int) (d1 * .9)), color, Math.round(46 * fade));
                paint.softRing(g, ox, oy, d1, color, Math.round(190 * fade));
                double t2 = Math.max(0, t - .14) / .86;
                if (t2 > 0) {
                    int d2 = (int) Math.round(far * 2.3 * (1 - Math.pow(1 - t2, 3))) + 8;
                    paint.softRing(g, ox, oy, d2, mix(color, 0xFFFFFFFF, .35f), (int) Math.round(90 * (1 - t2)));
                }
                g.disableScissor();
            }
            case SWEEP -> {
                double e = t < .5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
                float length = (float) Math.hypot(w, h);
                float dx = w / length, dy = h / length;
                g.enableScissor(x, y, x + w, y + h);
                var pose = g.getMatrices();
                pose.pushMatrix();
                try {
                    pose.translate(x + w / 2f, y + h / 2f);
                    pose.rotate((float) Math.atan2(-dx, dy));
                    int half = Math.round(length / 2f) + 4;
                    int center = Math.round(-half - 80 + (float) e * (length + 160));
                    int band = Math.max(40, Math.round(length * .11f));
                    int a = Math.round(120 * Math.min(1f, fade * 1.6f));
                    g.fillGradient(-half, center - band, half, center, color & 0xFFFFFF, a / 3 << 24 | color & 0xFFFFFF);
                    g.fillGradient(-half, center, half, center + band / 3, a / 3 << 24 | color & 0xFFFFFF, color & 0xFFFFFF);
                    g.fill(-half, center - 1, half, center + 1, a << 24 | mix(color, 0xFFFFFFFF, .45f) & 0xFFFFFF);
                    // Behind the band, a whisper of the new accent settling in.
                    if (center - band > -half) g.fill(-half, -half, half, center - band, Math.round(14 * fade) << 24 | color & 0xFFFFFF);
                } finally {
                    pose.popMatrix();
                    g.disableScissor();
                }
            }
            default -> {
                float bell = (float) (t < .25 ? t / .25 : (1 - t) / .75);
                g.enableScissor(x, y, x + w, y + h);
                paint.softGlow(g, x + w / 2, y, Math.max(w, h) * 2, color, Math.round(34 * bell));
                g.disableScissor();
            }
        }
    }

    /**
     * The Harmony generator: from one accent, a balanced palette in custom-palette order (accent, glow, background,
     * surface). The glow keeps the hue a little deeper, the background and surface are near-black carrying the hue.
     */
    public static int[] harmony(int accent) {
        float[] hsb = java.awt.Color.RGBtoHSB(accent >> 16 & 255, accent >> 8 & 255, accent & 255, null);
        float hue = hsb[0], saturation = hsb[1], brightness = Math.max(.55f, hsb[2]);
        int primary = java.awt.Color.HSBtoRGB(hue, saturation, brightness);
        int glow = java.awt.Color.HSBtoRGB((hue + .97f) % 1f, Math.min(1f, saturation * .9f + .05f), brightness * .52f);
        int background = java.awt.Color.HSBtoRGB(hue, Math.min(.5f, saturation * .55f), .065f);
        int surface = java.awt.Color.HSBtoRGB(hue, Math.min(.42f, saturation * .45f), .15f);
        return new int[] {primary, glow, background, surface};
    }

    // ---- colour maths ----

    private static int distance(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
    }

    private static int withAlpha(int color, int alpha) { return alpha << 24 | color & 0xFFFFFF; }

    private static int mix(int a, int b, float amount) { return KothPaint.mix(a, b, amount); }

    /** Blends two ARGB colours in OKLab (alpha linearly). */
    public static int blend(int a, int b, float amount) {
        if (a == b || amount <= 0) return a;
        if (amount >= 1) return b;
        float[] la = oklab(a), lb = oklab(b);
        float l = la[0] + (lb[0] - la[0]) * amount;
        float m = la[1] + (lb[1] - la[1]) * amount;
        float s = la[2] + (lb[2] - la[2]) * amount;
        int alpha = Math.round((a >>> 24) + ((b >>> 24) - (a >>> 24)) * amount);
        return alpha << 24 | rgb(l, m, s);
    }

    private static float[] oklab(int argb) {
        double r = linear((argb >> 16 & 255) / 255.0), g = linear((argb >> 8 & 255) / 255.0), b = linear((argb & 255) / 255.0);
        double l = Math.cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b);
        double m = Math.cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b);
        double s = Math.cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b);
        return new float[] {
            (float) (.2104542553 * l + .7936177850 * m - .0040720468 * s),
            (float) (1.9779984951 * l - 2.4285922050 * m + .4505937099 * s),
            (float) (.0259040371 * l + .7827717662 * m - .8086757660 * s)};
    }

    private static int rgb(float lightness, float a, float b) {
        double l = lightness + .3963377774 * a + .2158037573 * b;
        double m = lightness - .1055613458 * a - .0638541728 * b;
        double s = lightness - .0894841775 * a - 1.2914855480 * b;
        l = l * l * l;
        m = m * m * m;
        s = s * s * s;
        int red = channel(4.0767416621 * l - 3.3077115913 * m + .2309699292 * s);
        int green = channel(-1.2684380046 * l + 2.6097574011 * m - .3413193965 * s);
        int blue = channel(-.0041960863 * l - .7034186147 * m + 1.7076147010 * s);
        return red << 16 | green << 8 | blue;
    }

    private static double linear(double c) { return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4); }

    private static int channel(double linear) {
        double c = linear <= .0031308 ? 12.92 * linear : 1.055 * Math.pow(Math.max(0, linear), 1 / 2.4) - .055;
        return (int) Math.round(Math.clamp(c, 0, 1) * 255);
    }
}
