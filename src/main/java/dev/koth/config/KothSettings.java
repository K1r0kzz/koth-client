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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public final class KothSettings {
    private record Palette(String name, int accent) {}
    private static final Palette[] PALETTES = {
        new Palette("KOTH Mint", 0xFFBCE9C8),
        new Palette("KOTH Amber", 0xFFF3DEAE),
        new Palette("Rose Glass", 0xFFCE9BB9),
        new Palette("Pure Glass", 0xFFE8E4DF),
        new Palette("Plum", 0xFFE0C4FB),
        new Palette("Graphite", 0xFFE4D9E7),
        new Palette("Cyberpunk", 0xFF00E5FF),
        new Palette("Ultraviolet", 0xFFE000FF),
        new Palette("Toxic", 0xFFCCFF00),
        new Palette("Inferno", 0xFFFF6B00),
        new Palette("Glacier", 0xFF00C8FF),
        new Palette("Bloodmoon", 0xFFFF0033),
        new Palette("Aurora", 0xFF00FFC6),
        new Palette("Bubblegum", 0xFFFF4FD8),
        new Palette("Limelight", 0xFFB6FF00),
        new Palette("Sunset", 0xFFFF006E),
        new Palette("Electric", 0xFF00C2FF),
        new Palette("Nebula", 0xFF5A18C8),
        new Palette("Goldrush", 0xFFFFC400),
        new Palette("Emerald", 0xFF00E58A),
        new Palette("Plasma", 0xFF00E0FF),
        new Palette("Crimson", 0xFFD00000),
        new Palette("Halloween", 0xFFFF7518),
        new Palette("Christmas", 0xFFE0344A)
    };

    /**
     * Maps come back as hash maps (in saved order), not Gson's tree maps: modules and their options are looked up many
     * times per frame, and a hash lookup is much cheaper than walking a tree of 300+ names.
     */
    private static final Gson JSON = new com.google.gson.GsonBuilder()
        .registerTypeAdapter(Map.class, (com.google.gson.InstanceCreator<Map<?, ?>>) type -> new LinkedHashMap<>())
        .create();
    private final Path path = dev.koth.KothEdition.configDir().resolve("koth-client-ui.json");
    public final Preferences preferences = read();
    public final KothNotices notices = new KothNotices(this);
    private String lastSaved;

    public KothSettings() {
        dev.koth.hud.pill.PillHud.load(preferences);
        for (var widget : KothHud.Widget.values()) {
            preferences.hud.computeIfAbsent(widget, KothHud.Widget::defaultPlacement);
        }
    }

    public static final class Preferences {
        public boolean motion = true;
        /** Skin on the module preview player: "Steve", "Herobrine" or "You". */
        public String previewSkin = "Steve";
        /** The cosmetic preview is folded into a narrow tab beside the dashboard. */
        public boolean showcaseCollapsed;
        /** Dropdown GUI: where you dragged the preview card (top-left, GUI units); -1 = beside the module's column. */
        public int dropdownShowcaseX = -1, dropdownShowcaseY = -1;
        public boolean snow = true;
        /** Streamproof stays on across restarts once switched on. */
        public boolean streamproof = false;
        /** Streamproof also keeps world visuals (ESP, tracers, waypoints, highlights) out of the capture. */
        public boolean streamproofVisuals = true;
        public float dashboardX = .5f;
        public float dashboardY = .5f;
        public boolean dim = true;
        public boolean mint = true;
        public int theme = -1;
        public boolean showHud = true;
        /** HUD look: "Pill" (dark rounded pills) or "Classic". */
        public String hudStyle = "Pill";
        /** 1 once the pill layout was applied; the layout used before it is kept in hudLayouts. */
        public int pillLayoutVersion;
        public int hudOpacity = 88;
        public boolean compactHud;
        public String dashboardTheme = "rose";
        public int dashboardAccent = 0xFFCE9BB9;
        /** Sidebar profile card: "minecraft" or "discord". */
        public String profileSource = "minecraft";
        /** Discord application ID used for the local Discord handshake that finds your account. */
        public String discordAppId = "";
        /** Shown when Discord can't be reached. */
        public String discordName = "";
        /** Your Minecraft name, for offline or development sessions; empty uses the session's. */
        public String minecraftName = "";
        /** KOTH Rich Presence on your Discord profile. */
        public boolean discordPresence = true;
        /** Off by default: the server address would be visible on your public Discord profile. */
        public boolean discordShowServer = false;
        public int customAccent;
        /** "Off", "Album art" or "Wallpaper": what the accent follows (see KothAdaptiveAccent). */
        public String adaptiveAccent = "Off";
        /** Accent animation: Off, Color Shift, Pulse or Rainbow (see KothAdaptiveAccent.animate). */
        public String accentAnimation = "Off";
        /** Speed of the accent animation (0.2 - 3). */
        public float accentAnimationSpeed = 1.0f;
        public int glassOpacity = 58;
        public boolean translucent = true;
        public boolean frosted = true;
        public boolean ambient = false;
        public boolean classicSwitch;
        /** KOTH main menu and KOTH-styled vanilla menus (buttons, sliders, background). Off restores vanilla. */
        public boolean customMenu = true;
        /** Main menu wallpaper: Nebula, Aurora, Sunset, Ocean or Void. */
        public String menuWallpaper = "Nebula";
        /** Title-menu mini-game: stars caught in total, best combo, best Snake score. */
        public int starsCaught;
        /** Star points caught but not yet sent to the monthly leaderboard. */
        public int starPointsPending;
        /** Take part in the monthly star leaderboard (sends your name and points to the KOTH server). */
        public boolean starLeaderboard = true;
        public int starBestCombo;
        public int snakeBest;
        /** Version whose "What's new" card was dismissed. */
        public String seenChangelog = "";
        public String quickKey = "K";
        /** Dashboard: shorter module rows; descriptions show on hover instead. */
        public boolean compactDashboard;
        /** Volume of KOTH interface sounds, in percent (0-200). */
        public int uiVolume = 115;
        /** Modules opened most recently in the dashboard, newest first. */
        public List<String> recentModules = new ArrayList<>();
        public boolean welcomed;
        /** First-launch setup (look, performance, menu key) finished or skipped. */
        public boolean onboarded;
        public Map<String, ModuleState> modules = new LinkedHashMap<>();
        public Map<String, Profile> profiles = new LinkedHashMap<>();
        /** The config last loaded or created (engine "Loaded" badge); autosave writes into it. */
        public String loadedConfig;
        /** Community Configs server URL; overrides KothCommunityConfigs.API_BASE_URL when set. */
        public String communityApiUrl;
        public boolean configAutosave = true;
        /** When each config was last saved (epoch ms), for "saved 5m ago". */
        public Map<String, Long> configSaved = new LinkedHashMap<>();
        public List<String> friends = new ArrayList<>();
        public boolean friendsSyncedToRuntime;
        public EnumMap<KothHud.Widget, KothHud.Placement> hud = new EnumMap<>(KothHud.Widget.class);
        /** Auto-Config: server address (or "world:<name>") -> config loaded when you join it. */
        public Map<String, String> autoConfigs = new LinkedHashMap<>();
        /** Saved HUD layouts: name -> widget name -> placement. */
        public Map<String, Map<String, KothHud.Placement>> hudLayouts = new LinkedHashMap<>();
        /** Quick Join on the title screen: these server addresses come first. */
        public List<String> pinnedServers = new ArrayList<>();
        /** Your own PvP modes in the modes menu (e.g. "Creeper"): mode name -> module names. */
        public Map<String, List<String>> customModes = new LinkedHashMap<>();
        /** The "custom" theme: accent, glow, background and surface (ARGB). */
        public List<Integer> customPalette = new ArrayList<>(List.of(0xFFB58CFF, 0xFF4B2E83, 0xFF120E1C, 0xFF3A2C55));
        /** The dashboard window is painted with a two-colour gradient instead of flat obsidian. */
        public boolean gradientWindow = false;
        /** Vertical, Horizontal, Diagonal or Reverse diagonal. */
        public String gradientDirection = "Diagonal";
        /** Gradient colours; 0 follows the theme (glow to background). */
        public int gradientStart;
        public int gradientEnd;
        /** Independent theme palette used ONLY by the Dropdown GUI (keeps the main Dashboard untouched). */
        public String dropdownTheme = "dark_purple";
        public int dropdownAccent = 0xFF7C3AED;
        public int dropdownCustomAccent = 0;
        public int dropdownGlassOpacity = 78;
        public boolean dropdownGradient = true;
        /** Flowing wave effect passing through Dropdown panels: Aurora, Silk, Prism, Tide, Sheen, Off. */
        public String panelWaveStyle = "Off";
        /** Speed multiplier for flowing panel waves (0.2 - 2.5). */
        public float panelWaveSpeed = 0.90f;
        /** Intensity of flowing panel waves (0 - 100). */
        public int panelWaveIntensity = 48;
        /** Clean color harmony generating secondary & wave partner tones for the Dropdown GUI. */
        public String colorHarmony = "Deep Violet";
        /** Optional custom secondary accent color (0 = auto from Color Harmony). */
        public int secondaryAccent = 0;
        /** Waves continuously modulate and shift the panel gradient as they travel through. */
        public boolean gradientShift = false;
        /** Speed of dynamic gradient shift (0.2 - 2.5). */
        public float gradientShiftSpeed = 0.75f;
        /** Living glass border & wave glint glow strength (0 - 100). */
        public int borderGlow = 18;
        /** Panel corner roundness in logical pixels (8 - 22). */
        public int panelCornerRadius = 15;
        /** Subtle living breathing transition between primary and secondary accent. */
        public boolean breathingAccent = false;
        /** Where the navigation sits: Left, Right or Top. */
        public String sidebarSide = "Left";
        /** In game, the Dashboard opens as a panel in the world that you point at with the crosshair. */
        public boolean worldGui = false;
        /** Program the app panel showed last (its key opens it again), e.g. "Spotify". */
        public String worldApp = "";
        /** Preferred ClickGUI style: "Dashboard", "Dropdown", "Orbit" or "PvP". */
        public String guiStyle = dev.koth.KothEdition.PVP ? "PvP" : "Dashboard";
        /** PvP GUI: last page, look (light/dark, accents, gradient, opacity) and motion (open animation, sidebar). */
        public String pvpPage = "Combat";
        public boolean pvpLight = false;
        public int pvpAccent = 0xFFA855F7;
        public int pvpAccent2 = 0xFFCF2BF4;
        public boolean pvpGradient = true;
        public String pvpAnimation = "Fade";
        public int pvpAnimSpeed = 446;
        public int pvpOpacity = 59;
        public int pvpSidebarSpeed = 300;
        /** PvP GUI font: one of KothTypography.FAMILIES. */
        public String pvpFont = "Manrope";
        /** Node the Orbit GUI's ring faces when it opens (the last one chosen). */
        public String orbitFocus = "";
        /** Saved state per dropdown column (category or smart column). */
        public Map<String, DropdownColumnState> dropdownColumns = new LinkedHashMap<>();
        /** Active dropdown layout preset: "Grid", "Wing", "Dock", "Focus", or "Custom". */
        public String dropdownLayout = "Grid";
        /** Dropdown GUI scale (0.75 - 1.25). */
        public float dropdownScale = 1.05f;
        /** Dropdown column width in logical pixels (200 - 320). */
        public int dropdownColumnWidth = 248;
        /** Let columns extend smoothly all the way down to the bottom of the screen. */
        public boolean dropdownFillHeight = true;
        /** Maximum body height when Fill Height is off (240 - 960). */
        public int dropdownMaxHeight = 760;
        /** Floating command dock position: "Top" or "Bottom". */
        public String dropdownDockPos = "Top";
        /** Auto-fade other columns while dragging a visual slider or color picker. */
        public boolean dropdownAutoPeek = true;
        /** Subtle velocity-driven card tilt while dragging columns. */
        public boolean dropdownDragTilt = false;
        /** Magnetic edge & gutter snapping while dragging columns. */
        public boolean dropdownSnapGrid = true;
        /** Ambient interactive constellation/glass dust particles behind columns. */
        public boolean dropdownParticles = false;
        /** Subtle living accent shimmer wave across column headers & active modules. */
        public boolean dropdownAccentWave = false;
        /** Show each module's live active Mode value subtly next to its name. */
        public boolean dropdownShowModes = true;
        /** Tactile pitch-scaled slider detents, snap clicks, radial chimes & combo pops. */
        public boolean dropdownAudioHaptics = true;
        /** Compact module rows inside dropdown columns. */
        public boolean dropdownCompact = false;
        /** Live smart virtual columns toggled from the command dock. */
        public boolean dropdownShowFavoritesCol = false;
        public boolean dropdownShowActiveCol = false;
        public boolean dropdownShowLoadoutsCol = false;
        /** Blatancy risk ceiling filter in dropdown (10 = show all, 1-9 = dim/filter riskier modules). */
        public int dropdownMaxRisk = 10;
        /** Pinned modules that float to the top of their dropdown column. */
        public List<String> pinnedModules = new ArrayList<>();
        /** Starred favorite dance IDs shown on the Emote Wheel Favorites page. */
        public List<String> favoriteEmotes = new ArrayList<>();
        /** Direct hotkeys bound to individual dances (emote id -> GLFW key code). */
        public Map<String, Integer> emoteKeybinds = new LinkedHashMap<>();
        /** Keybind assigned directly to the Emotes module in Keybinds / ClickGUI (-1 = unbound). */
        public int emoteModuleKey = -1;
        /** Internal schema marker so best defaults apply smoothly once on upgrade. */
        public int dropdownVersion = 6;
        /** How both GUIs change colour when the theme changes: Smooth Morph, Radial Ripple or Diagonal Sweep. */
        public String themeTransition = "Smooth Morph";
        /** Surface finish for every theme: Frosted Obsidian, Velvet Matte, Obsidian OLED or Elevated Soft. */
        public String themeMaterial = "Frosted Obsidian";
        /** Hovering a theme card previews it across the whole GUI. */
        public boolean themeHoverPreview = true;
        /** Theme morph length in milliseconds (160 - 900). */
        public int themeMorphMs = 360;
        /** Dashboard module layout: Auto, List, 2 Columns or 3 Columns. */
        public String dashboardGrid = "Auto";
        /** Dropdown category bar under the search bar: Single opens one panel at a time, Multi any combination. */
        public String dropdownSelectorMode = "Multi";
        /** Category and smart panels open in the dropdown (null = every category). */
        public List<String> dropdownOpenPanels;
        /** Shows the category bar under the dropdown search bar. */
        public boolean dropdownSelectorBar = true;
        /** HUD editor: widgets snap to a grid on the preview (Shift drags freely). */
        public boolean hudEditorGrid = true;
        /** HUD editor grid: columns across the preview (20 coarse, 32 normal, 48 fine). */
        public int hudGridDivisions = 32;
        /** Interface font for the menus, HUD and notices: Inter, DM Sans or System. */
        public String uiFont = "Inter";
        /** Glow colour of the current dashboard theme (0 = not known yet); the ArrayList "Theme" colours use it. */
        public int themeGlow;
        /** The lyrics card sits under the Spotify card and moves with it (dragging it unhooks it). */
        public boolean lyricsAttached = true;
        /** Dropdown: module settings open under the row ("Inline") or slide over the whole panel ("Slide-In"). */
        public String dropdownSettingsStyle = "Inline";
        /** Dropdown: the Combat and Visuals panels are split into sub-sections that can be folded. */
        public boolean dropdownSubgroups = true;
        /** Folded Dropdown sub-sections, as "Category/Sub-group". */
        public List<String> foldedSubgroups = new ArrayList<>();
        /** Saved Dropdown workspaces: which panels are open, where they sit and how they are set up. */
        public Map<String, DropdownWorkspace> dropdownWorkspaces = new LinkedHashMap<>();
        /** Risk colours a colour-blind player can tell apart (blue, yellow, orange) instead of green to red. */
        public boolean colorblindRisk;
        /** FPS guard: heavy GUI effects (blur, particles, glows) switch off while the FPS stays under the threshold. */
        public boolean fpsGuard;
        public int fpsGuardThreshold = 60;
        /** A faint light runs along card and panel borders near the mouse. */
        public boolean cursorEdgeReveal = true;
    }

    /** A saved Dropdown arrangement (open panels, their positions and options), loaded with one click. */
    public static final class DropdownWorkspace {
        public List<String> openPanels = new ArrayList<>();
        public boolean favorites, active, loadouts;
        public String selectorMode = "Multi";
        public String layout = "Grid";
        public String settingsStyle = "Inline";
        public Map<String, DropdownColumnState> columns = new LinkedHashMap<>();
        public long savedAt;
    }

    public static final class DropdownColumnState {
        public float x = -1;
        public float y = -1;
        public boolean collapsed;
        public boolean locked;
        public String sort = "Default";
    }

    public static final class ModuleState {
        public boolean enabled;
        public boolean explicitlySet;
        public boolean favorite;
        public Map<String, JsonElement> options = new LinkedHashMap<>();
    }

    public record Profile(Map<String, ModuleState> modules, String theme, int accent, int customAccent, int opacity,
                   Boolean translucent, Boolean frosted, Boolean ambient, Boolean classicSwitch,
                   Map<KothHud.Widget, KothHud.Placement> hud, Integer hudOpacity, Boolean compactHud,
                   Map<String, KothModuleBackend.LiveState> runtimeModules, Boolean showHud, PvpLook pvpLook) {}

    /** How the PvP GUI looks (its Themes page). Null in configs saved before it was part of a config. */
    public record PvpLook(boolean light, int accent, int accent2, boolean gradient, String animation, int animSpeed,
                          int opacity, int sidebarSpeed, String font) {
        static PvpLook of(Preferences from) {
            return new PvpLook(from.pvpLight, from.pvpAccent, from.pvpAccent2, from.pvpGradient, from.pvpAnimation, from.pvpAnimSpeed,
                from.pvpOpacity, from.pvpSidebarSpeed, from.pvpFont);
        }
        void applyTo(Preferences to) {
            to.pvpLight = light;
            to.pvpAccent = accent;
            to.pvpAccent2 = accent2;
            to.pvpGradient = gradient;
            to.pvpAnimation = animation;
            to.pvpAnimSpeed = animSpeed;
            to.pvpOpacity = opacity;
            to.pvpSidebarSpeed = sidebarSpeed;
            to.pvpFont = font;
            repairPvpLook(to);
        }
    }

    public Profile snapshot() {
        var state = preferences;
        var profile = new Profile(state.modules, state.dashboardTheme, state.dashboardAccent, state.customAccent, state.glassOpacity,
            state.translucent, state.frosted, state.ambient, state.classicSwitch, state.hud, state.hudOpacity, state.compactHud,
            KothRuntimeModules.snapshotRuntime(), state.showHud, PvpLook.of(state));
        return JSON.fromJson(JSON.toJson(profile), Profile.class);
    }

    /** What the last {@link #apply} could not set (modules that would not switch, options that were refused). */
    public List<String> lastApplyProblems = List.of();

    public void apply(Profile saved) {
        if (saved == null) return;
        Profile copy = JSON.fromJson(JSON.toJson(saved), Profile.class);
        // Settings saved by another version with a different type or range fall back to their default here,
        // instead of making the module fail when it reads them.
        var dropped = KothConfigFiles.validateOptions(copy, snapshot());
        if (!dropped.isEmpty()) LoggerFactory.getLogger("KOTH").info("Config settings reset to default: {}", dropped);
        Map<String, ModuleState> previous = preferences.modules;
        var next = copy.modules == null ? new LinkedHashMap<String, ModuleState>() : new LinkedHashMap<>(copy.modules);
        migrateWings(next);
        // Modules the PvP edition hides never run in it: a config made elsewhere must not switch them on.
        for (String hidden : KothRuntimeModules.hiddenModules()) {
            var state = next.get(hidden);
            if (state != null) state.enabled = false;
            if (copy.runtimeModules != null) copy.runtimeModules.remove(hidden);
        }
        // Favorites are a dashboard preference, not part of a setup.
        previous.forEach((name, state) -> {
            if (state == null) return;
            var target = next.get(name);
            if (target != null) target.favorite = state.favorite;
            else {
                // A module the config leaves out is off in that setup (shared configs drop modules that are off,
                // older configs predate newer modules); its keybind and settings stay as they were.
                var kept = JSON.fromJson(JSON.toJson(state), ModuleState.class);
                if (kept.options == null) kept.options = new LinkedHashMap<>();
                if (kept.explicitlySet || !"Notifications".equals(name)) kept.enabled = false;
                next.put(name, kept);
            }
        });
        boolean classicLayout = dev.koth.hud.pill.PillHud.enabled() && (copy.hud == null || !copy.hud.containsKey(KothHud.Widget.ISLAND));
        var list = next.get(dev.koth.hud.KothArrayList.NAME);
        var listBefore = previous.get(dev.koth.hud.KothArrayList.NAME);
        if (classicLayout && list != null && listBefore != null) list.enabled = listBefore.enabled;
        preferences.modules = next;
        KothRuntimeModules.noticeProfileChanges(previous, preferences.modules);
        preferences.dashboardTheme = copy.theme;
        preferences.dashboardAccent = copy.accent;
        preferences.customAccent = copy.customAccent;
        preferences.glassOpacity = copy.opacity;
        if (copy.translucent != null) preferences.translucent = copy.translucent;
        if (copy.frosted != null) preferences.frosted = copy.frosted;
        if (copy.ambient != null) preferences.ambient = copy.ambient;
        if (copy.classicSwitch != null) preferences.classicSwitch = copy.classicSwitch;
        // A config saved before the pill HUD holds places for the classic widgets; they would scramble the pill layout.
        boolean fits = copy.hud != null && (!dev.koth.hud.pill.PillHud.enabled() || copy.hud.containsKey(KothHud.Widget.ISLAND));
        if (fits) copy.hud.forEach((widget, placement) -> {
            if (placement != null && dev.koth.hud.pill.PillHud.fromConfig(widget, copy.hud)) preferences.hud.put(widget, placement);
        });
        if (copy.hudOpacity != null) preferences.hudOpacity = Math.clamp(copy.hudOpacity, 45, 100);
        if (copy.compactHud != null) preferences.compactHud = copy.compactHud;
        // Without a layout that fits, the config says nothing about this HUD: it must not hide it either.
        if (fits && copy.showHud != null) KothRuntimeModules.setEnabled(KothRuntimeModules.SHOW_HUD, copy.showHud);
        if (copy.pvpLook != null) copy.pvpLook.applyTo(preferences);
        var problems = new ArrayList<String>(KothRuntimeModules.applyRuntime(copy.runtimeModules));
        KothPvpCrystalEvents.profileApplied();
        for (var entry : preferences.modules.entrySet()) {
            String name = entry.getKey();
            var state = entry.getValue();
            if (state == null || !KothRuntimeModules.implemented(name) || KothRuntimeModules.runtimeSource(name) != null) continue;
            boolean wanted = KothRuntimeModules.SHOW_HUD.equals(name) ? preferences.showHud
                : state.enabled || "Notifications".equals(name) && !state.explicitlySet;
            if (KothRuntimeModules.enabled(name) != wanted) problems.add(name + (wanted ? " would not turn on" : " would not turn off"));
        }
        lastApplyProblems = List.copyOf(problems);
        if (!problems.isEmpty()) LoggerFactory.getLogger("KOTH").warn("Config applied with problems: {}", problems);
        save();
    }

    /**
     * "Reset all modules": every module off and every module setting back to its default. Keybinds, favorites,
     * the theme, HUD layout and saved configs stay. Goes through {@link #apply} so a failure rolls back.
     */
    public boolean resetAllModules() {
        Profile backup = snapshot();
        Profile current = snapshot();
        var modules = new LinkedHashMap<String, ModuleState>();
        if (current.modules() != null) current.modules().forEach((name, state) -> {
            if (state == null) return;
            var fresh = new ModuleState();
            fresh.favorite = state.favorite;
            // "__" options are binds and format markers, not settings.
            if (state.options != null) state.options.forEach((key, value) -> { if (key.startsWith("__")) fresh.options.put(key, value); });
            modules.put(name, fresh);
        });
        var runtime = new LinkedHashMap<String, KothModuleBackend.LiveState>();
        if (current.runtimeModules() != null) current.runtimeModules().forEach((name, state) ->
            runtime.put(name, new KothModuleBackend.LiveState(false, state == null ? null : state.key(), new LinkedHashMap<>())));
        Profile reset = new Profile(modules, current.theme(), current.accent(), current.customAccent(), current.opacity(),
            current.translucent(), current.frosted(), current.ambient(), current.classicSwitch(), current.hud(),
            current.hudOpacity(), current.compactHud(), runtime, current.showHud(), current.pvpLook());
        boolean autosave = preferences.configAutosave;
        preferences.configAutosave = false;
        try {
            apply(reset);
            preferences.loadedConfig = null;
            return true;
        } catch (RuntimeException failure) {
            LoggerFactory.getLogger("KOTH").warn("Reset all modules failed, rolling back", failure);
            try { apply(backup); } catch (RuntimeException ignored) {}
            return false;
        } finally {
            preferences.configAutosave = autosave;
            save();
        }
    }

    public void resetHudPositions() {
        for (KothHud.Widget widget : KothHud.Widget.values()) {
            var placement = preferences.hud.get(widget);
            var start = widget.defaultPlacement();
            placement.x = start.x;
            placement.y = start.y;
            placement.scale = start.scale;
        }
    }

    private int themeIndex() {
        int selected = preferences.theme;
        return selected >= 0 && selected < PALETTES.length ? selected : preferences.mint ? 0 : 1;
    }

    public int accent() { return KothAdaptiveAccent.animate(preferences, KothAdaptiveAccent.apply(preferences, chosenAccent())); }
    /** The accent you picked (theme or custom), before Adaptive accent. */
    public int chosenAccent() { return preferences.customAccent != 0 ? preferences.customAccent : preferences.dashboardAccent; }
    /** Independent accent color used by the Dropdown GUI (keeps the main Dashboard untouched). */
    public int dropdownAccent() {
        int c = preferences.dropdownCustomAccent != 0 ? preferences.dropdownCustomAccent : preferences.dropdownAccent;
        return KothAdaptiveAccent.animate(preferences, c == 0 ? 0xFF7C3AED : (c | 0xFF000000));
    }
    public String themeName() { return PALETTES[themeIndex()].name; }
    public void cycleTheme(int direction) {
        preferences.theme = Math.floorMod(themeIndex() + direction, PALETTES.length);
        save();
    }

    private static void migrateWings(Map<String, ModuleState> modules) {
        modules.values().removeIf(java.util.Objects::isNull);
        KothLegacyData.migrateOptions(modules);
        for (var state : modules.values()) {
            if (state.options == null) state.options = new LinkedHashMap<>();
            state.options.values().removeIf(value -> value == null || value.isJsonNull());
        }
        if (modules.containsKey(KothWings.MODULE)) return;
        var old = modules.get(KothWings.NAME);
        if (old == null) return;
        var combined = new ModuleState();
        combined.enabled = old.enabled;
        combined.explicitlySet = old.explicitlySet;
        combined.favorite = old.favorite;
        if (old.options != null) combined.options.putAll(old.options);
        modules.put(KothWings.MODULE, combined);
    }

    private Preferences read() {
        if (Files.isRegularFile(path)) {
            try (var reader = Files.newBufferedReader(path)) {
                Preferences saved = JSON.fromJson(reader, Preferences.class);
                if (saved != null) {
                    repair(saved);
                    return saved;
                }
            } catch (IOException | RuntimeException error) {
                LoggerFactory.getLogger("KOTH").warn("Could not read interface preferences", error);
            }
        }
        return new Preferences();
    }

    /** Fills missing collections and puts every out-of-range value back in range (after loading or importing). */
    private static void repair(Preferences saved) {
        if (!List.of("K", "J", "G").contains(saved.quickKey == null ? "" : saved.quickKey)) saved.quickKey = "K";
        if (saved.hud == null) saved.hud = new EnumMap<>(KothHud.Widget.class);
        if (saved.modules == null) saved.modules = new LinkedHashMap<>();
        migrateWings(saved.modules);
        if (saved.profiles == null) saved.profiles = new LinkedHashMap<>();
        if (saved.configSaved == null) saved.configSaved = new LinkedHashMap<>();
        if (saved.loadedConfig != null && !saved.profiles.containsKey(saved.loadedConfig)) saved.loadedConfig = null;
        if (saved.friends == null) saved.friends = new ArrayList<>();
        if (saved.autoConfigs == null) saved.autoConfigs = new LinkedHashMap<>();
        if (saved.hudLayouts == null) saved.hudLayouts = new LinkedHashMap<>();
        if (saved.pinnedServers == null) saved.pinnedServers = new ArrayList<>();
        if (saved.customModes == null) saved.customModes = new LinkedHashMap<>();
        if (!"Dashboard".equals(saved.guiStyle) && !"Dropdown".equals(saved.guiStyle) && !"Orbit".equals(saved.guiStyle)
            && !"PvP".equals(saved.guiStyle)) saved.guiStyle = "Dashboard";
        if (saved.pvpPage == null || saved.pvpPage.isBlank()) saved.pvpPage = "Combat";
        repairPvpLook(saved);
        if (saved.orbitFocus == null) saved.orbitFocus = "";
        if (saved.dropdownColumns == null) saved.dropdownColumns = new LinkedHashMap<>();
        if (saved.dropdownLayout == null || saved.dropdownLayout.isBlank()) saved.dropdownLayout = "Grid";
        if (!Float.isFinite(saved.dropdownScale) || saved.dropdownScale < .75f || saved.dropdownScale > 1.25f) saved.dropdownScale = 1.05f;
        if (saved.dropdownColumnWidth < 200 || saved.dropdownColumnWidth > 320) saved.dropdownColumnWidth = 248;
        if (saved.dropdownMaxHeight < 240 || saved.dropdownMaxHeight > 960) saved.dropdownMaxHeight = 760;
        if (!"Bottom".equals(saved.dropdownDockPos)) saved.dropdownDockPos = "Top";
        if (saved.dropdownMaxRisk < 1 || saved.dropdownMaxRisk > 10) saved.dropdownMaxRisk = 10;
        if (saved.pinnedModules == null) saved.pinnedModules = new ArrayList<>();
        if (saved.themeTransition == null) saved.themeTransition = "Smooth Morph";
        if (saved.themeMaterial == null) saved.themeMaterial = "Frosted Obsidian";
        if (saved.themeMorphMs < 160 || saved.themeMorphMs > 900) saved.themeMorphMs = 360;
        if (saved.dashboardGrid == null) saved.dashboardGrid = "Auto";
        if (saved.hudGridDivisions < 12 || saved.hudGridDivisions > 64) saved.hudGridDivisions = 32;
        if (!KothTypography.FAMILIES.contains(saved.uiFont == null ? "" : saved.uiFont)) saved.uiFont = "Inter";
        if (!"Single".equals(saved.dropdownSelectorMode)) saved.dropdownSelectorMode = "Multi";
        if (saved.favoriteEmotes == null) saved.favoriteEmotes = new ArrayList<>();
        if (saved.emoteKeybinds == null) saved.emoteKeybinds = new LinkedHashMap<>();
        if (saved.dropdownTheme == null || saved.dropdownTheme.isBlank()) saved.dropdownTheme = "dark_purple";
        if (saved.dropdownAccent == 0) saved.dropdownAccent = 0xFF7C3AED;
        if (saved.dropdownGlassOpacity < 20 || saved.dropdownGlassOpacity > 95) saved.dropdownGlassOpacity = 78;
        if (saved.panelWaveStyle == null || !KothPanelWaves.WAVE_STYLES.contains(saved.panelWaveStyle)) saved.panelWaveStyle = "Aurora";
        if (!Float.isFinite(saved.panelWaveSpeed) || saved.panelWaveSpeed < .2f || saved.panelWaveSpeed > 2.5f) saved.panelWaveSpeed = 0.90f;
        if (saved.panelWaveIntensity < 0 || saved.panelWaveIntensity > 100) saved.panelWaveIntensity = 48;
        if (saved.colorHarmony == null || !KothPanelWaves.HARMONIES.contains(saved.colorHarmony)) saved.colorHarmony = "Deep Violet";
        if (!Float.isFinite(saved.gradientShiftSpeed) || saved.gradientShiftSpeed < .2f || saved.gradientShiftSpeed > 2.5f) saved.gradientShiftSpeed = 0.75f;
        if (saved.borderGlow < 0 || saved.borderGlow > 100) saved.borderGlow = 42;
        if (saved.panelCornerRadius < 8 || saved.panelCornerRadius > 22) saved.panelCornerRadius = 15;
        if (saved.dropdownVersion < 3) {
            saved.dropdownFillHeight = true;
            saved.dropdownParticles = true;
            saved.dropdownAccentWave = true;
            saved.dropdownShowModes = true;
            saved.dropdownAudioHaptics = true;
            saved.dropdownAutoPeek = true;
            saved.dropdownDragTilt = true;
            saved.dropdownSnapGrid = true;
            saved.dropdownScale = 1.05f;
            saved.dropdownColumnWidth = 248;
            saved.dropdownMaxHeight = 760;
            if (saved.uiVolume == 100) saved.uiVolume = 115;
            saved.dropdownVersion = 3;
        }
        if (saved.dropdownVersion < 5) {
            // Restore original Dashboard defaults untouched
            if ("obsidian".equals(saved.dashboardTheme) && saved.customAccent == 0) {
                saved.dashboardTheme = "rose";
                saved.dashboardAccent = 0xFFCE9BB9;
            }
            saved.gradientWindow = false;
            if (saved.glassOpacity == 62) saved.glassOpacity = 58;
            // Apply deep Dark Purple (dunkel lila) look exclusively to Dropdown GUI
            saved.dropdownTheme = "dark_purple";
            saved.dropdownAccent = 0xFF7C3AED;
            saved.dropdownCustomAccent = 0;
            saved.dropdownGlassOpacity = 78;
            saved.dropdownGradient = true;
            saved.panelWaveStyle = "Aurora";
            saved.panelWaveSpeed = 0.90f;
            saved.panelWaveIntensity = 48;
            saved.colorHarmony = "Deep Violet";
            saved.secondaryAccent = 0;
            saved.gradientShift = true;
            saved.gradientShiftSpeed = 0.75f;
            saved.borderGlow = 42;
            saved.panelCornerRadius = 15;
            saved.breathingAccent = true;
            saved.dropdownVersion = 5;
        }
        if (saved.dropdownVersion < 6) {
            // Calm by default: no particles, waves, shimmer, tilt, breathing or ambient wash. The Fancy look in the
            // dashboard still turns them back on.
            saved.dropdownParticles = false;
            saved.dropdownAccentWave = false;
            saved.dropdownDragTilt = false;
            saved.breathingAccent = false;
            saved.gradientShift = false;
            saved.panelWaveStyle = "Off";
            saved.borderGlow = 18;
            saved.ambient = false;
            saved.dropdownVersion = 6;
        }
        if (!"Slide-In".equals(saved.dropdownSettingsStyle)) saved.dropdownSettingsStyle = "Inline";
        if (saved.foldedSubgroups == null) saved.foldedSubgroups = new ArrayList<>();
        if (saved.dropdownWorkspaces == null) saved.dropdownWorkspaces = new LinkedHashMap<>();
        saved.dropdownWorkspaces.values().removeIf(java.util.Objects::isNull);
        for (var workspace : saved.dropdownWorkspaces.values()) {
            if (workspace.openPanels == null) workspace.openPanels = new ArrayList<>();
            if (workspace.columns == null) workspace.columns = new LinkedHashMap<>();
            workspace.columns.values().removeIf(java.util.Objects::isNull);
            if (!"Single".equals(workspace.selectorMode)) workspace.selectorMode = "Multi";
            if (workspace.layout == null || workspace.layout.isBlank()) workspace.layout = "Grid";
            if (!"Slide-In".equals(workspace.settingsStyle)) workspace.settingsStyle = "Inline";
        }
        if (saved.fpsGuardThreshold < 20 || saved.fpsGuardThreshold > 240) saved.fpsGuardThreshold = 60;
    }

    /**
     * Preferences that are not part of how the GUI looks and is laid out: the module setup, configs, friends,
     * account names, counters and one-time flags. GUI preference exports leave them out and imports never touch them.
     */
    private static final java.util.Set<String> NOT_GUI = java.util.Set.of("modules", "profiles", "loadedConfig", "configSaved",
        "communityApiUrl", "configAutosave", "friends", "friendsSyncedToRuntime", "discordAppId", "discordName", "minecraftName",
        "profileSource", "discordPresence", "discordShowServer", "starsCaught", "starPointsPending", "starLeaderboard",
        "starBestCombo", "snakeBest", "seenChangelog", "welcomed", "onboarded", "dropdownVersion", "customModes",
        "favoriteEmotes", "emoteKeybinds", "emoteModuleKey", "streamproof");

    /** Every GUI preference (look, layouts, HUD, workspaces, comfort options) as JSON. */
    public JsonObject guiPreferences() {
        var all = JSON.toJsonTree(preferences).getAsJsonObject();
        var out = new JsonObject();
        for (var entry : all.entrySet()) if (!NOT_GUI.contains(entry.getKey())) out.add(entry.getKey(), entry.getValue());
        return out;
    }

    /**
     * Applies GUI preferences from {@link #guiPreferences()}: unknown and non-GUI fields are ignored and every value is
     * checked like a loaded file. Returns how many preferences were read, or -1 when the JSON holds none.
     */
    public int applyGuiPreferences(JsonObject incoming) {
        if (incoming == null) return -1;
        var merged = JSON.toJsonTree(preferences).getAsJsonObject();
        int used = 0;
        for (var entry : incoming.entrySet()) {
            if (NOT_GUI.contains(entry.getKey()) || !merged.has(entry.getKey())) continue;
            merged.add(entry.getKey(), entry.getValue());
            used++;
        }
        if (used == 0) return -1;
        Preferences next;
        try {
            next = JSON.fromJson(merged, Preferences.class);
        } catch (RuntimeException invalid) {
            return -1;
        }
        if (next == null) return -1;
        repair(next);
        for (var field : Preferences.class.getFields()) {
            int modifiers = field.getModifiers();
            if (java.lang.reflect.Modifier.isStatic(modifiers) || java.lang.reflect.Modifier.isFinal(modifiers)
                || NOT_GUI.contains(field.getName())) continue;
            try {
                field.set(preferences, field.get(next));
            } catch (IllegalAccessException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
        save();
        return used;
    }

    /** Writes the GUI preferences to config/koth-exports/ and returns the file. */
    public Path exportGuiPreferencesFile() throws IOException {
        Path folder = path.getParent().resolve("koth-exports");
        Files.createDirectories(folder);
        String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        Path file = folder.resolve("gui-preferences-" + stamp + ".json");
        Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(guiPreferences()));
        return file;
    }

    private static void repairPvpLook(Preferences saved) {
        if (!"Tilt".equals(saved.pvpAnimation)) saved.pvpAnimation = "Fade";
        saved.pvpAnimSpeed = Math.clamp(saved.pvpAnimSpeed, 100, 1000);
        saved.pvpOpacity = Math.clamp(saved.pvpOpacity, 20, 100);
        saved.pvpSidebarSpeed = Math.clamp(saved.pvpSidebarSpeed, 50, 600);
        if (saved.pvpFont == null || !dev.koth.render.KothTypography.FAMILIES.contains(saved.pvpFont)) saved.pvpFont = "Manrope";
        if ((saved.pvpAccent >>> 24) == 0) saved.pvpAccent = 0xFFA855F7;
        if ((saved.pvpAccent2 >>> 24) == 0) saved.pvpAccent2 = 0xFFCF2BF4;
    }

    private long lastAutosave;
    public void save() {
        autosaveLoaded(false);
        try { saveChecked(); }
        catch (IOException error) {
            LoggerFactory.getLogger("KOTH").warn("Could not save interface preferences", error);
            retrySave();
        }
    }

    private boolean saveRetryQueued;

    /** The file was locked by another program for longer than {@link #replace} waits: try again in a few seconds. */
    private void retrySave() {
        if (saveRetryQueued) return;
        saveRetryQueued = true;
        java.util.concurrent.CompletableFuture.delayedExecutor(3, java.util.concurrent.TimeUnit.SECONDS).execute(() ->
            net.minecraft.client.MinecraftClient.getInstance().execute(() -> { saveRetryQueued = false; save(); }));
    }

    /**
     * Puts the new file in place. Windows refuses while an antivirus, backup tool or editor holds the old one, usually
     * for a few milliseconds, so it waits and tries again before giving up.
     */
    private static void replace(Path temporary, Path target) throws IOException {
        for (int attempt = 0; ; attempt++) {
            try {
                try {
                    Files.move(temporary, target, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                    Files.move(temporary, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (java.nio.file.FileSystemException locked) {
                if (attempt >= 4) throw locked;
                try { Thread.sleep(10L << attempt); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw locked; }
            }
        }
    }

    public void saveChecked() throws IOException {
            Files.createDirectories(path.getParent());
            KothSafeMode.backup(path);
            Path temporary = Files.createTempFile(path.getParent(), "koth-ui-", ".tmp");
            try {
                Files.writeString(temporary, JSON.toJson(preferences));
                replace(temporary, path);
            } finally {
                Files.deleteIfExists(temporary);
            }
    }

    public String importConfig(Path file) throws IOException {
        if (Files.size(file) > 2L * 1024 * 1024) throw new IOException("File exceeds 2 MB");
        var imported = KothConfigFiles.read(file);
        var dropped = KothConfigFiles.validateOptions(imported.profile(), snapshot());
        if (!dropped.isEmpty()) LoggerFactory.getLogger("KOTH").info("Imported config: settings reset to default: {}", dropped);
        String name = KothConfigFiles.uniqueName(imported.name(), preferences.profiles);
        preferences.profiles.put(name, imported.profile());
        preferences.configSaved.put(name, System.currentTimeMillis());
        try { saveChecked(); }
        catch (IOException failure) { preferences.profiles.remove(name); preferences.configSaved.remove(name); throw failure; }
        return name;
    }

    // ---- Configs (same behaviour as the engine's local config browser) ----------------------------------

    /** Writes the current setup into the loaded config when autosave is on. */
    private void autosaveLoaded(boolean force) {
        String loaded = preferences.loadedConfig;
        if (!preferences.configAutosave || loaded == null || !preferences.profiles.containsKey(loaded)) return;
        long now = System.currentTimeMillis();
        if (!force && now - lastAutosave < 1000) return;
        lastAutosave = now;
        try {
            preferences.profiles.put(loaded, snapshot());
            preferences.configSaved.put(loaded, now);
        } catch (RuntimeException error) {
            LoggerFactory.getLogger("KOTH").warn("Config autosave failed", error);
        }
    }

    /** Null when the name is usable, else the reason (engine wording). */
    public String configNameProblem(String name, String ignoring) {
        String clean = name == null ? "" : name.strip();
        if (clean.length() < 3) return "Name must be at least 3 characters";
        if (clean.length() > 32) return "Name is too long";
        for (String existing : preferences.profiles.keySet()) {
            if (existing.equalsIgnoreCase(clean) && !existing.equals(ignoring)) return "Try a different name.";
        }
        return null;
    }

    /** "New": snapshot of the current setup, becomes the loaded config. */
    public void createConfig(String name) throws IOException {
        String clean = name.strip();
        String problem = configNameProblem(clean, null);
        if (problem != null) throw new IOException(problem);
        String previousLoaded = preferences.loadedConfig;
        preferences.profiles.put(clean, snapshot());
        preferences.configSaved.put(clean, System.currentTimeMillis());
        preferences.loadedConfig = clean;
        try { saveChecked(); }
        catch (IOException failure) {
            preferences.profiles.remove(clean);
            preferences.configSaved.remove(clean);
            preferences.loadedConfig = previousLoaded;
            throw failure;
        }
        baseline = preferences.profiles.get(clean);
    }

    /** "Save": overwrite a config with the current setup. */
    public void overwriteConfig(String name) throws IOException {
        Profile previous = preferences.profiles.get(name);
        if (previous == null) throw new IOException("Config not found");
        preferences.profiles.put(name, snapshot());
        preferences.configSaved.put(name, System.currentTimeMillis());
        try { saveChecked(); }
        catch (IOException failure) { preferences.profiles.put(name, previous); throw failure; }
        if (name.equals(preferences.loadedConfig)) baseline = preferences.profiles.get(name);
    }

    /** "Load": apply a config; if anything fails, the previous setup is restored ("Rolled back safely"). */
    public boolean loadConfig(String name) throws IOException {
        Profile target = preferences.profiles.get(name);
        if (target == null) throw new IOException("Config not found");
        autosaveLoaded(true);
        Profile backup = snapshot();
        String previousLoaded = preferences.loadedConfig;
        boolean autosave = preferences.configAutosave;
        preferences.configAutosave = false; // never autosave a half-applied config
        try {
            apply(target);
            preferences.loadedConfig = name;
            baseline = snapshot();
            return true;
        } catch (RuntimeException failure) {
            LoggerFactory.getLogger("KOTH").warn("Config apply failed, rolling back", failure);
            try { apply(backup); } catch (RuntimeException ignored) {}
            preferences.loadedConfig = previousLoaded;
            return false;
        } finally {
            preferences.configAutosave = autosave;
            save();
        }
    }

    /** "Rename", keeping the list order and the loaded badge. */
    public void renameConfig(String from, String to) throws IOException {
        String clean = to.strip();
        if (!preferences.profiles.containsKey(from)) throw new IOException("Config not found");
        String problem = configNameProblem(clean, from);
        if (problem != null) throw new IOException(problem);
        var renamed = new LinkedHashMap<String, Profile>();
        preferences.profiles.forEach((key, value) -> renamed.put(key.equals(from) ? clean : key, value));
        var times = new LinkedHashMap<String, Long>();
        preferences.configSaved.forEach((key, value) -> times.put(key.equals(from) ? clean : key, value));
        var oldProfiles = preferences.profiles;
        var oldTimes = preferences.configSaved;
        String oldLoaded = preferences.loadedConfig;
        preferences.profiles = renamed;
        preferences.configSaved = times;
        if (from.equals(oldLoaded)) preferences.loadedConfig = clean;
        if (preferences.autoConfigs != null) preferences.autoConfigs.replaceAll((server, config) -> config.equals(from) ? clean : config);
        try { saveChecked(); }
        catch (IOException failure) {
            preferences.profiles = oldProfiles;
            preferences.configSaved = oldTimes;
            preferences.loadedConfig = oldLoaded;
            throw failure;
        }
    }

    public void deleteConfig(String name) throws IOException {
        Profile removed = preferences.profiles.remove(name);
        if (removed == null) throw new IOException("Config not found");
        Long time = preferences.configSaved.remove(name);
        String oldLoaded = preferences.loadedConfig;
        if (name.equals(oldLoaded)) preferences.loadedConfig = null;
        if (preferences.autoConfigs != null) preferences.autoConfigs.values().removeIf(name::equals);
        try { saveChecked(); }
        catch (IOException failure) {
            preferences.profiles.put(name, removed);
            if (time != null) preferences.configSaved.put(name, time);
            preferences.loadedConfig = oldLoaded;
            throw failure;
        }
    }

    /** The setup as it was right after the loaded config was loaded or saved (null until then in this session). */
    private Profile baseline;

    /** True when switching configs now would lose changes: autosave is off and the setup is not in the loaded config. */
    public boolean unsavedChanges() {
        String loaded = preferences.loadedConfig;
        Profile saved = loaded == null ? null : preferences.profiles.get(loaded);
        if (saved == null) return true;
        if (preferences.configAutosave) return false;
        return differs(baseline != null ? baseline : saved, snapshot());
    }

    /** Compares what both setups know; a module or setting only one of them lists is not a change, unless it is on. */
    private static boolean differs(Profile saved, Profile now) {
        var hidden = KothRuntimeModules.hiddenModules();
        if (now.modules() != null) for (var entry : now.modules().entrySet()) {
            var state = entry.getValue();
            if (state == null || hidden.contains(entry.getKey()) || KothRuntimeModules.engineOwned(entry.getKey())) continue;
            var before = saved.modules() == null ? null : saved.modules().get(entry.getKey());
            if (state.enabled != (before != null && before.enabled)) return true;
            if (before != null && optionsDiffer(before.options, state.options)) return true;
        }
        if (now.runtimeModules() != null && saved.runtimeModules() != null) for (var entry : now.runtimeModules().entrySet()) {
            var state = entry.getValue();
            if (state == null || hidden.contains(entry.getKey())) continue;
            var before = saved.runtimeModules().get(entry.getKey());
            if (Boolean.TRUE.equals(state.enabled()) != (before != null && Boolean.TRUE.equals(before.enabled()))) return true;
            if (before == null) continue;
            if (before.key() != null && !before.key().equals(state.key())) return true;
            if (optionsDiffer(before.options(), state.options())) return true;
        }
        if (now.hud() != null && saved.hud() != null) for (var entry : now.hud().entrySet()) {
            var before = saved.hud().get(entry.getKey());
            if (before != null && !JSON.toJsonTree(before).equals(JSON.toJsonTree(entry.getValue()))) return true;
        }
        return saved.pvpLook() != null && !saved.pvpLook().equals(now.pvpLook());
    }

    private static boolean optionsDiffer(Map<String, JsonElement> before, Map<String, JsonElement> now) {
        if (before == null || now == null) return false;
        for (var entry : now.entrySet()) {
            JsonElement old = before.get(entry.getKey());
            if (old != null && !old.equals(entry.getValue())) return true;
        }
        return false;
    }

    /** Keeps the current setup as "Before auto-load" (one slot) so an automatic config switch never loses changes. */
    void keepBeforeAutoLoad() {
        if (!unsavedChanges()) return;
        String name = "Before auto-load";
        preferences.profiles.put(name, snapshot());
        preferences.configSaved.put(name, System.currentTimeMillis());
    }

    private record Counted(Profile profile, int count) {}
    private final Map<String, Counted> counted = new java.util.HashMap<>();

    /** Modules a config switches on in this edition: KOTH's own and the engine's. */
    public int enabledModules(String name) {
        Profile profile = preferences.profiles.get(name);
        if (profile == null) return 0;
        Counted known = counted.get(name);
        if (known != null && known.profile() == profile) return known.count();
        var hidden = KothRuntimeModules.hiddenModules();
        int count = 0;
        if (profile.modules() != null) for (var entry : profile.modules().entrySet())
            if (entry.getValue() != null && entry.getValue().enabled && !hidden.contains(entry.getKey())
                && !(profile.runtimeModules() != null && KothRuntimeModules.engineOwned(entry.getKey()))) count++;
        if (profile.runtimeModules() != null) for (var entry : profile.runtimeModules().entrySet())
            if (entry.getValue() != null && Boolean.TRUE.equals(entry.getValue().enabled()) && !hidden.contains(entry.getKey())
                && KothRuntimeModules.engineOwned(entry.getKey())) count++;
        counted.put(name, new Counted(profile, count));
        return count;
    }

    public void exportConfig(String name, Path file) throws IOException {
        Profile profile = name == null ? snapshot() : preferences.profiles.get(name);
        if (profile == null) throw new IOException("Config no longer exists");
        KothConfigFiles.write(file, name == null ? "Current setup" : name, profile);
    }
}
