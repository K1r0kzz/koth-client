package dev.koth.addon.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.config.KothCatalog;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.combat.KothPvpCombat;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.module.setting.Setting;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import org.slf4j.LoggerFactory;

/** Visuales portados: arranca lo que necesitan y los muestra en el menú de KOTH. */
public final class KothPortedVisuals {
    /** Ajustes puros del cliente KOTH, no son visuales. */
    private static final List<String> HIDDEN = List.of("interface", "motion", "sound", "nick_hider", "roles");
    /** Settings of the sounds that were taken out, as module/setting. */
    private static final java.util.Set<String> SILENT = java.util.Set.of("knives/sounds", "knives/attack_sounds", "knives/volume",
        "skins_3d/uwu_voice", "skins_3d/uwu_volume", "custom_crosshair/sound", "custom_crosshair/volume",
        "weather/sound", "weather/volume", "afterglow/sound");
    private static final Map<String, Module> modules = new LinkedHashMap<>();
    private static final Map<Module, Map<String, Setting<?>>> rows = new LinkedHashMap<>();
    private static boolean started;

    private KothPortedVisuals() {}

    public static void init() {
        if (started) return;
        started = true;
        step("fonts", dev.koth.visuals.render.FontManager::load);
        step("theme", dev.koth.visuals.packages.client.theme.Theme::snap);
        step("crosshair", dev.koth.visuals.packages.client.crosshair.Crosshair::init);
        step("target esp", dev.koth.visuals.render.targetesp.TargetEspRenderer::init);
        step("esp", dev.koth.visuals.render.esp.EspRenderer::init);
        step("freelook", () -> ModuleManager.FREELOOK.init());
        step("fullbright", dev.koth.visuals.render.fullbright.FullbrightEngine::init);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            dev.koth.visuals.packages.client.cute.CuteWorld.tick(client);
            dev.koth.visuals.packages.client.runtime.PerfStats.tick(client);
            dev.koth.visuals.packages.client.sword.SwingController.tick(client);
            dev.koth.visuals.module.impl.cosmetics.skins3d.SpiderMask.tick(client);
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> dev.koth.visuals.packages.client.radiance.RadianceRenderer.drawWorldMask());
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(dev.koth.visuals.module.impl.cosmetics.skins3d.SpiderMaskRenderer::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            dev.koth.visuals.packages.client.skins.UwuVoice.stop(client);
            dev.koth.visuals.module.impl.cosmetics.skins3d.SpiderMask.leave();
            stopWeather();
        });
        // The knives are read in the background at start, not in the first frame that draws one.
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            Thread thread = new Thread(() -> {
                try {
                    dev.koth.visuals.module.impl.cosmetics.knives.KnifeRegistry.warmUp();
                } catch (Throwable error) {
                    LoggerFactory.getLogger("KOTH/Visuals").error("Could not load the knives", error);
                }
            }, "KOTH visuals warm-up");
            thread.setDaemon(true);
            thread.setPriority(1);
            thread.start();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            dev.koth.visuals.module.impl.cosmetics.skins3d.SpiderMask.leave();
            dev.koth.visuals.module.impl.cosmetics.skins3d.SpiderMaskRenderer.close();
            dev.koth.visuals.module.impl.cosmetics.knives.KnifePreviewAtlas.close();
            dev.koth.visuals.packages.client.cute.CuteSkinCache.close();
            stopWeather();
        });
    }

    private static void stopWeather() {
        dev.koth.visuals.packages.client.weather.WeatherSounds.stop();
        dev.koth.visuals.packages.client.weather.WeatherParticles.close();
        dev.koth.visuals.packages.client.weather.WeatherSurface.close();
        dev.koth.visuals.packages.client.weather.WeatherAtmosphere.close();
    }

    private static void step(String name, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException | LinkageError error) {
            LoggerFactory.getLogger("KOTH/Visuals").error("Could not start {}", name, error);
        }
    }

    /** Names only the native catalog of KOTH uses: these visuals hid KOTH's own module until they got their "+". */
    private static final java.util.Set<String> hidNative = new java.util.LinkedHashSet<>();
    private static dev.koth.config.KothSettings settings;
    private static Object migrated;

    /**
     * Settings saved while a visual still had the name of KOTH's own module move to the "+" name, and what KOTH's module
     * had before (kept as "... legacy") goes back to its place. Runs again when a config swaps the settings.
     */
    public static void migrate(dev.koth.config.KothSettings from) {
        settings = from;
        var states = from.preferences.modules;
        if (states == migrated) return;
        migrated = states;
        boolean moved = false;
        for (String name : hidNative) {
            String marker = "__Koth " + name + " v1", next = name + " +";
            var state = states.get(name);
            if (state == null || state.options == null || !state.options.containsKey(marker)) continue;
            if (!states.containsKey(next)) {
                state.options.remove(marker);
                state.options.put("__Koth " + next + " v1", new JsonPrimitive(true));
                states.put(next, state);
            }
            states.remove(name);
            var legacy = states.remove(name + " legacy");
            if (legacy != null) states.put(name, legacy);
            moved = true;
        }
        if (moved) from.save();
    }

    /** Catalog rows, Visuals category. A name KOTH already uses gets a "+" at the end. */
    public static List<KothCatalog.Entry> entries(java.util.Set<String> taken) {
        var entries = new ArrayList<KothCatalog.Entry>();
        modules.clear();
        rows.clear();
        hidNative.clear();
        var used = new java.util.HashSet<>(taken);
        for (var entry : KothCatalog.read().modules()) {
            if (used.add(entry.name())) hidNative.add(entry.name());
        }
        var ported = new java.util.HashSet<String>();
        for (Module module : ModuleManager.all()) ported.add(module.name());
        hidNative.retainAll(ported);
        for (Module module : ModuleManager.all()) {
            if (!module.toggleable() || HIDDEN.contains(module.id())) continue;
            String name = used.contains(module.name()) ? module.name() + " +" : module.name();
            var controls = new ArrayList<List<JsonElement>>();
            var byName = new LinkedHashMap<String, Setting<?>>();
            for (Setting<?> setting : module.settings()) {
                if (SILENT.contains(module.id() + "/" + setting.id())) continue;
                String label = byName.containsKey(setting.name()) ? setting.name() + " (" + setting.id() + ")" : setting.name();
                var row = row(label, setting);
                if (row == null) continue;
                controls.add(row);
                byName.put(label, setting);
            }
            if (!module.keybindToggles()) controls.add(1, List.of(text(OWN_KEY), text("key"), text(Integer.toString(module.key())),
                text("Works while the module is on")));
            modules.put(name, module);
            rows.put(module, byName);
            entries.add(new KothCatalog.Entry(name, "Visuals", "✦", controls, List.of()));
        }
        return entries;
    }

    private static List<JsonElement> row(String label, Setting<?> setting) {
        String about = setting.description() == null ? "" : setting.description();
        if (setting instanceof BooleanSetting toggle)
            return List.of(text(label), text("check"), new JsonPrimitive(toggle.defaultValue()), text(about));
        if (setting instanceof NumberSetting number)
            return List.of(text(label), text("number"), new JsonPrimitive(number.defaultValue()), text(about),
                new JsonPrimitive(number.min()), new JsonPrimitive(number.max()), new JsonPrimitive(number.step()));
        if (setting instanceof ModeSetting mode) {
            var options = new JsonArray();
            mode.modes().forEach(options::add);
            return new ArrayList<>(List.of(text(label), text("select"), text(mode.defaultValue()), text(about), options));
        }
        if (setting instanceof ColorSetting color)
            return List.of(text(label), text("color"), text(KothColors.hex(color.defaultValue())), text(about));
        // The Hand Studio belongs to the menu that was not ported.
        if (setting instanceof dev.koth.visuals.module.setting.KeybindSetting key && !key.id().equals("studio_key"))
            return List.of(text(label), text("key"), text(Integer.toString(key.defaultValue())), text(about));
        return null;
    }

    /** What the ported visual with this menu name says about itself, or null. */
    public static String description(String name) {
        Module module = modules.get(name);
        String about = module == null ? null : module.description();
        if (about == null || about.isBlank()) return null;
        return about.endsWith(".") ? about : about + ".";
    }

    private static JsonPrimitive text(String value) {
        return new JsonPrimitive(value);
    }

    public static boolean owns(String name) {
        return modules.containsKey(name);
    }

    public static void tick() {
        var client = MinecraftClient.getInstance();
        if (settings != null) migrate(settings);
        KothVisualRivals.tick();
        for (var each : modules.entrySet()) {
            String name = each.getKey();
            Module module = each.getValue();
            boolean wanted = client.player != null && client.world != null
                && KothPvpCombat.owns(name) && KothPvpCombat.enabled(name);
            try {
                if (wanted || module.switchedOn()) {
                    if (!module.keybindToggles()) {
                        JsonElement key = KothPvpCombat.value(name, OWN_KEY);
                        if (key != null && key.isJsonPrimitive()) module.setKey(keyCode(key.getAsString(), module.key()));
                    }
                    for (var row : rows.get(module).entrySet()) {
                        JsonElement value = KothPvpCombat.value(name, row.getKey());
                        if (value != null && value.isJsonPrimitive()) apply(row.getValue(), value.getAsJsonPrimitive());
                    }
                }
                module.setEnabled(wanted);
            } catch (RuntimeException | LinkageError error) {
                LoggerFactory.getLogger("KOTH/Visuals").error("{} failed and was switched off", name, error);
                if (wanted) KothRuntimeModules.setEnabled(name, false);
            }
        }
    }

    private static final String OWN_KEY = "Key";

    private static int keyCode(String value, int fallback) {
        try {
            return dev.koth.config.KothKeyChord.key(value);
        } catch (NumberFormatException broken) {
            return fallback;
        }
    }

    private static void apply(Setting<?> setting, JsonPrimitive value) {
        if (setting instanceof BooleanSetting toggle) {
            if (toggle.enabled() != value.getAsBoolean()) toggle.set(value.getAsBoolean());
        } else if (setting instanceof dev.koth.visuals.module.setting.KeybindSetting key) {
            int next = keyCode(value.getAsString(), key.key());
            if (next != key.key()) key.set(next);
        } else if (setting instanceof NumberSetting number) {
            if (number.get() != value.getAsDouble()) number.set(value.getAsDouble());
        } else if (setting instanceof ModeSetting mode) {
            String next = value.getAsString();
            if (!mode.is(next) && mode.modes().contains(next)) mode.set(next);
        } else if (setting instanceof ColorSetting color) {
            Integer next = KothColors.parse(value.getAsString());
            if (next != null && next.intValue() != color.argb()) color.set(next);
        }
    }
}
