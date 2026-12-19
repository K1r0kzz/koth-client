package dev.koth.render;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Three colours that belong together: {@code main} carries the effect, {@code second} gives it depth, {@code light} is
 * its highlight. Every visual with a "Colorway" setting offers the same list ({@link #NAMES}), so a hand aura, a burst of
 * particles and the HUD can match. "Theme" follows the client's accent, "Custom" takes the module's own three colours.
 * Colours are mixed in OKLab, so there is no grey or muddy middle between two of them.
 */
public record Colorway(int main, int second, int light) {
    public static final String THEME = "Theme", CUSTOM = "Custom", DEFAULT = "KOTH";
    private static final Map<String, Colorway> PRESETS = new LinkedHashMap<>();
    static {
        PRESETS.put("KOTH", new Colorway(0xFF8E45F7, 0xFF5A2BD8, 0xFFDCC9FF));
        PRESETS.put("Ocean", new Colorway(0xFF2F8CFF, 0xFF12B5BE, 0xFFC8F1FF));
        PRESETS.put("Sunset", new Colorway(0xFFFF6B4A, 0xFFD9357F, 0xFFFFD398));
        PRESETS.put("Mint", new Colorway(0xFF2FD69B, 0xFF1796AC, 0xFFD2FFE7));
        PRESETS.put("Rose", new Colorway(0xFFFF5C93, 0xFFA94ADB, 0xFFFFD8E5));
        PRESETS.put("Gold", new Colorway(0xFFF2B23C, 0xFFD2602B, 0xFFFFF0C6));
        PRESETS.put("Ice", new Colorway(0xFF8FC7FF, 0xFF6379EE, 0xFFF3FAFF));
        PRESETS.put("Crimson", new Colorway(0xFFE5263F, 0xFF8C1440, 0xFFFFB7A0));
        PRESETS.put("Mono", new Colorway(0xFFD9DCE3, 0xFF838896, 0xFFFFFFFF));
    }
    /** The options of a "Colorway" setting, in menu order. */
    public static final List<String> NAMES = names();

    private static List<String> names() {
        var names = new java.util.ArrayList<String>();
        names.add(THEME);
        names.addAll(PRESETS.keySet());
        names.add(CUSTOM);
        return List.copyOf(names);
    }

    private static int themeAccent;
    private static Colorway theme;

    /** The colorway of the client's accent. */
    public static Colorway theme() {
        int accent = dev.koth.client.KothClient.accent() | 0xFF000000;
        if (theme == null || themeAccent != accent) {
            theme = from(accent);
            themeAccent = accent;
        }
        return theme;
    }

    /** A colorway built around one colour. */
    public static Colorway from(int colour) {
        float[] lab = lab(colour);
        double chroma = Math.hypot(lab[1], lab[2]), hue = Math.atan2(lab[2], lab[1]);
        int second = fromLab(lab[0] * 0.74f, chroma * 0.95, hue - Math.toRadians(14));
        int light = fromLab(Math.min(0.96f, lab[0] + (1 - lab[0]) * 0.68f), chroma * 0.38, hue + Math.toRadians(6));
        return new Colorway(colour | 0xFF000000, second, light);
    }

    /** The colorway called {@code name}; {@code custom} supplies the colours of "Custom". */
    public static Colorway of(String name, java.util.function.Supplier<Colorway> custom) {
        if (CUSTOM.equals(name)) return custom.get();
        Colorway preset = PRESETS.get(name);
        return preset == null ? theme() : preset;
    }

    /** Opaque colour at {@code phase} (any number; 1 is a whole turn) of the loop main, second, light, main. */
    public int at(float phase) {
        float t = (phase - (float)Math.floor(phase)) * 3;
        if (t < 1) return mix(main, second, t);
        return t < 2 ? mix(second, light, t - 1) : mix(light, main, t - 2);
    }

    /** Opaque colour on the ramp second (0), main (0.5), light (1). */
    public int ramp(float t) {
        t = Math.clamp(t, 0, 1);
        return t < 0.5f ? mix(second, main, t * 2) : mix(main, light, t * 2 - 1);
    }

    public static int alpha(int argb, float alpha) {
        return argb & 0xFFFFFF | Math.round(Math.clamp(alpha, 0, 1) * 255) << 24;
    }

    /** Opaque mix of two colours in OKLab. */
    public static int mix(int from, int to, float t) {
        if (t <= 0 || (from & 0xFFFFFF) == (to & 0xFFFFFF)) return from | 0xFF000000;
        if (t >= 1) return to | 0xFF000000;
        float[] a = lab(from), b = lab(to);
        return rgb(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t);
    }

    private static final float[] LINEAR = new float[256];
    static {
        for (int i = 0; i < 256; i++) {
            double c = i / 255.0;
            LINEAR[i] = (float)(c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4));
        }
    }

    private static float[] lab(int rgb) {
        float r = LINEAR[rgb >> 16 & 255], g = LINEAR[rgb >> 8 & 255], b = LINEAR[rgb & 255];
        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
        double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
        double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        return new float[]{(float)(0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s),
            (float)(1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s),
            (float)(0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s)};
    }

    private static int fromLab(float lightness, double chroma, double hue) {
        return rgb(lightness, (float)(Math.cos(hue) * chroma), (float)(Math.sin(hue) * chroma));
    }

    private static int rgb(float lightness, float a, float b) {
        double l = lightness + 0.3963377774 * a + 0.2158037573 * b;
        double m = lightness - 0.1055613458 * a - 0.0638541728 * b;
        double s = lightness - 0.0894841775 * a - 1.2914855480 * b;
        l *= l * l;
        m *= m * m;
        s *= s * s;
        return 0xFF000000 | channel(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s) << 16
            | channel(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s) << 8
            | channel(-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s);
    }

    private static int channel(double linear) {
        double c = Math.clamp(linear, 0.0, 1.0);
        return (int)Math.round(255 * (c <= 0.0031308 ? c * 12.92 : 1.055 * Math.pow(c, 1 / 2.4) - 0.055));
    }
}
