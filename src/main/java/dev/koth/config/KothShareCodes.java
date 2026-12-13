package dev.koth.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.koth.hud.KothHud;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Clipboard codes for a theme or a HUD layout: "KOTH-THEME-…" / "KOTH-HUD-…" (gzip + base64url of a small JSON).
 * Decoding never trusts the text: unknown fields are ignored and every number is clamped.
 */
public final class KothShareCodes {
    private static final int MAX_CODE = 8192;

    private KothShareCodes() {}

    public static String encode(String kind, JsonObject body) {
        body.addProperty("v", 1);
        try (var bytes = new ByteArrayOutputStream()) {
            try (var zip = new GZIPOutputStream(bytes)) { zip.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            return "KOTH-" + kind + "-" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /** The JSON inside a code of this kind, or null when the text is not one. */
    public static JsonObject decode(String kind, String text) {
        return decode(kind, text, MAX_CODE, 32 * 1024);
    }

    private static JsonObject decode(String kind, String text, int maxCode, int maxJson) {
        if (text == null) return null;
        String code = text.strip();
        String prefix = "KOTH-" + kind + "-";
        if (code.length() > maxCode || !code.toUpperCase(Locale.ROOT).startsWith(prefix)) return null;
        try {
            byte[] packed = Base64.getUrlDecoder().decode(code.substring(prefix.length()));
            try (var zip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
                byte[] json = zip.readNBytes(maxJson);
                var element = JsonParser.parseString(new String(json, StandardCharsets.UTF_8));
                return element.isJsonObject() ? element.getAsJsonObject() : null;
            }
        } catch (IOException | RuntimeException invalid) {
            return null;
        }
    }

    // ---- every GUI preference ---------------------------------------------------------------------

    /** "KOTH-GUI-…": all GUI preferences (see KothSettings.guiPreferences). */
    public static String gui(KothSettings settings) {
        return encode("GUI", settings.guiPreferences());
    }

    /**
     * The preferences in a "KOTH-GUI-…" code, or in plain JSON (an exported file pasted as text); null when the
     * clipboard holds neither.
     */
    public static JsonObject readGui(String text) {
        var coded = decode("GUI", text, 600_000, 4 * 1024 * 1024);
        if (coded != null) return coded;
        if (text == null || text.length() > 4 * 1024 * 1024) return null;
        String trimmed = text.strip();
        if (!trimmed.startsWith("{")) return null;
        try {
            var element = JsonParser.parseString(trimmed);
            return element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (RuntimeException invalid) {
            return null;
        }
    }

    // ---- theme ----------------------------------------------------------------------------------

    public static String theme(KothSettings.Preferences prefs) {
        var body = new JsonObject();
        body.addProperty("theme", prefs.dashboardTheme);
        body.addProperty("accent", prefs.dashboardAccent);
        body.addProperty("customAccent", prefs.customAccent);
        body.addProperty("glass", prefs.glassOpacity);
        body.addProperty("translucent", prefs.translucent);
        body.addProperty("frosted", prefs.frosted);
        body.addProperty("ambient", prefs.ambient);
        body.addProperty("classicSwitch", prefs.classicSwitch);
        var palette = new com.google.gson.JsonArray();
        prefs.customPalette.forEach(palette::add);
        body.add("customPalette", palette);
        body.addProperty("gradientWindow", prefs.gradientWindow);
        body.addProperty("gradientDirection", prefs.gradientDirection);
        body.addProperty("gradientStart", prefs.gradientStart);
        body.addProperty("gradientEnd", prefs.gradientEnd);
        body.addProperty("sidebarSide", prefs.sidebarSide);
        body.addProperty("ddTheme", prefs.dropdownTheme);
        body.addProperty("ddAccent", prefs.dropdownAccent);
        body.addProperty("ddCustomAccent", prefs.dropdownCustomAccent);
        body.addProperty("ddGlass", prefs.dropdownGlassOpacity);
        body.addProperty("ddGradient", prefs.dropdownGradient);
        body.addProperty("waveStyle", prefs.panelWaveStyle);
        body.addProperty("waveSpeed", prefs.panelWaveSpeed);
        body.addProperty("waveIntensity", prefs.panelWaveIntensity);
        body.addProperty("harmony", prefs.colorHarmony);
        body.addProperty("secondaryAccent", prefs.secondaryAccent);
        body.addProperty("gradientShift", prefs.gradientShift);
        body.addProperty("gradientShiftSpeed", prefs.gradientShiftSpeed);
        body.addProperty("borderGlow", prefs.borderGlow);
        body.addProperty("cornerRadius", prefs.panelCornerRadius);
        body.addProperty("breathingAccent", prefs.breathingAccent);
        return encode("THEME", body);
    }

    /** Applies a theme code. {@code known} says which theme ids exist; an unknown one keeps yours. */
    public static boolean applyTheme(KothSettings.Preferences prefs, String text, java.util.function.Predicate<String> known) {
        var body = decode("THEME", text);
        if (body == null) return false;
        try {
            if (body.has("theme") && known.test(body.get("theme").getAsString())) prefs.dashboardTheme = body.get("theme").getAsString();
            if (body.has("accent")) prefs.dashboardAccent = body.get("accent").getAsInt() | 0xFF000000;
            if (body.has("customAccent")) {
                int custom = body.get("customAccent").getAsInt();
                prefs.customAccent = custom == 0 ? 0 : custom | 0xFF000000;
            }
            if (body.has("glass")) prefs.glassOpacity = Math.clamp(body.get("glass").getAsInt(), 20, 90);
            if (body.has("translucent")) prefs.translucent = body.get("translucent").getAsBoolean();
            if (body.has("frosted")) prefs.frosted = body.get("frosted").getAsBoolean();
            if (body.has("ambient")) prefs.ambient = body.get("ambient").getAsBoolean();
            if (body.has("classicSwitch")) prefs.classicSwitch = body.get("classicSwitch").getAsBoolean();
            if (body.has("customPalette") && body.get("customPalette").getAsJsonArray().size() == 4) {
                var palette = new java.util.ArrayList<Integer>();
                for (var value : body.get("customPalette").getAsJsonArray()) palette.add(value.getAsInt() | 0xFF000000);
                prefs.customPalette = palette;
            }
            if (body.has("gradientWindow")) prefs.gradientWindow = body.get("gradientWindow").getAsBoolean();
            if (body.has("gradientDirection") && java.util.List.of("Vertical", "Horizontal", "Diagonal", "Reverse diagonal")
                .contains(body.get("gradientDirection").getAsString())) prefs.gradientDirection = body.get("gradientDirection").getAsString();
            if (body.has("gradientStart")) { int c = body.get("gradientStart").getAsInt(); prefs.gradientStart = c == 0 ? 0 : c | 0xFF000000; }
            if (body.has("gradientEnd")) { int c = body.get("gradientEnd").getAsInt(); prefs.gradientEnd = c == 0 ? 0 : c | 0xFF000000; }
            if (body.has("sidebarSide") && java.util.List.of("Left", "Right", "Top").contains(body.get("sidebarSide").getAsString()))
                prefs.sidebarSide = body.get("sidebarSide").getAsString();
            if (body.has("ddTheme") && known.test(body.get("ddTheme").getAsString())) prefs.dropdownTheme = body.get("ddTheme").getAsString();
            if (body.has("ddAccent")) prefs.dropdownAccent = body.get("ddAccent").getAsInt() | 0xFF000000;
            if (body.has("ddCustomAccent")) {
                int c = body.get("ddCustomAccent").getAsInt();
                prefs.dropdownCustomAccent = c == 0 ? 0 : c | 0xFF000000;
            }
            if (body.has("ddGlass")) prefs.dropdownGlassOpacity = Math.clamp(body.get("ddGlass").getAsInt(), 20, 95);
            if (body.has("ddGradient")) prefs.dropdownGradient = body.get("ddGradient").getAsBoolean();
            if (body.has("waveStyle") && dev.koth.ui.screen.KothPanelWaves.WAVE_STYLES.contains(body.get("waveStyle").getAsString()))
                prefs.panelWaveStyle = body.get("waveStyle").getAsString();
            if (body.has("waveSpeed")) prefs.panelWaveSpeed = Math.clamp(body.get("waveSpeed").getAsFloat(), .2f, 2.5f);
            if (body.has("waveIntensity")) prefs.panelWaveIntensity = Math.clamp(body.get("waveIntensity").getAsInt(), 0, 100);
            if (body.has("harmony") && dev.koth.ui.screen.KothPanelWaves.HARMONIES.contains(body.get("harmony").getAsString()))
                prefs.colorHarmony = body.get("harmony").getAsString();
            if (body.has("secondaryAccent")) {
                int sc = body.get("secondaryAccent").getAsInt();
                prefs.secondaryAccent = sc == 0 ? 0 : sc | 0xFF000000;
            }
            if (body.has("gradientShift")) prefs.gradientShift = body.get("gradientShift").getAsBoolean();
            if (body.has("gradientShiftSpeed")) prefs.gradientShiftSpeed = Math.clamp(body.get("gradientShiftSpeed").getAsFloat(), .2f, 2.5f);
            if (body.has("borderGlow")) prefs.borderGlow = Math.clamp(body.get("borderGlow").getAsInt(), 0, 100);
            if (body.has("cornerRadius")) prefs.panelCornerRadius = Math.clamp(body.get("cornerRadius").getAsInt(), 8, 22);
            if (body.has("breathingAccent")) prefs.breathingAccent = body.get("breathingAccent").getAsBoolean();
            return true;
        } catch (RuntimeException invalid) {
            return false;
        }
    }

    // ---- HUD layout -----------------------------------------------------------------------------

    public static String hud(KothSettings.Preferences prefs) {
        var body = new JsonObject();
        var widgets = new JsonObject();
        prefs.hud.forEach((widget, placement) -> widgets.add(widget.name(), placementJson(placement)));
        body.add("widgets", widgets);
        body.addProperty("opacity", prefs.hudOpacity);
        body.addProperty("compact", prefs.compactHud);
        return encode("HUD", body);
    }

    /** The placements inside a HUD code (only known widgets, values clamped), or null. */
    public static Map<KothHud.Widget, KothHud.Placement> readHud(String text, int[] opacity, boolean[] compact) {
        var body = decode("HUD", text);
        if (body == null || !body.has("widgets") || !body.get("widgets").isJsonObject()) return null;
        var result = new EnumMap<KothHud.Widget, KothHud.Placement>(KothHud.Widget.class);
        try {
            for (var entry : body.getAsJsonObject("widgets").entrySet()) {
                KothHud.Widget widget;
                try { widget = KothHud.Widget.valueOf(entry.getKey()); } catch (IllegalArgumentException unknown) { continue; }
                if (entry.getValue().isJsonObject()) result.put(widget, placement(entry.getValue().getAsJsonObject()));
            }
            if (body.has("opacity")) opacity[0] = Math.clamp(body.get("opacity").getAsInt(), 45, 100);
            if (body.has("compact")) compact[0] = body.get("compact").getAsBoolean();
        } catch (RuntimeException invalid) {
            return null;
        }
        return result.isEmpty() ? null : result;
    }

    public static JsonObject placementJson(KothHud.Placement placement) {
        var json = new JsonObject();
        json.addProperty("x", placement.x);
        json.addProperty("y", placement.y);
        json.addProperty("scale", placement.scale);
        json.addProperty("hidden", placement.hidden);
        return json;
    }

    public static KothHud.Placement placement(JsonObject json) {
        float x = json.has("x") ? json.get("x").getAsFloat() : .5f, y = json.has("y") ? json.get("y").getAsFloat() : .5f;
        var placement = new KothHud.Placement(Float.isFinite(x) ? Math.clamp(x, 0, 1) : .5f, Float.isFinite(y) ? Math.clamp(y, 0, 1) : .5f);
        float scale = json.has("scale") ? json.get("scale").getAsFloat() : 1f;
        placement.scale = Float.isFinite(scale) ? Math.clamp(scale, .60f, 1.65f) : 1f;
        placement.hidden = json.has("hidden") && json.get("hidden").getAsBoolean();
        return placement;
    }

    public static KothHud.Placement copy(KothHud.Placement placement) {
        var copy = new KothHud.Placement(placement.x, placement.y);
        copy.scale = placement.scale;
        copy.hidden = placement.hidden;
        return copy;
    }

    // ---- single-module settings share code ("KOTH-MOD-...") -------------------------------------

    /** Encodes a single module's current settings map as a compact clipboard share code. */
    public static String module(String moduleName, Map<String, com.google.gson.JsonElement> options) {
        var body = new JsonObject();
        body.addProperty("m", moduleName);
        var opts = new JsonObject();
        if (options != null) {
            options.forEach((k, v) -> {
                if (k != null && !k.startsWith("__") && v != null && !v.isJsonNull()) opts.add(k, v.deepCopy());
            });
        }
        body.add("o", opts);
        return encode("MOD", body);
    }

    /** Decoded single-module share payload (module name + options map), or null if invalid. */
    public record ModuleShare(String module, Map<String, com.google.gson.JsonElement> options) {}

    public static ModuleShare readModule(String text) {
        var body = decode("MOD", text);
        if (body == null || !body.has("m") || !body.has("o") || !body.get("o").isJsonObject()) return null;
        try {
            String name = body.get("m").getAsString();
            var opts = new java.util.LinkedHashMap<String, com.google.gson.JsonElement>();
            for (var entry : body.getAsJsonObject("o").entrySet()) {
                if (!entry.getKey().startsWith("__") && entry.getValue() != null && !entry.getValue().isJsonNull()) {
                    opts.put(entry.getKey(), entry.getValue());
                }
            }
            return new ModuleShare(name, opts);
        } catch (RuntimeException invalid) {
            return null;
        }
    }
}
