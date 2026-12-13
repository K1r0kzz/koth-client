package dev.koth.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Legit / Balanced / Blatant presets for a module, built from the blatancy rules in module-ratings.json: every rule
 * names a setting and the values that make the module more (or less) obvious, so each preset moves exactly those
 * settings and leaves the rest of the module as you set it.
 * <ul>
 *   <li>Legit keeps every rule that raises the level off and turns on the ones that lower it, with some margin.</li>
 *   <li>Balanced is the module's defaults, pulled back just under any line the defaults cross.</li>
 *   <li>Blatant crosses every line that raises the level.</li>
 * </ul>
 */
public final class KothPresets {
    public enum Preset {
        LEGIT("Legit"), BALANCED("Balanced"), BLATANT("Blatant");

        public final String label;

        Preset(String label) { this.label = label; }
    }

    private KothPresets() {}

    /** True when the module has at least one setting a preset can move. */
    public static boolean available(String module, List<List<JsonElement>> options) {
        for (var rule : KothBlatancy.rules(module)) if (option(options, rule.setting()) != null) return true;
        return false;
    }

    /** The values the preset sets, by setting label; settings it does not touch are left out. */
    public static Map<String, JsonElement> values(String module, List<List<JsonElement>> options, Preset preset) {
        Map<String, List<KothBlatancy.Rule>> bySetting = new LinkedHashMap<>();
        for (var rule : KothBlatancy.rules(module)) {
            if (option(options, rule.setting()) == null) continue;
            bySetting.computeIfAbsent(rule.setting(), key -> new ArrayList<>()).add(rule);
        }
        Map<String, JsonElement> values = new LinkedHashMap<>();
        for (var entry : bySetting.entrySet()) {
            var option = option(options, entry.getKey());
            JsonElement value = switch (kind(option)) {
                case "check" -> check(option, entry.getValue(), preset);
                case "select" -> select(option, entry.getValue(), preset);
                case "number" -> number(option, entry.getValue(), preset, -1);
                case "range" -> range(option, entry.getValue(), preset);
                default -> null;
            };
            if (value != null) values.put(entry.getKey(), value);
        }
        return values;
    }

    /** The preset whose values all match the current settings, or null. */
    public static Preset current(String module, List<List<JsonElement>> options, Function<String, JsonElement> value) {
        for (var preset : Preset.values()) {
            var wanted = values(module, options, preset);
            if (wanted.isEmpty()) continue;
            boolean all = true;
            for (var entry : wanted.entrySet()) {
                if (!same(entry.getValue(), value.apply(entry.getKey()))) { all = false; break; }
            }
            if (all) return preset;
        }
        return null;
    }

    private static JsonElement check(List<JsonElement> option, List<KothBlatancy.Rule> rules, Preset preset) {
        boolean fallback = bool(option.get(2));
        if (preset == Preset.BALANCED) return new JsonPrimitive(fallback);
        // The strongest rule decides: on Legit avoid what raises the level, on Blatant take it.
        var rule = strongest(rules);
        boolean risky = bool(rule.value());
        boolean raises = rule.add() > 0;
        boolean want = preset == Preset.LEGIT ? (raises ? !risky : risky) : (raises ? risky : !risky);
        return new JsonPrimitive(want);
    }

    private static JsonElement select(List<JsonElement> option, List<KothBlatancy.Rule> rules, Preset preset) {
        if (option.size() < 5 || !option.get(4).isJsonArray()) return null;
        List<String> choices = new ArrayList<>();
        for (var choice : option.get(4).getAsJsonArray()) choices.add(choice.getAsString());
        String fallback = option.get(2).getAsString();
        if (preset == Preset.BALANCED) return new JsonPrimitive(fallback);
        // Score each choice by the rules it matches; Legit takes the lowest, Blatant the highest (default on ties).
        String best = fallback;
        int bestScore = score(fallback, rules);
        for (String choice : choices) {
            int score = score(choice, rules);
            if (preset == Preset.LEGIT ? score < bestScore : score > bestScore) { best = choice; bestScore = score; }
        }
        return new JsonPrimitive(best);
    }

    private static int score(String choice, List<KothBlatancy.Rule> rules) {
        int score = 0;
        for (var rule : rules) if (rule.op().equals("=") && rule.value().getAsString().equalsIgnoreCase(choice)) score += rule.add();
        return score;
    }

    /** {@code index} -1 is a plain number; 0 or 1 picks the end of a range. */
    private static JsonElement number(List<JsonElement> option, List<KothBlatancy.Rule> rules, Preset preset, int index) {
        double min, max, step, fallback;
        try {
            min = option.get(4).getAsDouble();
            max = option.get(5).getAsDouble();
            step = option.size() > 6 ? option.get(6).getAsDouble() : 0;
            fallback = index < 0 ? option.get(2).getAsDouble() : option.get(2).getAsJsonArray().get(index).getAsDouble();
        } catch (RuntimeException malformed) {
            return null;
        }
        double value = fallback;
        for (var rule : rules) {
            if (rule.op().equals("=")) continue;
            // A range compares its upper end for ">" and its lower end for "<".
            if (index == 0 && rule.op().equals(">") || index == 1 && rule.op().equals("<")) continue;
            double line = rule.value().getAsDouble();
            // "Above the line is risky" when the rule raises the level with ">" or lowers it with "<".
            boolean highRisky = rule.op().equals(">") == rule.add() > 0;
            value = switch (preset) {
                case LEGIT -> highRisky ? Math.min(value, line - (line - min) * .2) : Math.max(value, line + (max - line) * .2);
                case BALANCED -> highRisky ? Math.min(value, line) : Math.max(value, line);
                case BLATANT -> highRisky ? Math.max(value, line + (max - line) * .5) : Math.min(value, line - (line - min) * .5);
            };
        }
        value = Math.clamp(value, min, max);
        if (step > 0) value = Math.clamp(min + Math.round((value - min) / step) * step, min, max);
        // Rounded onto the step, a Legit or Balanced value may land back over the line; step it back.
        if (step > 0 && preset != Preset.BLATANT) {
            for (var rule : rules) {
                if (rule.op().equals("=")) continue;
                boolean highRisky = rule.op().equals(">") == rule.add() > 0;
                double line = rule.value().getAsDouble();
                boolean crosses = rule.add() > 0 && (rule.op().equals(">") ? value > line : value < line);
                if (crosses) value = Math.clamp(highRisky ? value - step : value + step, min, max);
            }
        }
        return new JsonPrimitive(tidy(value));
    }

    private static JsonElement range(List<JsonElement> option, List<KothBlatancy.Rule> rules, Preset preset) {
        JsonElement low = number(option, rules, preset, 0), high = number(option, rules, preset, 1);
        if (low == null || high == null) return null;
        double a = low.getAsDouble(), b = high.getAsDouble();
        JsonArray pair = new JsonArray();
        pair.add(new JsonPrimitive(tidy(Math.min(a, b))));
        pair.add(new JsonPrimitive(tidy(Math.max(a, b))));
        return pair;
    }

    private static KothBlatancy.Rule strongest(List<KothBlatancy.Rule> rules) {
        KothBlatancy.Rule best = rules.getFirst();
        for (var rule : rules) if (Math.abs(rule.add()) > Math.abs(best.add())) best = rule;
        return best;
    }

    private static List<JsonElement> option(List<List<JsonElement>> options, String label) {
        for (var option : options) {
            if (option.size() > 2 && option.getFirst().getAsString().equals(label)) return option;
        }
        return null;
    }

    private static String kind(List<JsonElement> option) {
        try { return option.get(1).getAsString(); } catch (RuntimeException unknown) { return ""; }
    }

    private static boolean bool(JsonElement value) {
        if (value == null || !value.isJsonPrimitive()) return false;
        var primitive = value.getAsJsonPrimitive();
        return primitive.isBoolean() ? primitive.getAsBoolean() : Boolean.parseBoolean(primitive.getAsString());
    }

    /** Whole numbers stay whole; others keep at most three decimals. */
    private static Number tidy(double value) {
        double rounded = Math.round(value * 1000) / 1000.0;
        if (rounded == Math.rint(rounded) && Math.abs(rounded) < 1e9) return (long) rounded;
        return rounded;
    }

    private static boolean same(JsonElement a, JsonElement b) {
        if (a == null || b == null) return false;
        if (a.isJsonPrimitive() && b.isJsonPrimitive()) {
            var x = a.getAsJsonPrimitive();
            var y = b.getAsJsonPrimitive();
            if (x.isNumber() || y.isNumber()) {
                try { return Math.abs(x.getAsDouble() - y.getAsDouble()) < 1e-6; } catch (RuntimeException notNumber) { return false; }
            }
            if (x.isBoolean() || y.isBoolean()) return bool(x) == bool(y);
            return x.getAsString().equalsIgnoreCase(y.getAsString());
        }
        if (a.isJsonArray() && b.isJsonArray() && a.getAsJsonArray().size() == b.getAsJsonArray().size()) {
            for (int i = 0; i < a.getAsJsonArray().size(); i++) {
                if (!same(a.getAsJsonArray().get(i), b.getAsJsonArray().get(i))) return false;
            }
            return true;
        }
        return a.equals(b);
    }
}
