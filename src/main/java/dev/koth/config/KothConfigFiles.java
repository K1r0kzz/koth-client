package dev.koth.config;

import dev.koth.client.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.Map;

/** Portable profiles. Reading and validation never change the running client. */
public final class KothConfigFiles {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    public record Imported(String name, KothSettings.Profile profile) {}

    public static Imported read(Path file) throws IOException {
        if (Files.size(file) > MAX_BYTES) throw new IOException("Config is larger than 8 MB");
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file));
            if (!parsed.isJsonObject()) throw new IllegalArgumentException("Expected a JSON object");
            JsonObject root = parsed.getAsJsonObject();
            String name = file.getFileName().toString().replaceFirst("(?i)\\.json$", "");
            JsonObject profile = root;
            if (root.has("format")) {
                if (!"koth-config".equals(root.get("format").getAsString()) || root.get("version").getAsInt() != 1)
                    throw new IllegalArgumentException("Unsupported config format or version");
                if (root.has("name")) name = root.get("name").getAsString();
                profile = root.getAsJsonObject("profile");
            }
            if (profile == null || !profile.has("modules") || !profile.has("theme") || !profile.has("accent"))
                throw new IllegalArgumentException("This is not a KOTH profile");
            validateTree(profile, 0);
            validateStates(profile.get("modules"), false);
            if (profile.has("runtimeModules")) validateStates(profile.get("runtimeModules"), true);
            if (!profile.get("theme").isJsonPrimitive() || !profile.get("theme").getAsJsonPrimitive().isString())
                throw new IllegalArgumentException("Invalid theme");
            var decoded = JSON.fromJson(profile, KothSettings.Profile.class);
            if (decoded.opacity() < 0 || decoded.opacity() > 100) throw new IllegalArgumentException("Invalid glass opacity");
            if (decoded.hud() != null) for (var placement : decoded.hud().values()) {
                if (placement == null || !Float.isFinite(placement.x) || !Float.isFinite(placement.y)
                    || !Float.isFinite(placement.scale) || placement.scale <= 0 || placement.scale > 10)
                    throw new IllegalArgumentException("Invalid HUD placement");
            }
            return new Imported(cleanName(name), decoded);
        } catch (RuntimeException error) {
            throw new IOException("Invalid config: " + error.getMessage(), error);
        }
    }

    private static void validateStates(JsonElement value, boolean runtime) {
        if (value == null || value.isJsonNull()) return;
        for (var entry : value.getAsJsonObject().entrySet()) {
            JsonObject state = entry.getValue().getAsJsonObject();
            for (String key : runtime ? new String[]{"enabled"} : new String[]{"enabled", "favorite", "explicitlySet"}) {
                if (state.has(key) && !state.get(key).isJsonNull()
                    && (!state.get(key).isJsonPrimitive() || !state.getAsJsonPrimitive(key).isBoolean()))
                    throw new IllegalArgumentException("Invalid boolean in " + entry.getKey());
            }
            if (state.has("options") && !state.get("options").isJsonObject())
                throw new IllegalArgumentException("Invalid settings in " + entry.getKey());
            if (state.has("key") && !state.get("key").isJsonNull()) {
                var key = state.getAsJsonPrimitive("key");
                if (!key.isNumber() || key.getAsDouble() != key.getAsInt())
                    throw new IllegalArgumentException("Invalid keybind in " + entry.getKey());
            }
        }
    }

    private static void validateTree(JsonElement value, int depth) {
        if (depth > 32) throw new IllegalArgumentException("Config nesting is too deep");
        if (value.isJsonObject()) for (var entry : value.getAsJsonObject().entrySet()) validateTree(entry.getValue(), depth + 1);
        else if (value.isJsonArray()) for (var child : value.getAsJsonArray()) validateTree(child, depth + 1);
        else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && !Double.isFinite(value.getAsDouble()))
            throw new IllegalArgumentException("Non-finite number");
    }

    public static String cleanName(String name) {
        String result = name.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]", " ").trim();
        if (result.isEmpty()) result = "Imported config";
        return result.substring(0, Math.min(32, result.length()));
    }

    /**
     * Checks an imported profile against this client. A setting with the wrong type or out of range is dropped
     * (the module uses its default for it) instead of rejecting the whole config: configs from other versions
     * should still load every module they can. Returns the dropped settings as "Module / Setting".
     */
    public static java.util.List<String> validateOptions(KothSettings.Profile incoming, KothSettings.Profile current) {
        var dropped = new java.util.ArrayList<String>();
        if (incoming.modules() != null) {
            incoming.modules().values().removeIf(java.util.Objects::isNull);
            for (var entry : incoming.modules().entrySet()) {
                var known = current.modules().get(entry.getKey());
                if (known != null && entry.getValue().options != null && !KothPvpCombat.legacyState(entry.getKey(),entry.getValue()))
                    compareOptions(entry.getKey(), entry.getValue().options, known.options, dropped);
            }
        }
        if (incoming.runtimeModules() != null) {
            incoming.runtimeModules().values().removeIf(java.util.Objects::isNull);
            for (var entry : incoming.runtimeModules().entrySet()) {
                var known = current.runtimeModules().get(entry.getKey());
                if (known != null && entry.getValue().options() != null)
                    compareOptions(entry.getKey(), entry.getValue().options(), known.options(), dropped);
            }
        }
        for (var module : KothRuntimeModules.catalog(KothCatalog.read()).modules()) {
            var ui = incoming.modules() == null ? null : incoming.modules().get(module.name());
            var live = incoming.runtimeModules() == null ? null : incoming.runtimeModules().get(module.name());
            if (KothPvpCombat.legacyState(module.name(),ui)) continue;
            for (var row : module.settings()) {
                String label = row.get(0).getAsString();
                if (ui != null && ui.options != null && ui.options.containsKey(label) && !validControl(module.name(), row, ui.options.get(label))) {
                    ui.options.remove(label); dropped.add(module.name() + " / " + label);
                }
                if (live != null && live.options() != null && live.options().containsKey(label) && !validControl(module.name(), row, live.options().get(label))) {
                    live.options().remove(label); dropped.add(module.name() + " / " + label);
                }
            }
        }
        return dropped;
    }

    private static boolean validControl(String module, java.util.List<JsonElement> row, JsonElement value) {
        try { validateControl(module, row, value); return true; }
        catch (IOException | RuntimeException invalid) { return false; }
    }

    private static void validateControl(String module, java.util.List<JsonElement> row, JsonElement value) throws IOException {
        if (value == null || value.isJsonNull()) throw new IOException("Empty setting: " + module + " / " + row.get(0).getAsString());
        String kind = row.get(1).getAsString();
        boolean valid = switch (kind) {
            case "select" -> row.get(4).getAsJsonArray().contains(value);
            case "multi" -> value.isJsonArray() && value.getAsJsonArray().asList().stream().allMatch(option -> row.get(4).getAsJsonArray().contains(option))
                && value.getAsJsonArray().asList().stream().distinct().count() == value.getAsJsonArray().size();
            case "color" -> value.isJsonPrimitive() && value.getAsString().matches(
                KothPvpCrystalEvents.owns(module) ? "#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?" : "#[0-9a-fA-F]{6}");
            case "number" -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
                && value.getAsDouble() >= row.get(4).getAsDouble() && value.getAsDouble() <= row.get(5).getAsDouble();
            case "range" -> value.isJsonArray() && value.getAsJsonArray().size() == 2
                && value.getAsJsonArray().get(0).getAsDouble() >= row.get(4).getAsDouble()
                && value.getAsJsonArray().get(1).getAsDouble() <= row.get(5).getAsDouble()
                && value.getAsJsonArray().get(0).getAsDouble() <= value.getAsJsonArray().get(1).getAsDouble();
            default -> true;
        };
        if (!valid) throw new IOException("Invalid setting value: " + module + " / " + row.get(0).getAsString());
    }

    private static void compareOptions(String module, Map<String, JsonElement> incoming, Map<String, JsonElement> current,
                                       java.util.List<String> dropped) {
        if (current == null) return;
        var entries = incoming.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            JsonElement known = current.get(entry.getKey()), value = entry.getValue();
            if (known == null || known.isJsonNull()) continue;
            if (!sameShape(known, value)) { entries.remove(); dropped.add(module + " / " + entry.getKey()); }
        }
    }

    private static boolean sameShape(JsonElement known, JsonElement value) {
        if (value == null || value.isJsonNull()) return false;
        if (known.isJsonPrimitive() && value.isJsonPrimitive()) {
            var a = known.getAsJsonPrimitive(); var b = value.getAsJsonPrimitive();
            return a.isBoolean() == b.isBoolean() && a.isNumber() == b.isNumber() && a.isString() == b.isString();
        }
        if (known.isJsonArray() && value.isJsonArray()) {
            var a = known.getAsJsonArray(); var b = value.getAsJsonArray();
            // Item lists can have different lengths; numeric pairs must remain pairs.
            boolean pair = a.size() == 2 && a.get(0).isJsonPrimitive() && a.get(0).getAsJsonPrimitive().isNumber();
            if (pair && b.size() != 2) return false;
            for (var item : b) if (!a.isEmpty() && !sameShape(a.get(0), item)) return false;
            return true;
        }
        return known.isJsonObject() && value.isJsonObject();
    }

    public static String uniqueName(String name, Map<String, ?> existing) {
        String base = cleanName(name), candidate = base;
        for (int i = 2; existing.containsKey(candidate); i++) {
            String suffix = " (" + i + ")";
            candidate = base.substring(0, Math.min(base.length(), 32 - suffix.length())) + suffix;
        }
        return candidate;
    }

    public static void write(Path file, String name, KothSettings.Profile profile) throws IOException {
        var root = new JsonObject();
        root.addProperty("format", "koth-config"); root.addProperty("version", 1);
        root.addProperty("name", cleanName(name)); root.add("profile", JSON.toJsonTree(profile));
        Path target = file.toAbsolutePath();
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), "koth-export-", ".tmp");
        try {
            Files.writeString(temp, JSON.toJson(root));
            try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
}
