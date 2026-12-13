package dev.koth.module;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How obvious a module is to an anticheat, staff or anyone watching, from 1 (only changes what you
 * see) to 10 (impossible to miss). Each module has a base level and reasons in
 * assets/kothclient/module-ratings.json, plus adjustments that apply to its current settings.
 */
public final class KothBlatancy {
    public record Reason(String text, int change) {}
    public record Score(int level, String label, int color, String description, List<Reason> reasons) {}

    private record Adjust(String setting, String op, JsonElement value, int add, String why) {}
    private record Rating(int level, String description, String why, List<Adjust> adjust) {}

    private static final Map<String, Rating> RATINGS = load();

    private KothBlatancy() {}

    public static boolean rated(String module) { return RATINGS.containsKey(module); }

    /** A setting value that moves the level: {@code op} is "=", ">" or "<", {@code add} how much it moves it. */
    public record Rule(String setting, String op, JsonElement value, int add) {}

    /** The settings that change how obvious the module is (used to build Legit / Balanced / Blatant presets). */
    public static List<Rule> rules(String module) {
        var rating = RATINGS.get(module);
        if (rating == null) return List.of();
        List<Rule> rules = new ArrayList<>();
        for (var adjust : rating.adjust) rules.add(new Rule(adjust.setting, adjust.op, adjust.value, adjust.add));
        return List.copyOf(rules);
    }

    public static String description(String module) {
        var rating = RATINGS.get(module);
        return rating == null ? "" : rating.description;
    }

    /** The level for the module's current settings; cheap enough to call every frame. */
    public static Score score(String module) {
        var rating = RATINGS.get(module);
        if (rating == null) return new Score(1, label(1), color(1), "", List.of());
        List<Reason> reasons = new ArrayList<>();
        reasons.add(new Reason(rating.why, 0));
        int level = rating.level;
        for (var adjust : rating.adjust) {
            JsonElement current = KothRuntimeModules.settingValue(module, adjust.setting, adjust.value);
            if (!matches(adjust, current)) continue;
            level += adjust.add;
            reasons.add(new Reason(adjust.why, adjust.add));
        }
        level = Math.clamp(level, 1, 10);
        return new Score(level, label(level), color(level), rating.description, List.copyOf(reasons));
    }

    public static String label(int level) {
        if (level <= 2) return "Legit";
        if (level <= 4) return "Closet";
        if (level <= 6) return "Noticeable";
        if (level <= 8) return "Risky";
        return "Blatant";
    }

    /** Colour-blind safe risk colours (set from the GUI preference every frame the GUI is open). */
    public static volatile boolean colorblind;

    /** Muted green to red, readable on the dark dashboard; sky blue to vermilion when {@link #colorblind} is on. */
    public static int color(int level) {
        if (colorblind) return switch (Math.clamp(level, 1, 10)) {
            case 1, 2 -> 0xFF56B4E9;
            case 3, 4 -> 0xFFA9CDEB;
            case 5, 6 -> 0xFFF0E442;
            case 7, 8 -> 0xFFE69F00;
            default -> 0xFFE8642C;
        };
        return switch (Math.clamp(level, 1, 10)) {
            case 1, 2 -> 0xFF6FD39A;
            case 3, 4 -> 0xFFB5D46A;
            case 5, 6 -> 0xFFE8C65E;
            case 7, 8 -> 0xFFF0955A;
            default -> 0xFFF06A6A;
        };
    }

    private static boolean matches(Adjust adjust, JsonElement current) {
        if (current == null || current.isJsonNull()) return false;
        if (adjust.op.equals("=")) {
            if (!current.isJsonPrimitive()) return false;
            JsonPrimitive value = current.getAsJsonPrimitive(), wanted = adjust.value.getAsJsonPrimitive();
            if (wanted.isBoolean()) return value.isBoolean() ? value.getAsBoolean() == wanted.getAsBoolean()
                : Boolean.parseBoolean(value.getAsString()) == wanted.getAsBoolean();
            return value.getAsString().equalsIgnoreCase(wanted.getAsString());
        }
        // Ranges compare their upper end for ">" and their lower end for "<".
        double number;
        try {
            if (current.isJsonArray() && current.getAsJsonArray().size() == 2) {
                number = current.getAsJsonArray().get(adjust.op.equals(">") ? 1 : 0).getAsDouble();
            } else {
                number = current.getAsDouble();
            }
        } catch (RuntimeException notNumber) {
            return false;
        }
        double threshold = adjust.value.getAsDouble();
        return adjust.op.equals(">") ? number > threshold : number < threshold;
    }

    private static Map<String, Rating> load() {
        try (var stream = KothBlatancy.class.getResourceAsStream("/assets/kothclient/module-ratings.json")) {
            if (stream == null) return Map.of();
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, Rating> ratings = new HashMap<>();
            for (var entry : root.entrySet()) {
                JsonObject object = entry.getValue().getAsJsonObject();
                List<Adjust> adjust = new ArrayList<>();
                for (var item : object.getAsJsonArray("adjust")) {
                    JsonObject a = item.getAsJsonObject();
                    adjust.add(new Adjust(a.get("setting").getAsString(), a.get("op").getAsString(), a.get("value"),
                        a.get("add").getAsInt(), a.get("why").getAsString()));
                }
                ratings.put(entry.getKey(), new Rating(object.get("level").getAsInt(),
                    object.get("description").getAsString(), object.get("why").getAsString(), List.copyOf(adjust)));
            }
            return Map.copyOf(ratings);
        } catch (java.io.IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Cannot load module ratings", error);
            return Map.of();
        }
    }
}
