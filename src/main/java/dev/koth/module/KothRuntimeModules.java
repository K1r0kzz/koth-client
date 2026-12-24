package dev.koth.module;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.combat.*;
import dev.koth.module.emote.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.ui.screen.KothDashboard;
import dev.koth.client.KothClient;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Set;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

public final class KothRuntimeModules {
    private static final String ZOOM = "Zoom";
    private static final String FOV = "FOVSlider";
    private static final String AUTO_TOOL = "AutoTool";
    private static final String NO_FLAME = "No Flame";
    private static final String NO_EXPLOSIONS = "No Explosions";
    private static final String TIME = "Time Changer";
    private static final String WEATHER = "WeatherChanger";
    private static final String WEATHER_NOTIFIER = "WeatherNotifier";
    private static final String QUICK_FRIEND = "Quick Friend";
    public static final String SHULKER = "Shulker Preview";
    public static final String TOTEM_COUNTER = "Totem Counter";
    private static final String NOTIFICATIONS = "Notifications";
    private static final String ANIMATIONS = "Animations";
    public static final String SHOW_HUD = "Show HUD";
    private static final Map<String,KothHud.Widget> HUD_WIDGETS=Map.ofEntries(
        Map.entry("Island",KothHud.Widget.ISLAND),
        Map.entry("Watermark",KothHud.Widget.STATUS),
        Map.entry("Server Info",KothHud.Widget.NETWORK),
        Map.entry("FPS",KothHud.Widget.FPS),
        Map.entry("Coordinates",KothHud.Widget.COORDINATES),
        Map.entry("Music Card",KothHud.Widget.MEDIA),
        Map.entry("Radar",KothHud.Widget.RADAR),
        Map.entry("Keystrokes",KothHud.Widget.KEYSTROKES),
        Map.entry("Keybinds",KothHud.Widget.KEYS),
        Map.entry("Inventory",KothHud.Widget.INVENTORY),
        Map.entry("Target",KothHud.Widget.TARGET),
        Map.entry("Armor",KothHud.Widget.ARMOR),
        Map.entry("Potions",KothHud.Widget.EFFECTS),
        Map.entry("Cooldowns",KothHud.Widget.COOLDOWNS),
        Map.entry("Staff Online",KothHud.Widget.STAFF),
        Map.entry("Notifications",KothHud.Widget.NOTIFICATIONS),
        Map.entry("Stalker",KothHud.Widget.BLOODHOUND),
        Map.entry("Anti Vanish",KothHud.Widget.VANISH),
        Map.entry("Bots",KothHud.Widget.BOTS),
        Map.entry("Blink & Fake Lag",KothHud.Widget.PACKETS),
        Map.entry("Tasks",KothHud.Widget.TASKS),
        Map.entry("Zoom & Freelook",KothHud.Widget.ZOOM),
        Map.entry("ESP Counts",KothHud.Widget.ESP),
        Map.entry("Status Bars",KothHud.Widget.VITALS),
        Map.entry("Resources",KothHud.Widget.RESOURCES),
        Map.entry("Nearby Players",KothHud.Widget.NEARBY),
        Map.entry("Speed Graph",KothHud.Widget.SPEED),
        Map.entry("GPU Graph",KothHud.Widget.GPU));
    private static final String HUD_STYLE = "Style", HUD_MODULES = "Module List", HUD_LYRICS = "Lyrics";
    /** Settings of the old status card; the pill style has no use for them. */
    private static final Set<String> HUD_CLASSIC = Set.of("Brand", "Clock", "Show Address");
    private static final Set<String> HUD_OPTIONS = Set.of(HUD_STYLE, HUD_MODULES, HUD_LYRICS, "Hotbar", "Brand", "Clock", "Show Address", "Drag Editor", "Reset HUD Layout");

    /** Show HUD lists only what the current style can draw. */
    public static boolean showsHudSetting(String key) {
        boolean pill = dev.koth.hud.pill.PillHud.enabled();
        if (HUD_CLASSIC.contains(key)) return !pill;
        if (key.equals("Hotbar")) return pill;
        var widget = HUD_WIDGETS.get(key);
        return widget == null || pill || !dev.koth.hud.pill.PillHud.pillOnly(widget);
    }
    private static final Set<String> IMPLEMENTED = Set.of("Fullbright", ZOOM, FOV, AUTO_TOOL, NO_FLAME, NO_EXPLOSIONS,
        TIME, WEATHER, "Auto Walk", "Sprint", "KeepSprint", WEATHER_NOTIFIER, QUICK_FRIEND, SHULKER, TOTEM_COUNTER,
        NOTIFICATIONS, ANIMATIONS, SHOW_HUD, KothArrayList.NAME, KothSky.NAME, KothWings.MODULE, KothAutoReconnect.NAME,
        KothEmotes.MODULE, KothDiscordProfile.MODULE);
    private static final KothModuleBackend BACKEND = new KothModuleBackend();
    private static final HashMap<String, Boolean> lastBackendStates = new HashMap<>();

    private static KothSettings settings;
    private static List<Map.Entry<String, String>> hudBindings = List.of();
    private static int hudTicks;
    private static boolean toggledZoom;
    private static boolean zoomActive;
    private static long previousFrame;
    private static double currentZoom = 1;
    private static double currentFov = -1;
    private static int priorSlot = -1;
    private static int moduleSlot = -1;
    private static net.minecraft.entity.player.PlayerInventory toolInventory;
    private static net.minecraft.client.world.ClientWorld weatherWorld;
    private static boolean wasRaining, wasThundering;

    private KothRuntimeModules() {}

    public static void register(KothSettings clientSettings, KeyBinding.Category category, KothCatalog catalog) {
        settings = clientSettings;
        KothAutoReconnect.register();
        dev.koth.config.KothAutoConfig.register(settings);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            KothImportedModules.discover();
            BACKEND.discover(catalog.withCombatEngine());
            BACKEND.importFriends(settings);
            KothPvpCrystalEvents.initialize(settings);
            KothPvpCombat.initialize(settings);
            for (String name : BACKEND.names()) lastBackendStates.put(name, BACKEND.enabled(name));
            KothSafeMode.applyIfPending(settings);
            // PvP edition: a module hidden from the catalog must not run. Engine modules are
            // blocked in memory only: their saved state in config/kothengine, shared with the normal KOTH, stays as it was.
            // KOTH's own modules save in config/koth-pvp, so switching them off there is enough.
            if (dev.koth.KothEdition.PVP) {
                var hiddenNames = new java.util.LinkedHashSet<>(dev.koth.KothEdition.hiddenNames());
                for (var entry : catalogAll(catalog).modules()) if (!dev.koth.KothEdition.shows(entry.name(), entry.category())) hiddenNames.add(entry.name());
                hiddenModules = Set.copyOf(hiddenNames);
                for (String hidden : hiddenNames) {
                    try {
                        if (KothPvpCombat.owns(hidden) || KothPvpCrystalEvents.owns(hidden)) continue;
                        if (BACKEND.has(hidden) && BACKEND.source(hidden) instanceof dev.koth.engine.core.Module module) {
                            dev.koth.KothEdition.block(module, module.isEnabled());
                            if (module.isEnabled()) module.setEnabled(false);
                            lastBackendStates.put(hidden, false);
                        } else if (IMPLEMENTED.contains(hidden) && enabled(hidden)) setEnabled(hidden, false);
                    } catch (RuntimeException ignored) {}
                }
            }
        });
        var zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kothclient.zoom", GLFW.GLFW_KEY_C, category));
        var emoteWheelKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kothclient.emote_wheel_menu", GLFW.GLFW_KEY_UNKNOWN, category));
        KothEmotes.setWheelKeyBinding(emoteWheelKey);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KothImportedModules.synchronize(settings);
            settings.notices.tick(client);
            KothAutoReconnect.tick(client);
            KothPerformance.tick(settings);
            KothEmotes.tick(client);
            boolean eligible = client.player != null && client.currentScreen == null && nativeEnabled(ZOOM);
            boolean hold = !option("Bind Mode", new JsonPrimitive("On Hold")).getAsString().equals("Toggle");
            while (zoomKey.wasPressed()) {
                if (eligible && !hold) toggledZoom = !toggledZoom;
            }
            if (!nativeEnabled(ZOOM) || client.player == null || hold) toggledZoom = false;
            zoomActive = eligible && (hold ? zoomKey.isPressed() : toggledZoom);
            updateTool(client);
            updateWeatherNotice(client);
            if (hudTicks++ % 10 == 0) {
                for (String name : BACKEND.names()) {
                    observeRuntimeState(name, BACKEND.enabled(name), client.player != null);
                }
                var bindings = new ArrayList<Map.Entry<String, String>>();
                for (var entry : KothPvpCombat.entries()) {
                    if (!KothPvpCombat.owns(entry.name()) || !enabled(entry.name())) continue;
                    String key = moduleKey(entry.name());
                    if (!key.isEmpty() && !key.equals("Unbound")) bindings.add(Map.entry(entry.name(),key));
                }
                if (KothPvpCrystalEvents.active() && enabled(KothPvpCrystalModule.NAME)) {
                    String key = moduleKey(KothPvpCrystalModule.NAME);
                    if (!key.isEmpty() && !key.equals("Unbound")) bindings.add(Map.entry(KothPvpCrystalModule.NAME, key));
                }
                for (String name : BACKEND.names()) {
                    if (bindings.size() == 3) break;
                    if (!Boolean.TRUE.equals(lastBackendStates.get(name))) continue;
                    String key = BACKEND.key(name);
                    if (!key.isEmpty() && !key.equals("Unbound")) bindings.add(Map.entry(name, key));
                }
                if (bindings.size() < 3 && nativeEnabled(ZOOM)) bindings.add(Map.entry(ZOOM, zoomKey.getBoundKeyLocalizedText().getString()));
                hudBindings = List.copyOf(bindings);
            }
        });
    }

    public static int accent() { return settings.accent(); }
    public static boolean blatant(String name) { return BACKEND.blatant(name); }

    public static List<Map.Entry<String, String>> hudBindings() { return hudBindings; }

    private static Set<String> hiddenModules = Set.of();

    /** Modules this edition never shows or runs (empty outside the PvP edition; filled once the modules are ready). */
    public static Set<String> hiddenModules() { return hiddenModules; }

    /** True when the engine keeps a module's on/off state, so a config's runtimeModules decides it, not its modules. */
    public static boolean engineOwned(String name) {
        return BACKEND.has(name) && !KothPvpCombat.owns(name) && !KothPvpCrystalEvents.owns(name);
    }

    /** The catalog the GUIs show; the PvP edition leaves out its hidden categories and modules (KothEdition). */
    private static KothCatalog lastCatalog, lastFallback, lastResolved;
    private static long lastCatalogAt;

    /** The modules to show. Built again at most twice a second: the HUD and the menu ask for it all the time. */
    public static KothCatalog catalog(KothCatalog fallback) {
        var resolved = BACKEND.catalog(fallback);
        long now = System.nanoTime();
        if (lastCatalog != null && lastFallback == fallback && lastResolved == resolved && now - lastCatalogAt < 500_000_000L) return lastCatalog;
        lastCatalog = buildCatalog(fallback);
        lastFallback = fallback;
        lastResolved = resolved;
        lastCatalogAt = now;
        return lastCatalog;
    }

    private static KothCatalog buildCatalog(KothCatalog fallback) {
        var all = catalogAll(fallback);
        if (!dev.koth.KothEdition.PVP) return all;
        var categories = new ArrayList<>(all.categories());
        categories.removeIf(dev.koth.KothEdition.HIDDEN_CATEGORIES::contains);
        var entries = new ArrayList<>(all.modules());
        entries.removeIf(entry -> !dev.koth.KothEdition.shows(entry.name(), entry.category()));
        return new KothCatalog(List.copyOf(categories), List.copyOf(entries), all.themes());
    }

    private static KothCatalog catalogAll(KothCatalog fallback) {
        var resolved = BACKEND.catalog(fallback);
        if (!KothPvpCrystalEvents.active()) return resolved;
        var entries = new ArrayList<>(resolved.modules());
        entries.removeIf(entry -> entry.name().equals(KothPvpCrystalModule.NAME));
        entries.add(KothPvpCrystalSettings.entry());
        for (var entry : KothPvpCombat.entries()) {
            if (!KothPvpCombat.owns(entry.name())) continue;
            entries.removeIf(item -> item.name().equals(entry.name())); entries.add(entry);
        }
        entries.sort(java.util.Comparator.comparing(KothCatalog.Entry::name, String.CASE_INSENSITIVE_ORDER));
        return new KothCatalog(resolved.categories(), List.copyOf(entries), resolved.themes());
    }

    public static String runtimeModuleName(Object source) { return BACKEND.nameOf(source); }

    public static Map<String, KothModuleBackend.LiveState> snapshotRuntime() { return BACKEND.snapshot(); }
    public static Object runtimeSource(String name) { return BACKEND.source(name); }

    /**
     * Applies a config's engine-module states. Modules the config does not list are switched off (shared configs
     * leave out modules that are off). Returns a readable line for every module or option that would not change.
     */
    public static List<String> applyRuntime(Map<String, KothModuleBackend.LiveState> snapshot) {
        var problems = new ArrayList<String>();
        if (snapshot == null) return problems;
        var resolved = new java.util.LinkedHashMap<String, KothModuleBackend.LiveState>();
        snapshot.forEach((name, state) -> { if (state != null) resolved.put(BACKEND.profileName(name), state); });
        for (String name : BACKEND.names()) {
            var state = resolved.get(name);
            if ((state == null || !Boolean.TRUE.equals(state.enabled())) && BACKEND.enabled(name)) setEnabled(name, false);
        }
        resolved.forEach((name, state) -> {
            if (!BACKEND.has(name)) return;
            for (String option : BACKEND.restoreOptions(name, state)) problems.add(name + " › " + option);
            if (state.key() != null) BACKEND.setKey(name, state.key());
        });
        resolved.forEach((name, state) -> {
            if (BACKEND.has(name) && Boolean.TRUE.equals(state.enabled()) && !BACKEND.enabled(name)) setEnabled(name, true);
        });
        for (String name : BACKEND.names()) {
            var state = resolved.get(name);
            boolean wanted = state != null && Boolean.TRUE.equals(state.enabled());
            boolean actual = BACKEND.enabled(name);
            lastBackendStates.put(name, actual);
            if (actual != wanted) problems.add(name + (wanted ? " would not turn on" : " would not turn off"));
        }
        return problems;
    }

    public static List<String> friends() { return BACKEND.friends(settings.preferences.friends); }

    public static boolean setFriend(String name, boolean present) {
        if (!BACKEND.setFriend(name, present, settings.preferences.friends)) return false;
        settings.save();
        return true;
    }

    public static boolean hasModuleKey(String module) { return KothEmotes.MODULE.equals(module) || KothPvpCombat.owns(module) || KothPvpCrystalEvents.owns(module) || BACKEND.has(module) || nativeBindable(module); }

    /** KOTH's own modules (Fullbright, Zoom, FOV...): their bind is stored in their options as "__Koth Bind". */
    private static boolean nativeBindable(String module) {
        return IMPLEMENTED.contains(module) && !KothEmotes.MODULE.equals(module) && !BACKEND.has(module)
            && !KothPvpCombat.owns(module) && !KothPvpCrystalEvents.owns(module);
    }

    private static int nativeKey(String module) {
        if (settings == null) return -1;
        var state = settings.preferences.modules.get(module);
        var value = state == null || state.options == null ? null : state.options.get("__Koth Bind");
        return value == null || !value.isJsonPrimitive() ? -1 : value.getAsInt();
    }

    /** A native module's bind was pressed (no screen open): toggle it, as engine and combat binds do. */
    public static void nativeKeyInput(int key, int action) {
        if (settings == null || action != 1 || key < 0 || MinecraftClient.getInstance().currentScreen != null) return;
        for (String name : IMPLEMENTED) if (nativeBindable(name) && nativeKey(name) == key) setEnabled(name, !enabled(name));
    }

    public static String moduleKey(String module) {
        if (KothEmotes.MODULE.equals(module)) {
            int code = moduleKeyCode(module);
            if (code > 0) return KothModuleBackend.keyLabel(code);
            return KothEmotes.wheelKeyBinding() != null ? KothEmotes.wheelKeyBinding().getBoundKeyLocalizedText().getString() : "B";
        }
        return KothModuleBackend.keyLabel(moduleKeyCode(module));
    }

    /** The module's bound key (GLFW code, 1000+ for mouse buttons), or -1 when unbound. */
    public static int moduleKeyCode(String module) {
        if (KothEmotes.MODULE.equals(module)) return settings == null ? -1 : settings.preferences.emoteModuleKey;
        if (KothPvpCombat.owns(module)) return KothPvpCombat.key(module);
        if (KothPvpCrystalEvents.owns(module)) return KothPvpCrystalEvents.key();
        if (BACKEND.has(module)) return BACKEND.keyCode(module);
        return nativeBindable(module) ? nativeKey(module) : -1;
    }

    public static void setModuleKey(String module, int code) {
        if (KothEmotes.MODULE.equals(module)) {
            if (settings != null) {
                settings.preferences.emoteModuleKey = code;
                settings.save();
            }
        }
        else if (KothPvpCombat.owns(module)) KothPvpCombat.key(module,code);
        else if (KothPvpCrystalEvents.owns(module)) KothPvpCrystalEvents.key(code);
        else if (BACKEND.has(module)) BACKEND.setKey(module, code);
        else if (nativeBindable(module) && settings != null) {
            settings.preferences.modules.computeIfAbsent(module, ignored -> new KothSettings.ModuleState())
                .options.put("__Koth Bind", new com.google.gson.JsonPrimitive(code));
            settings.save();
        }
    }

    public static void noticeProfileChanges(Map<String, KothSettings.ModuleState> before,
                                     Map<String, KothSettings.ModuleState> after) {
        if (settings == null) return;
        for (String name : IMPLEMENTED) {
            if (BACKEND.has(name) || name.equals(SHOW_HUD)) continue;
            var previous = before.get(name);
            var next = after.get(name);
            boolean wasEnabled = nativeState(name, previous);
            boolean nowEnabled = nativeState(name, next);
            if (wasEnabled != nowEnabled) settings.notices.add(name, nowEnabled);
        }
    }

    public static boolean implemented(String name) {
        return KothPvpCombat.owns(name) || KothPvpCrystalEvents.owns(name) || IMPLEMENTED.contains(name) || BACKEND.has(name) || KothImportedModules.has(name);
    }

    public static int implementedCount() {
        int count = IMPLEMENTED.size();
        for (var entry : KothPvpCombat.entries()) if (KothPvpCombat.owns(entry.name()) && !IMPLEMENTED.contains(entry.name())) count++;
        if (KothPvpCrystalEvents.active() && !IMPLEMENTED.contains(KothPvpCrystalModule.NAME)) count++;
        for (String name : BACKEND.names()) if (!IMPLEMENTED.contains(name)) count++;
        if (KothImportedModules.has(KothImportedModules.PREDICT)) count++;
        if (KothImportedModules.has(KothImportedModules.TARGET)) count++;
        return count;
    }

    public static boolean setEnabled(String name, boolean desired) {
        if (!implemented(name) || settings == null) return false;
        // Engine modules can change on their own (their keybinds, auto-disable); read them live, not the 10-tick cache.
        boolean current = BACKEND.has(name) && !KothPvpCombat.owns(name) && !KothPvpCrystalEvents.owns(name) ? BACKEND.enabled(name) : enabled(name);
        if (current == desired) return false;
        if (KothPvpCombat.owns(name)) {
            boolean actual=KothPvpCombat.setEnabled(name,desired);
            if (actual==desired) settings.notices.add(name,actual);
            return actual==desired;
        }
        if (KothPvpCrystalEvents.owns(name)) {
            boolean actual = KothPvpCrystalEvents.requestEnabled(desired);
            if (actual == desired) settings.notices.add(name, actual);
            return actual == desired;
        }
        if (BACKEND.has(name)) {
            boolean updated = BACKEND.setEnabled(name, desired);
            boolean actual = BACKEND.enabled(name);
            if(name.equals("Spotify HUD"))settings.preferences.hud.get(KothHud.Widget.MEDIA).hidden=!actual;
            observeRuntimeState(name, actual, updated && actual == desired);
            return updated && actual == desired;
        } else if (SHOW_HUD.equals(name)) {
            settings.preferences.showHud = desired;
        } else if (KothDiscordProfile.MODULE.equals(name)) {
            settings.preferences.discordPresence = desired;
            var state = settings.preferences.modules.computeIfAbsent(name, ignored -> new KothSettings.ModuleState());
            state.enabled = desired;
            state.explicitlySet = true;
            if (desired) KothDiscordProfile.reset();
        } else if (KothEmotes.MODULE.equals(name)) {
            var state = settings.preferences.modules.computeIfAbsent(name, ignored -> new KothSettings.ModuleState());
            state.enabled = desired;
            state.explicitlySet = true;
            if (desired) {
                KothEmotes.openWheel(null);
            } else {
                KothEmotes.stop(false);
            }
            return true;
        } else {
            var state = settings.preferences.modules.computeIfAbsent(name, ignored -> new KothSettings.ModuleState());
            state.enabled = desired;
            state.explicitlySet = true;
        }
        settings.notices.add(name, desired);
        return true;
    }

    public static void runtimeModuleReturned(Object source) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        if (!client.isOnThread()) {
            client.execute(() -> runtimeModuleReturned(source));
            return;
        }
        String name = BACKEND.nameOf(source);
        if (name == null) return;
        observeRuntimeState(name, BACKEND.enabled(name), client.player != null || client.currentScreen instanceof DashboardBase);
    }

    private static void observeRuntimeState(String name, boolean enabled, boolean visible) {
        Boolean previous = lastBackendStates.put(name, enabled);
        if(name.equals("Spotify HUD")&&previous!=null&&previous!=enabled){settings.preferences.hud.get(KothHud.Widget.MEDIA).hidden=!enabled;settings.save();}
        if (visible && previous != null && previous != enabled) settings.notices.add(name, enabled);
    }

    public static boolean mediaServiceEnabled(){return BACKEND.has("Spotify HUD")&&BACKEND.enabled("Spotify HUD");}

    public static boolean changesWorldView() {
        return BACKEND.present() || nativeEnabled("Fullbright") || nativeEnabled(FOV) || nativeEnabled(AUTO_TOOL)
            || hideFlame() || nativeEnabled(NO_EXPLOSIONS) || nativeEnabled(TIME) || nativeEnabled(WEATHER)
            || nativeEnabled(ANIMATIONS)
            || nativeEnabled(SHULKER) && MinecraftClient.getInstance().currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>
            || zoomActive || currentZoom != 1;
    }

    public static boolean hideFlame() { return nativeEnabled(NO_FLAME); }

    public static boolean hideOtherExplosions() {
        return nativeEnabled(NO_EXPLOSIONS) && flag(NO_EXPLOSIONS, "Other Explosions", true);
    }

    public static long visualTime(long original) {
        if (!nativeEnabled(TIME)) return original;
        return switch (option(TIME, "Time", new JsonPrimitive("Day")).getAsString()) {
            case "Noon" -> 6_000L;
            case "Sunset" -> 12_000L;
            case "Night" -> 14_000L;
            case "Midnight" -> 18_000L;
            default -> 1_000L;
        };
    }

    public static float weatherGradient(float original, boolean thunder) {
        if (!nativeEnabled(WEATHER)) return original;
        String mode = option(WEATHER, "Weather", new JsonPrimitive("Clear")).getAsString();
        return (thunder ? mode.equals("Thunder") : !mode.equals("Clear")) ? 1f : 0f;
    }

    public static boolean movementInput(String name) {
        var client = MinecraftClient.getInstance();
        return client.player != null && client.currentScreen == null && nativeEnabled(name);
    }

    public static boolean keepSprint() { return nativeEnabled("KeepSprint"); }

    public static boolean enabled(String name) {
        if (KothPvpCombat.owns(name)) return KothPvpCombat.enabled(name);
        var observed = lastBackendStates.get(name);
        if (observed != null) return observed;
        return BACKEND.has(name) ? BACKEND.enabled(name) : nativeEnabled(name);
    }

    public static boolean nativeEnabled(String name) {
        if (settings == null || BACKEND.has(name)) return false;
        if (SHOW_HUD.equals(name)) return settings.preferences.showHud;
        return nativeState(name, settings.preferences.modules.get(name));
    }

    private static boolean nativeState(String name, KothSettings.ModuleState state) {
        if (NOTIFICATIONS.equals(name) && (state == null || !state.explicitlySet)) return true;
        if (KothDiscordProfile.MODULE.equals(name) && (state == null || !state.explicitlySet)) {
            return settings == null || settings.preferences.discordPresence;
        }
        return state != null && state.enabled;
    }

    public static boolean moduleNotices(String name) {
        return NOTIFICATIONS.equals(name) || nativeEnabled(NOTIFICATIONS) && flag(NOTIFICATIONS, "Module Toggle Toasts", true);
    }

    public static boolean popupNotices() {
        return nativeEnabled(NOTIFICATIONS) && flag(NOTIFICATIONS, "Toast Notifications", true);
    }

    public static int animationMode() {
        return nativeEnabled(ANIMATIONS) ? (int)Math.round(number(ANIMATIONS, "Mode", 1, 1, 3)) : 0;
    }

    public static boolean slowSwing() {
        return nativeEnabled(ANIMATIONS) && flag(ANIMATIONS, "Slow", true);
    }

    /** Spotify HUD settings KOTH adds on top of the bundled module's own; they live in KOTH's config. */
    private static final Set<String> SPOTIFY_LOCAL = Set.of("Album Colours", "Scrolling Title", "Time Labels", "Click To Seek",
        "Now Playing Toast", "Scroll Volume", "Lyrics Style", "Lyrics Lines", "Karaoke Fill", "Lyrics Offset", "Online Lyrics");

    private static boolean spotifyLocal(String name, String key) {
        if (dev.koth.module.visual.SusChunkGlass.NAME.equals(name) && dev.koth.module.visual.SusChunkGlass.KEYS.contains(key)) return true;
        return "Spotify HUD".equals(name) && (SPOTIFY_LOCAL.contains(key) || "Lyrics".equals(key) && !BACKEND.hasSetting(name, key));
    }

    public static JsonElement settingValue(String name, String key, JsonElement fallback) {
        if (spotifyLocal(name, key)) {
            var state = settings == null ? null : settings.preferences.modules.get(name);
            var value = state == null || state.options == null ? null : state.options.get(key);
            return value == null ? fallback : value;
        }
        if (SHOW_HUD.equals(name) && HUD_WIDGETS.containsKey(key)) {
            return new JsonPrimitive(!settings.preferences.hud.get(HUD_WIDGETS.get(key)).hidden);
        }
        if (SHOW_HUD.equals(name) && HUD_STYLE.equals(key))
            return new JsonPrimitive(dev.koth.hud.pill.PillHud.enabled() ? dev.koth.hud.pill.PillHud.PILL : dev.koth.hud.pill.PillHud.CLASSIC);
        if (SHOW_HUD.equals(name) && HUD_LYRICS.equals(key)) return settingValue("Spotify HUD", "Lyrics", fallback);
        if (SHOW_HUD.equals(name) && HUD_MODULES.equals(key)) return new JsonPrimitive(enabled(KothArrayList.NAME));
        if (KothDiscordProfile.MODULE.equals(name) && "Discord App ID".equals(key)) {
            return new JsonPrimitive(settings.preferences.discordAppId == null ? "" : settings.preferences.discordAppId);
        }
        if (!BACKEND.has(name)) return fallback;
        JsonElement current = BACKEND.value(name, key, fallback);
        if (fallback.isJsonPrimitive() && fallback.getAsJsonPrimitive().isString()
            && KothKeyChord.mask(fallback.getAsString()) != 0
            && current.isJsonPrimitive() && current.getAsString().equals(Integer.toString(KothKeyChord.key(fallback.getAsString())))) {
            return fallback;
        }
        return current;
    }

    public static boolean settingModifiersHeld(Object setting, int key) {
        var source = BACKEND.settingKey(setting);
        if (source == null || settings == null) return true;
        var state = settings.preferences.modules.get(source.module());
        var value = state == null ? null : state.options.get(source.label());
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return true;
        String chord = value.getAsString();
        int mask = KothKeyChord.mask(chord);
        return mask == 0 || KothKeyChord.key(chord) != key || KothKeyChord.held(mask);
    }

    /** A setting's current value for any module: the engine's live value, else the saved option, else fallback. */
    public static JsonElement currentSetting(String name, String key, JsonElement fallback) {
        if (BACKEND.has(name)) return settingValue(name, key, fallback);
        var state = settings == null ? null : settings.preferences.modules.get(name);
        var value = state == null ? null : state.options.get(key);
        return value == null ? fallback : value;
    }

    public static boolean applySetting(String name, String key, JsonElement value) {
        if (spotifyLocal(name, key)) return true;
        if (SHOW_HUD.equals(name) && HUD_WIDGETS.containsKey(key)) {
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) return false;
            settings.preferences.hud.get(HUD_WIDGETS.get(key)).hidden = !value.getAsBoolean();
            return true;
        }
        if (SHOW_HUD.equals(name) && HUD_STYLE.equals(key)) {
            if (!value.isJsonPrimitive()) return false;
            dev.koth.hud.pill.PillHud.style(settings.preferences, value.getAsString());
            return true;
        }
        if (SHOW_HUD.equals(name) && HUD_LYRICS.equals(key)) {
            // The same switch as Lyrics in the Spotify HUD module.
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean() || !applySetting("Spotify HUD", "Lyrics", value)) return false;
            settings.preferences.modules.computeIfAbsent("Spotify HUD", ignored -> new KothSettings.ModuleState()).options.put("Lyrics", value.deepCopy());
            return true;
        }
        if (SHOW_HUD.equals(name) && HUD_MODULES.equals(key)) {
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) return false;
            setEnabled(KothArrayList.NAME, value.getAsBoolean());
            return true;
        }
        if (KothDiscordProfile.MODULE.equals(name) && "Show Server".equals(key)
            && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
            settings.preferences.discordShowServer = value.getAsBoolean();
            return true;
        }
        if (KothDiscordProfile.MODULE.equals(name) && "Discord App ID".equals(key)
            && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            String cleaned = value.getAsString().replaceAll("[^0-9]", "");
            settings.preferences.discordAppId = cleaned;
            KothDiscordProfile.request(cleaned);
            KothDiscordProfile.reset();
            settings.save();
            return true;
        }
        return !BACKEND.has(name) || BACKEND.apply(name, key, value);
    }

    public static boolean invokeSetting(String name, String key) {
        if (SHOW_HUD.equals(name) && key.equals("Reset HUD Layout")) {
            settings.resetHudPositions();
            settings.save();
            return true;
        }
        if (KothWaypoints.NAME.equals(name) && KothWaypoints.action(key)) return true;
        if (KothScreenshots.NAME.equals(name) && KothScreenshots.action(key)) return true;
        if (dev.koth.ui.KothClickSounds.NAME.equals(name) && dev.koth.ui.KothClickSounds.action(key)) return true;
        if (KothEmotes.MODULE.equals(name) && KothEmotes.action(key)) return true;
        if (KothDiscordProfile.MODULE.equals(name) && KothDiscordProfile.action(key)) return true;
        return BACKEND.has(name) && BACKEND.invokeAction(name, key);
    }

    public static List<KothModuleBackend.Station> radioStations(String name, String key) {
        return BACKEND.has(name) ? BACKEND.stations(name, key) : List.of();
    }

    public static boolean settingEditable(String name, String key) {
        if (spotifyLocal(name, key)) return true;
        if (BACKEND.has(name)) return BACKEND.hasSetting(name, key);
        if (SHOW_HUD.equals(name)) return HUD_WIDGETS.containsKey(key) || HUD_OPTIONS.contains(key);
        return !name.equals(NO_EXPLOSIONS) || key.equals("Other Explosions");
    }

    private static JsonElement option(String key, JsonPrimitive fallback) {
        return option(ZOOM, key, fallback);
    }

    private static JsonElement option(String module, String key, JsonPrimitive fallback) {
        var state = settings == null ? null : settings.preferences.modules.get(module);
        var value = state == null ? null : state.options.get(key);
        if (value == null || !value.isJsonPrimitive()) return fallback;
        var primitive = value.getAsJsonPrimitive();
        return primitive.isNumber() == fallback.isNumber() && primitive.isBoolean() == fallback.isBoolean() ? primitive : fallback;
    }

    public static double number(String module, String key, double fallback, double min, double max) {
        double value = option(module, key, new JsonPrimitive(fallback)).getAsDouble();
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    public static boolean flag(String module, String key, boolean fallback) {
        return option(module, key, new JsonPrimitive(fallback)).getAsBoolean();
    }

    public static String choice(String module, String key, String fallback) {
        return option(module, key, new JsonPrimitive(fallback)).getAsString();
    }

    public static void quickFriend() {
        if (!nativeEnabled(QUICK_FRIEND)) return;
        var client = MinecraftClient.getInstance();
        if (client.currentScreen != null || client.player == null || !(client.crosshairTarget instanceof EntityHitResult hit)
            || !(hit.getEntity() instanceof PlayerEntity target) || target == client.player) return;
        String name = target.getName().getString();
        boolean present = friends().stream().noneMatch(name::equalsIgnoreCase);
        if (setFriend(name, present)) {
            settings.notices.add("friend:" + name, name + (present ? " added to friends" : " removed from friends"), present);
        }
    }

    private static void updateWeatherNotice(MinecraftClient client) {
        var world = client.world;
        if (!nativeEnabled(WEATHER_NOTIFIER) || world == null || client.player == null) {
            weatherWorld = null;
            return;
        }
        var gradients = (dev.koth.mixin.WeatherGradientsAccessor) world;
        float rain = gradients.koth$rainGradient();
        boolean hasWeather = world.canHaveWeather();
        boolean raining = hasWeather && rain > .2f;
        boolean thundering = hasWeather && rain * gradients.koth$thunderGradient() > .9f;
        if (weatherWorld == world) {
            if (thundering != wasThundering && flag(WEATHER_NOTIFIER, "Thunder", true)) {
                weatherNotice(client, "thunder", thundering ? "Thunderstorm" : "Storm cleared",
                    thundering ? "A storm rolls in" : "The thunder has passed", thundering);
            }
            if (raining != wasRaining && !thundering && flag(WEATHER_NOTIFIER, "Rain", true)) {
                weatherNotice(client, "rain", raining ? "Rain" : "Skies cleared",
                    raining ? "Rain starts to fall" : "The rain has stopped", raining);
            }
        }
        weatherWorld = world;
        wasRaining = raining;
        wasThundering = thundering;
    }

    private static void weatherNotice(MinecraftClient client, String key, String title, String detail, boolean starting) {
        String display = choice(WEATHER_NOTIFIER, "Output", "Notification");
        String message = title + " — " + detail;
        // While Streamproof is on, chat and the action bar would show on stream; keep it in the private notices.
        if ((display.equals("Chat") || display.equals("Action Bar")) && !dev.koth.hud.KothCapture.active()) {
            client.player.sendMessage(net.minecraft.text.Text.literal("[KOTH] " + message), display.equals("Action Bar"));
        } else {
            settings.notices.add("weather:" + key, message, starting);
        }
        if (flag(WEATHER_NOTIFIER, "Sound", true)) {
            client.player.playSound(net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, .6f, starting ? 1.2f : .8f);
        }
    }

    private static double factor() {
        return number(ZOOM, "Factor", 4, 2, 10);
    }

    public static float ambientLight(float original) {
        return nativeEnabled("Fullbright") ? 1f : original;
    }

    public static float fieldOfView(float original) {
        long now = System.nanoTime();
        double seconds = previousFrame == 0 ? 0 : Math.min(.25, (now - previousFrame) / 1_000_000_000.0);
        previousFrame = now;
        double target = zoomActive ? factor() : 1;
        if (option("Smooth", new JsonPrimitive(true)).getAsBoolean()) {
            currentZoom += (target - currentZoom) * -Math.expm1(-14 * seconds);
            if (Math.abs(currentZoom - target) < .001) currentZoom = target;
        } else {
            currentZoom = target;
        }
        return (float)(adjustBaseFov(original, seconds) / currentZoom);
    }

    private static double adjustBaseFov(float original, double seconds) {
        if (!nativeEnabled(FOV)) {
            currentFov = -1;
            return original;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return original;
        int vanilla = client.options.getFov().getValue();
        if (vanilla <= 0) return original;
        double target = number(FOV, "FOV", 95, 30, 140);
        if (flag(FOV, "Speed FOV", false)) {
            double speed = client.player.getVelocity().horizontalLength();
            target += number(FOV, "Speed Strength", 12, 0, 30) * Math.min(1, speed / .2825);
        }
        if (currentFov < 0) currentFov = vanilla;
        if (flag(FOV, "Smooth", true)) {
            currentFov += (target - currentFov) * -Math.expm1(-12 * seconds);
            if (Math.abs(currentFov - target) < .05) currentFov = target;
        } else {
            currentFov = target;
        }
        return flag(FOV, "No Sprint Zoom", true) ? currentFov : currentFov * original / vanilla;
    }

    private static void updateTool(MinecraftClient client) {
        var player = client.player;
        var inventory = player == null ? null : player.getInventory();
        if (inventory != toolInventory) {
            toolInventory = inventory;
            priorSlot = moduleSlot = -1;
        }
        if (inventory == null) return;
        int selected = inventory.getSelectedSlot();
        if (moduleSlot >= 0 && selected != moduleSlot) priorSlot = moduleSlot = -1;
        if (!nativeEnabled(AUTO_TOOL) || client.currentScreen != null || client.world == null
            || client.interactionManager == null || !client.options.attackKey.isPressed()
            || !(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            restoreTool();
            return;
        }

        var block = client.world.getBlockState(hit.getBlockPos());
        if (block.isAir()) {
            restoreTool();
            return;
        }
        var selectedStack = inventory.getStack(selected);
        int best = selected;
        float bestSpeed = selectedStack.getMiningSpeedMultiplier(block);
        boolean bestSuitable = selectedStack.isSuitableFor(block);
        for (int slot = 0; slot < 9; slot++) {
            if (slot == best) continue;
            var stack = inventory.getStack(slot);
            float speed = stack.getMiningSpeedMultiplier(block);
            boolean suitable = stack.isSuitableFor(block);
            if (speed > bestSpeed + .0001f || (Math.abs(speed - bestSpeed) <= .0001f && suitable && !bestSuitable)) {
                best = slot;
                bestSpeed = speed;
                bestSuitable = suitable;
            }
        }
        if (best == selected) return;
        if (priorSlot < 0) priorSlot = selected;
        moduleSlot = best;
        inventory.setSelectedSlot(best);
    }

    private static void restoreTool() {
        if (priorSlot >= 0 && toolInventory.getSelectedSlot() == moduleSlot && flag(AUTO_TOOL, "Swap Back", true)) {
            toolInventory.setSelectedSlot(priorSlot);
        }
        priorSlot = moduleSlot = -1;
    }

    public static boolean zoomScroll(long window, double amount) {
        if (!zoomActive || amount == 0 || !option("Scroll Zoom", new JsonPrimitive(true)).getAsBoolean()) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen != null || client.getWindow().getHandle() != window) return false;
        double next = Math.clamp(factor() + Math.copySign(.5, amount), 2, 10);
        var module = settings.preferences.modules.get("Zoom");
        if (next == 4) module.options.remove("Factor");
        else module.options.put("Factor", new JsonPrimitive(next));
        settings.save();
        return true;
    }
}
