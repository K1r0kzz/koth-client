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

import dev.koth.client.KothClient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Connects the dashboard to an already installed, supported module runtime. */
public final class KothModuleBackend {
    private static final Logger LOGGER = LoggerFactory.getLogger("KOTH modules");
    private static final Set<String> OWN_UI = Set.of(
        "GUISettings", "ShowHUD", "ThemeCustomizer", "Notifications", "Configs", "Friends",
        "License", "Panic", "SelfDestruct", "FakePay", "GamblingRigger"
    );
    private final Map<String, LiveModule> modules = new LinkedHashMap<>();
    /** Factory default of every editable option, by module and label (from the runtime's own defaults). */
    private final Map<String, Map<String, JsonElement>> defaults = new LinkedHashMap<>();
    private final Set<String> blatant = new java.util.HashSet<>();
    public boolean blatant(String name) { return blatant.contains(name); }
    private final Map<Object, String> instanceNames = new IdentityHashMap<>();
    private final Map<Object, SettingKey> keySettings = new IdentityHashMap<>();
    private final Map<String, String> aliases = new LinkedHashMap<>();
    private final Map<Object, List<Station>> stationOptions = new IdentityHashMap<>();
    private KothCatalog resolvedCatalog;
    private boolean present;
    private boolean reportedError;
    private Method readEnabled;
    private Method writeEnabled;
    private Method readKey;
    private Method writeKey;
    private Method readValue;
    private Method readType;
    private Method applyValue;
    private Method saveConfig;
    private Method readFriends, addFriend, removeFriend;

    private record LiveModule(Object source, Map<String, Object> settings, Set<String> editable) {}
    public record SettingKey(String module, String label) {}
    public record LiveState(Boolean enabled, Integer key, Map<String, JsonElement> options) {}
    public record Station(String key, String title) {}

    public void discover(KothCatalog catalog) {
        present = FabricLoader.getInstance().isModLoaded("kothengine");
        if (!present) return;
        try {
            Class<?> registry = Class.forName("dev.koth.engine.core.ModuleRegistry");
            Class<?> module = Class.forName("dev.koth.engine.core.Module");
            Class<?> setting = Class.forName("dev.koth.engine.config.ConfigSetting");
            Method name = module.getMethod("getName");
            Method displayName = module.getMethod("getCategory");
            Method hidden = module.getMethod("isHidden");
            Method page = module.getMethod("getPageType");
            Method readSettings = module.getMethod("getSettings");
            Method caution = null;
            try { caution = Class.forName("dev.koth.engine.utils.AutoYourUtils").getMethod("canPvpCrystal", module); }
            catch (ReflectiveOperationException unavailable) { LOGGER.warn("Could not read original blatant module labels", unavailable); }
            blatant.clear();
            Method settingName = setting.getMethod("getSettingName");
            Method settingHidden = setting.getMethod("isHiddenFromList");
            Method description = setting.getMethod("getDescription");
            readEnabled = module.getMethod("isEnabled");
            writeEnabled = module.getMethod("setEnabled", boolean.class);
            readKey = module.getMethod("getBindKey");
            writeKey = module.getMethod("setBindKey", int.class);
            readValue = setting.getMethod("getJsonValue");
            readType = setting.getMethod("getSettingType");
            applyValue = setting.getMethod("applyJsonValue", JsonElement.class);
            Class<?> autosave = Class.forName("dev.koth.engine.config.ModuleConfigAutosave");
            saveConfig = autosave.getMethod("updateFlag2");
            // Latency settings accept a custom value above their slider limit; raise the engine's limit before it loads values.
            for (Object live : (List<?>) registry.getMethod("getModules").invoke(null))
                KothLatencyLimits.raise(live, (List<?>) readSettings.invoke(live), settingName);
            autosave.getMethod("loadModuleConfig").invoke(null);
            Map<String, KothCatalog.Entry> entries = new LinkedHashMap<>();
            for (var entry : catalog.modules()) entries.put(normalize(entry.name()), entry);
            for (Object live : (List<?>) registry.getMethod("getModules").invoke(null)) {
                if (OWN_UI.contains(live.getClass().getSimpleName()) || (boolean) hidden.invoke(live)) continue;
                if (KothPvpCrystalEvents.legacy(live) || KothPvpCombat.legacy(live)) { writeEnabled.invoke(live, false); continue; }
                String sourceName = (String) name.invoke(live);
                String display = (String) displayName.invoke(live);
                if (display == null || display.isBlank() || display.equals("Unknown")) display = sourceName;
                String sourceId = normalize(sourceName);
                String displayId = normalize(display);
                String sourceCategory = ((Enum<?>)page.invoke(live)).name();
                if (sourceCategory.equals("BOTS") && !dev.koth.bots.BotSuite.allowed(live)) continue;
                if (sourceCategory.equals("BOTS")) display = dev.koth.bots.BotSuite.menuName(display);
                KothCatalog.Entry previous = entries.getOrDefault(displayId, entries.get(sourceId));
                String canonical = previous == null ? display : previous.name();
                if (KothImportedModules.has(canonical)) continue;
                if (caution != null && Boolean.TRUE.equals(caution.invoke(null, live))) blatant.add(canonical);
                aliases.putIfAbsent(sourceId, canonical);
                aliases.putIfAbsent(displayId, canonical);
                var bound = new LinkedHashMap<String, Object>();
                var controls = new ArrayList<List<JsonElement>>();
                var editable = new java.util.LinkedHashSet<String>();
                for (Object option : (List<?>) readSettings.invoke(live)) {
                    if ((boolean) settingHidden.invoke(option)) continue;
                    String label = (String) settingName.invoke(option);
                    if (label == null || label.isBlank() || bound.putIfAbsent(label, option) != null) continue;
                    var control = describe(option, label, (String) description.invoke(option), previous);
                    controls.add(control);
                    String kind = control.get(1).getAsString();
                    if (!kind.equals("action") && !kind.equals("readonly")) {
                        editable.add(label);
                        if (!kind.equals("key") && control.size() > 2 && !control.get(2).isJsonNull())
                            defaults.computeIfAbsent(canonical, ignored -> new LinkedHashMap<>()).put(label, control.get(2).deepCopy());
                    }
                    if (kind.equals("key")) keySettings.put(option, new SettingKey(canonical, label));
                }
                if (previous != null && dev.koth.module.visual.SusChunkGlass.NAME.equals(canonical)) {
                    // KOTH-only settings of the glass look, placed right after the engine's Alpha.
                    int at = controls.size();
                    for (int i = 0; i < controls.size(); i++) if (controls.get(i).get(0).getAsString().equals("Alpha")) at = i + 1;
                    for (var row : previous.settings()) {
                        String label = row.get(0).getAsString();
                        if (dev.koth.module.visual.SusChunkGlass.KEYS.contains(label) && !bound.containsKey(label)) controls.add(at++, row);
                    }
                }
                String section = previous == null ? category(sourceCategory) : previous.category();
                entries.put(normalize(canonical), new KothCatalog.Entry(canonical, section, previous == null ? "◈" : previous.icon(),
                    List.copyOf(controls), previous == null ? List.of() : previous.modes()));
                modules.put(canonical, new LiveModule(live, bound, editable));
                instanceNames.put(live, canonical);
            }
            if (!modules.isEmpty()) {
                List<KothCatalog.Entry> visible = entries.values().stream()
                    .sorted(Comparator.comparing(KothCatalog.Entry::name, String.CASE_INSENSITIVE_ORDER)).toList();
                resolvedCatalog = new KothCatalog(catalog.categories(), visible, catalog.themes());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            modules.clear();
            defaults.clear();
            blatant.clear();
            instanceNames.clear();
            keySettings.clear();
            aliases.clear();
            LOGGER.warn("The installed module runtime does not expose the expected registry", error);
        }
        discoverFriends();
    }

    public boolean present() { return present; }
    public KothCatalog catalog(KothCatalog fallback) { return resolvedCatalog == null ? fallback : resolvedCatalog; }
    public boolean has(String name) { return modules.containsKey(name); }
    public Object source(String name) { var module = modules.get(name); return module == null ? null : module.source(); }
    public String nameOf(Object module) { return instanceNames.get(module); }
    public String profileName(String name) { return has(name) ? name : aliases.getOrDefault(normalize(name), name); }
    public Set<String> names() { return modules.keySet(); }
    public SettingKey settingKey(Object setting) { return keySettings.get(setting); }

    private void discoverFriends() {
        try {
            Class<?> store = Class.forName("dev.koth.engine.config.FriendNameStore");
            addFriend = store.getMethod("addFriend", String.class);
            removeFriend = store.getMethod("removeFriend", String.class);
            store.getMethod("loadFriends").invoke(null);
            readFriends = store.getMethod("getFriendNames");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            LOGGER.debug("No compatible friend store in the module runtime", error);
        }
    }

    public List<String> friends(List<String> fallback) {
        if (readFriends == null) return fallback;
        try {
            var names = new ArrayList<String>();
            for (Object name : (List<?>)readFriends.invoke(null)) names.add((String)name);
            return names;
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
            return fallback;
        }
    }

    public void importFriends(KothSettings settings) {
        var prefs = settings.preferences;
        if (readFriends == null || prefs.friendsSyncedToRuntime) return;
        try {
            for (String name : prefs.friends) addFriend.invoke(null, name);
            prefs.friendsSyncedToRuntime = true;
            settings.save();
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
        }
    }

    public boolean setFriend(String name, boolean present, List<String> local) {
        Method action = present ? addFriend : removeFriend;
        if (readFriends != null) {
            try {
                if (!((boolean)action.invoke(null, name))) return false;
            } catch (ReflectiveOperationException | RuntimeException error) {
                report(error);
                return false;
            }
        }
        if (!present) return local.removeIf(name::equalsIgnoreCase) || readFriends != null;
        if (local.stream().noneMatch(name::equalsIgnoreCase)) return local.add(name);
        return readFriends != null;
    }

    public Map<String, LiveState> snapshot() {
        var copy = new LinkedHashMap<String, LiveState>();
        modules.forEach((name, module) -> {
            var options = new LinkedHashMap<String, JsonElement>();
            for (String setting : module.editable()) {
                JsonElement value = value(name, setting, JsonNull.INSTANCE);
                if (!value.isJsonNull()) options.put(setting, value.deepCopy());
            }
            copy.put(name, new LiveState(enabled(name), keyCode(name), options));
        });
        return copy;
    }

    /**
     * Restores a module's options from a config. Options the config leaves out go back to their factory default:
     * shared configs drop values that equal the default, so keeping the current value would mix two setups.
     * Returns the options that could not be set.
     */
    public List<String> restoreOptions(String name, LiveState saved) {
        if (saved.options() == null) return List.of();
        var failed = new ArrayList<String>();
        var factory = defaults.getOrDefault(name, Map.of());
        for (String key : modules.get(name).editable()) {
            JsonElement wanted = saved.options().get(key);
            if (wanted == null || wanted.isJsonNull()) wanted = factory.get(key);
            if (wanted == null || wanted.equals(value(name, key, JsonNull.INSTANCE))) continue;
            if (!apply(name, key, wanted)) failed.add(key);
        }
        return failed;
    }

    public String key(String name) {
        int code = keyCode(name);
        return code < 0 ? "" : keyLabel(code);
    }

    public int keyCode(String name) {
        try {
            return (int)readKey.invoke(modules.get(name).source());
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
            return -1;
        }
    }

    public static String keyLabel(int code) {
        if (code < 0) return "Unbound";
        if (code >= 1000) return "Mouse " + (code - 999);
        return net.minecraft.client.util.InputUtil.fromKeyCode(new net.minecraft.client.input.KeyInput(code, 0, 0)).getLocalizedText().getString();
    }

    public void setKey(String name, int code) {
        try {
            if (code != keyCode(name)) { writeKey.invoke(modules.get(name).source(), code); saveConfig.invoke(null); }
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
        }
    }

    public boolean enabled(String name) {
        try {
            return (boolean) readEnabled.invoke(modules.get(name).source());
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
            return false;
        }
    }

    public boolean setEnabled(String name, boolean value) {
        try {
            writeEnabled.invoke(modules.get(name).source(), value);
            if (enabled(name) != value) return false;
            saveConfig.invoke(null);
            return true;
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
            return false;
        }
    }

    public boolean hasSetting(String name, String key) { return modules.get(name).settings().containsKey(key); }

    public JsonElement value(String name, String key, JsonElement fallback) {
        Object setting = modules.get(name).settings().get(key);
        if (setting == null) return fallback;
        try {
            JsonElement value = decode(setting);
            return value.isJsonNull() ? fallback : value;
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
            return fallback;
        }
    }

    private JsonElement decode(Object setting) throws ReflectiveOperationException {
        JsonElement value = (JsonElement) readValue.invoke(setting);
        if (value == null || value.isJsonNull()) return JsonNull.INSTANCE;
        return switch (typeOf(setting)) {
            case "MINMAX" -> pair(value.getAsJsonObject().get("min"), value.getAsJsonObject().get("max"));
            case "COLOR" -> new JsonPrimitive(String.format(Locale.ROOT, "#%06X", value.getAsInt() & 0xFFFFFF));
            case "KEYBIND" -> new JsonPrimitive(Integer.toString(value.getAsInt()));
            default -> value;
        };
    }

    private List<JsonElement> describe(Object setting, String label, String description, KothCatalog.Entry previous) {
        JsonPrimitive text = new JsonPrimitive(KothCatalog.displayDescription(description));
        try {
            String type = typeOf(setting);
            String kind = switch (type) {
                case "BOOLEAN" -> "check";
                case "DOUBLE", "INTEGER" -> "number";
                case "MINMAX" -> "range";
                case "ENUM" -> "select";
                case "KEYBIND" -> "key";
                case "COLOR" -> "color";
                case "STRING" -> "text";
                case "ITEM_LIST" -> "items";
                case "RADIO" -> "station";
                case "BUTTON" -> "action";
                default -> "readonly";
            };
            if (kind.equals("action")) {
                String title = (String)setting.getClass().getMethod("getText").invoke(setting);
                return List.of(new JsonPrimitive(label), new JsonPrimitive(kind), JsonNull.INSTANCE, text,
                    new JsonPrimitive(title == null || title.isBlank() ? label : title));
            }
            JsonElement initial = decode(setting);
            if (!kind.equals("readonly") && !initial.isJsonNull()) {
                var row = new ArrayList<JsonElement>(List.of(new JsonPrimitive(label), new JsonPrimitive(kind),
                    defaultValue(setting, type, initial, previous, label, kind), text));
                switch (kind) {
                    case "number" -> addNumbers(row, setting, "getMinValue", "getMaxValue", "getStepSize");
                    case "range" -> addNumbers(row, setting, "getRangeMin", "getRangeMax", "getStep");
                    case "select" -> {
                        var values = new JsonArray();
                        for (Object value : (List<?>)setting.getClass().getMethod("getOptions").invoke(setting)) {
                            values.add((String)value);
                        }
                        row.add(values);
                    }
                    default -> { }
                }
                return List.copyOf(row);
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            LOGGER.debug("Could not read module setting {}", label, error);
        }
        return List.of(new JsonPrimitive(label), new JsonPrimitive("readonly"), JsonNull.INSTANCE, text);
    }

    private static JsonElement defaultValue(Object setting, String type, JsonElement initial, KothCatalog.Entry previous,
                                            String label, String kind) throws ReflectiveOperationException {
        // A loaded value is state, never a factory default. Prefer the runtime's
        // immutable defaults over both persisted state and older catalog metadata.
        JsonElement factory = switch (type) {
            case "BOOLEAN" -> new JsonPrimitive((boolean)setting.getClass().getMethod("isFlag3").invoke(setting));
            case "INTEGER" -> new JsonPrimitive(Math.clamp(number(setting, "getValue3").intValue(),
                number(setting, "getMinValue").intValue(), number(setting, "getMaxValue").intValue()));
            case "DOUBLE" -> new JsonPrimitive(Math.clamp(number(setting, "getAmount3").doubleValue(),
                number(setting, "getMinValue").doubleValue(), number(setting, "getMaxValue").doubleValue()));
            case "COLOR" -> new JsonPrimitive(String.format(Locale.ROOT, "#%06X",
                number(setting, "getDefaultColor").intValue() & 0xFFFFFF));
            case "KEYBIND" -> new JsonPrimitive(Integer.toString(number(setting, "getValue").intValue()));
            case "ENUM" -> new JsonPrimitive((String)setting.getClass().getMethod("getDefaultOption").invoke(setting));
            case "MINMAX" -> pair(new JsonPrimitive(number(setting, "getAmount2")), new JsonPrimitive(number(setting, "getAmount3")));
            default -> null;
        };
        if (factory != null) return factory;
        if (previous != null) for (List<JsonElement> row : previous.settings()) {
            if (row.get(0).getAsString().equals(label) && row.get(1).getAsString().equals(kind)) return row.get(2);
        }
        return initial;
    }

    private static void addNumbers(List<JsonElement> row, Object setting, String... methods) throws ReflectiveOperationException {
        for (String method : methods) {
            Number value = number(setting, method);
            if (method.equals("getRangeMax") || method.equals("getMaxValue")) value = KothLatencyLimits.sliderMax(setting, value);
            row.add(new JsonPrimitive(value));
        }
    }

    private static Number number(Object setting, String method) throws ReflectiveOperationException {
        return (Number)setting.getClass().getMethod(method).invoke(setting);
    }

    private static JsonArray pair(JsonElement first, JsonElement second) {
        var values = new JsonArray();
        values.add(first);
        values.add(second);
        return values;
    }

    private static String category(String source) {
        return switch (source) {
            case "COMBAT" -> "Combat";
            case "MOVEMENT" -> "Movement";
            case "DONUTSMP" -> "DonutSMP";
            case "BOTS" -> "Bots";
            case "VISUAL" -> "Visuals";
            case "NETWORK" -> "Network";
            case "SETTING", "CONFIGS", "THEME", "SOCIALS" -> "Client settings";
            default -> "Utilities";
        };
    }

    public boolean apply(String name, String key, JsonElement value) {
        Object setting = modules.get(name).settings().get(key);
        if (setting == null) return false;
        try {
            JsonElement encoded = switch (typeOf(setting)) {
                case "MINMAX" -> {
                    var bounds = new JsonObject();
                    bounds.add("min", value.getAsJsonArray().get(0));
                    bounds.add("max", value.getAsJsonArray().get(1));
                    yield bounds;
                }
                case "COLOR" -> new JsonPrimitive(((JsonElement)readValue.invoke(setting)).getAsInt() & 0xFF000000
                    | Integer.parseInt(value.getAsString().substring(1), 16));
                case "KEYBIND" -> new JsonPrimitive(KothKeyChord.key(value.getAsString()));
                case "ITEM_LIST" -> itemIds(value.getAsString());
                default -> value;
            };
            if (encoded == null) return false;
            Object outcome = applyValue.invoke(setting, encoded);
            boolean applied = outcome instanceof Enum<?> result
                && (result.name().equals("APPLIED") || result.name().equals("CLAMPED"));
            if (applied) saveConfig.invoke(null);
            return applied;
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
            return false;
        }
    }

    private String typeOf(Object setting) throws ReflectiveOperationException {
        return ((Enum<?>)readType.invoke(setting)).name();
    }

    private static JsonPrimitive itemIds(String text) {
        var ids = new java.util.LinkedHashSet<String>();
        for (String token : text.split(",")) {
            if (token.isBlank()) continue;
            var id = net.minecraft.util.Identifier.tryParse(token.trim());
            if (id == null || !net.minecraft.registry.Registries.ITEM.containsId(id)) return null;
            ids.add(id.toString());
        }
        return new JsonPrimitive(String.join(",", ids));
    }

    public boolean invokeAction(String name, String key) {
        Object setting = modules.get(name).settings().get(key);
        try {
            if (setting == null || !typeOf(setting).equals("BUTTON")) return false;
            setting.getClass().getMethod("updateAction").invoke(setting);
            return true;
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
            return false;
        }
    }

    public List<Station> stations(String name, String key) {
        Object setting = modules.get(name).settings().get(key);
        return setting == null ? List.of() : stationOptions.computeIfAbsent(setting, this::readStations);
    }

    private List<Station> readStations(Object setting) {
        try {
            var stations = new ArrayList<Station>();
            for (Object station : (List<?>)setting.getClass().getMethod("getStations").invoke(setting)) {
                var type = station.getClass();
                if (!(boolean)type.getMethod("hasUrl").invoke(station)) continue;
                String title = (String)type.getMethod("title").invoke(station);
                String id = (String)type.getMethod("key").invoke(station);
                stations.add(new Station(id, title.isBlank() ? id : title));
            }
            return List.copyOf(stations);
        } catch (ReflectiveOperationException | RuntimeException error) {
            report(error);
            return List.of();
        }
    }

    private static String normalize(String value) {
        return value.replaceAll("[^a-zA-Z0-9]", "").toLowerCase(Locale.ROOT);
    }

    private void report(Exception error) {
        if (reportedError) return;
        reportedError = true;
        LOGGER.warn("A module runtime operation failed", error);
    }
}
