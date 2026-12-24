package dev.koth.ui.screen;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;

import dev.koth.client.KothClient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** Shared state, layout records and drawing primitives for the KOTH dashboard. */
public abstract class DashboardBase extends Screen {
    /** Text, surface and line colours: live theme tokens the theme engine sets every frame (see applyThemeLook). */
    protected static int INK = 0xFFF3F2F6;

    protected static int MUTED = 0xFF8E8A98;

    protected static final int PAGE_SIZE = 36;

    protected static final List<String> VIEWS = List.of("Modules", "Configs", "Friends", "Keybinds", "HUD editor", "Themes", "Settings");

    protected static final List<String> FILTERS = List.of("All", "Enabled", "Favorites");

    protected static final Map<String, String> PVP = new LinkedHashMap<>();

    protected static final Identifier LOGO = id("textures/gui/summit.png");

    protected static final Identifier MODULE_ICONS = id("textures/gui/module-icons.png");

    protected static final Identifier COLOR_PLANE = id("textures/gui/color-plane.png");

    protected static final Identifier COLOR_HUES = id("textures/gui/color-hues.png");

    protected static final int COLOR_TEXTURE_SIZE = 256;

    protected static final int ICON_TILE = 48;

    protected static final Snowflake[] SNOWFLAKES = createSnowflakes();

    static {
        PVP.put("", "PvP modes");
        PVP.put("sword", "Sword");
        PVP.put("uhc", "UHC");
        PVP.put("crystal", "Crystal PvP");
        PVP.put("axe", "Axe");
        PVP.put("mace", "Mace");
        PVP.put("smp", "SMP");
        PVP.put("nethpot", "NethPot");
        PVP.put("diapot", "DiaPot");
    }

    protected final KothSettings settings;

    protected final KothCatalog catalog;

    protected final List<String> switchDestinations;

    // Rasterized panels and labels are kept between openings, so reopening the dashboard or
    // returning to a page does not redraw and upload every texture again. Both caches are bounded.
    private static KothTypography sharedTypography;
    private static KothPaint sharedPaint;

    private static boolean catalogDumped;

    /** Development only: writes the live module list so modules from the engines can be rated too. */
    private static void dumpLiveCatalog(KothCatalog catalog) {
        if (catalogDumped || !net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) return;
        catalogDumped = true;
        try {
            var modules = new com.google.gson.JsonArray();
            for (var entry : catalog.modules()) {
                var object = new com.google.gson.JsonObject();
                object.addProperty("name", entry.name());
                object.addProperty("category", entry.category());
                object.addProperty("rated", KothBlatancy.rated(entry.name()));
                var settings = new com.google.gson.JsonArray();
                for (var option : entry.settings()) {
                    var copy = new com.google.gson.JsonArray();
                    option.forEach(copy::add);
                    settings.add(copy);
                }
                object.add("settings", settings);
                modules.add(object);
            }
            var file = java.nio.file.Path.of("..", "build", "koth-live-catalog.json");
            java.nio.file.Files.createDirectories(file.getParent());
            java.nio.file.Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(modules));
        } catch (java.io.IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").debug("Cannot write the live catalog", error);
        }
    }

    protected static KothTypography sharedTypography() {
        if (sharedTypography == null) sharedTypography = new KothTypography(MinecraftClient.getInstance().getTextureManager(), 2);
        return sharedTypography;
    }

    protected static KothPaint sharedPaint() {
        if (sharedPaint == null) sharedPaint = new KothPaint(MinecraftClient.getInstance().getTextureManager());
        return sharedPaint;
    }

    protected final KothTypography typography;

    protected KothTypography previewTypography;

    protected KothSkyPreview skyPreview;

    protected KothPaint previewPaint;

    protected final KothPaint paint;

    protected final List<Hit> hits = new ArrayList<>();

    protected final List<Scroll> scrollers = new ArrayList<>();

    protected final Set<String> expanded = new HashSet<>();

    protected final Map<String, Integer> optionScroll = new HashMap<>();

    protected final Map<SettingMeasure, List<String>> settingLines = new HashMap<>();

    protected long catalogChanged = System.nanoTime();

    protected long themeChanged;

    protected final Map<String, List<String>> themeDescriptions = new HashMap<>();

    protected int themeDescriptionWidth;

    protected final Map<String, Long> settingsOpened = new HashMap<>();

    protected final Map<String, Long> switchChanged = new HashMap<>();

    protected long frameTime;

    protected long snowfallStarted;

    protected int measuredCell;

    protected int moduleViewportHeight;

    protected String revealVisualPreview;

    protected KothCatalog.Entry detailModule;

    protected int detailScroll;

    protected double detailScrollPosition;

    protected double catalogScrollPosition;
    protected long catalogWarmKey;
    protected int catalogWarmRows;

    protected long catalogScrollFrame;

    protected final KothScrollMotion pageMotion = new KothScrollMotion();

    protected final KothScrollMotion railMotion = new KothScrollMotion();

    protected final KothScrollMotion switchMotion = new KothScrollMotion();

    protected String scrollView = "";

    protected String configFeedback = "Import a JSON config or save your current setup.";

    protected double wheelRemainder;

    protected long scrollFrame;

    protected long detailOpened;

    protected String hoveredModule;

    protected String frameHoveredModule;

    protected String frameHoveredWarning;
    /** Text of the conflict badge under the mouse this frame (shown as a tooltip). */
    protected String frameConflictNote;

    protected long moduleHoverStarted;

    protected static final Map<String, String> MODULE_DESCRIPTIONS = loadModuleDescriptions();

    protected static Map<String, String> loadModuleDescriptions() {
        try (var stream = KothDashboard.class.getResourceAsStream("/assets/kothclient/module-descriptions.json")) {
            if (stream == null) return Map.of();
            var object = com.google.gson.JsonParser.parseReader(
                new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var descriptions = new java.util.HashMap<String, String>();
            object.entrySet().forEach(entry -> descriptions.put(entry.getKey(), entry.getValue().getAsString()));
            return Map.copyOf(descriptions);
        } catch (java.io.IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Cannot load module descriptions", error);
            return Map.of();
        }
    }

    protected boolean detailLayout;

    protected boolean haloTab;

    protected Box previousHover;

    protected int hoverX = Integer.MIN_VALUE, hoverY = Integer.MIN_VALUE;

    protected long lastHoverSound;

    protected final long opened = System.nanoTime();

    protected final boolean welcome;

    protected DrawContext graphics;

    protected Box hitClip;

    protected Box dashboardFrame;

    protected PanelDrag panelDrag;

    protected static final int PANEL_MARGIN = 7;

    protected String category = "All modules", view = "Modules", search = "", pvp = "", formText = "";
    /** Selected sub-group inside Combat or Visuals ("" shows them all). */
    protected String subgroup = "";

    protected String keyFilter = "";

    protected int filter, page, scroll, railScroll, compactViews, compactCategories;
    // Module list and the settings panel beside it.
    protected String selectedModule;
    protected KothCatalog.Entry panelModule;
    protected boolean whyOpen;
    protected String profileEditing;
    protected final java.util.Map<String, Double> glideValues = new java.util.HashMap<>();
    protected final java.util.Map<String, Double> rowHover = new java.util.HashMap<>();
    protected final java.util.Map<String, Long> lastEaseFrame = new java.util.HashMap<>();
    protected double panelSplit;
    protected KothCatalog.Entry showcaseEntry;
    protected double showcaseSplit;
    protected long showcaseFrame;
    protected long panelSplitFrame;
    // Obsidian surfaces: flat near-black rows and panels; the theme accent is the only colour.
    protected static int OBSIDIAN = 0xF00C0B0F, CHROME = 0xFF111015, HAIRLINE = 0x16FFFFFF;
    protected static int ROW_FILL = 0xC8141318, ROW_HOVER = 0xD81C1B21, PANEL_FILL = 0xF0121116;

    protected int screenWidth, screenHeight, mouseX, mouseY;

    protected int accent, base, surface, line, ambient;

    protected float unitX = 1, unitY = 1;

    protected boolean quickSwitch;

    /**
     * One step that Ctrl+Z can undo and Ctrl+Y (or Ctrl+Shift+Z) can redo; settings changed in quick succession
     * (a slider drag) share a step. {@code redo} is null for steps that cannot be redone.
     */
    protected record UndoStep(String label, String module, String key, long at, Runnable restore, Runnable redo) {}
    protected final java.util.ArrayDeque<UndoStep> undo = new java.util.ArrayDeque<>();
    protected final java.util.ArrayDeque<UndoStep> redo = new java.util.ArrayDeque<>();
    protected boolean undoing;

    protected void remember(String label, String module, String key, Runnable restore) { remember(label, module, key, restore, null); }

    protected void remember(String label, String module, String key, Runnable restore, Runnable again) {
        if (undoing) return;
        redo.clear(); // a new change starts a new branch
        var last = undo.peekFirst();
        long now = System.nanoTime();
        if (last != null && key != null && key.equals(last.key()) && module.equals(last.module()) && now - last.at() < 1_500_000_000L) {
            undo.removeFirst();
            undo.addFirst(new UndoStep(last.label(), module, key, now, last.restore(), again));
            return;
        }
        undo.addFirst(new UndoStep(label, module, key, now, restore, again));
        while (undo.size() > 60) undo.removeLast();
    }

    protected void undoLast() {
        var step = undo.pollFirst();
        if (step == null) { KothUiSounds.reject(); return; }
        undoing = true;
        try { step.restore().run(); } finally { undoing = false; }
        if (step.redo() != null) { redo.addFirst(step); while (redo.size() > 60) redo.removeLast(); }
        settings.save();
        settings.notices.add("undo", "Undone: " + step.label(), false);
        KothUiSounds.panelClose();
    }

    protected void redoLast() {
        var step = redo.pollFirst();
        if (step == null) { KothUiSounds.reject(); return; }
        undoing = true;
        try { step.redo().run(); } finally { undoing = false; }
        undo.addFirst(new UndoStep(step.label(), step.module(), null, System.nanoTime(), step.restore(), step.redo()));
        settings.save();
        settings.notices.add("undo", "Redone: " + step.label(), true);
        KothUiSounds.panelOpen();
    }

    /** Selected row in the quick switch list (arrow keys). */
    protected int switchFocus;

    protected String switchQuery = "";

    protected int switchScroll;

    protected long switchOpened;

    protected float switchScale = 1, switchCenterX, switchCenterY, switchShift;

    protected Edit edit;

    protected Popup popup;

    protected ColorPicker colorPicker;

    protected ColorDrag colorDrag;

    protected Slider drag;

    protected HudDrag hudDrag;

    protected Box hudStage;

    protected Box hudWheelArea;

    protected KeyCapture keyCapture;

    protected KothHud.Widget selectedHud;

    protected boolean hudFullscreen;

    protected static final String[] PREVIEW_INVENTORY = {
        "sword", "pearl", "speed", "heal", "food", "heal", "speed", "pearl", "food",
        "speed", "heal", "pearl", "speed", "food", "heal", "speed", "food", "pearl",
        "speed", "heal", "food", "pearl", "speed", "heal", "food", "pearl", "heal"
    };

    protected static final String[] PREVIEW_ARMOR = {"helmet", "chestplate", "leggings", "boots"};

    protected static final int[] PREVIEW_DURABILITY = {82, 96, 67, 54};

    protected static final int[] PREVIEW_STACKS = {12, 16, 8, 32};

    protected final Screen parentScreen;

    protected DashboardBase(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(Text.literal("KOTH Client"));
        this.settings = settings;
        this.catalog = catalog;
        this.parentScreen = parentScreen;
        var destinations = new ArrayList<>(VIEWS);
        destinations.addAll(catalog.categories());
        switchDestinations = List.copyOf(destinations);
        typography = sharedTypography();
        dumpLiveCatalog(catalog);
        paint = sharedPaint();
        dev.koth.ui.KothFpsGuard.reset();
        boolean first = !settings.preferences.welcomed;
        settings.preferences.welcomed = true;
        welcome = first && settings.preferences.motion;
        // The welcome chime now plays once when the client starts (title menu), not on every GUI open.
    }

    @Override public boolean shouldPause() { return parentScreen != null && parentScreen.shouldPause(); }

    protected static int panelOffset(int freeSpace, float position) {
        float safe = Float.isFinite(position) ? Math.clamp(position, 0, 1) : .5f;
        return PANEL_MARGIN + Math.round(Math.max(0, freeSpace - PANEL_MARGIN * 2) * safe);
    }

    protected static Snowflake[] createSnowflakes() {
        var random = new SplittableRandom(23);
        var flakes = new Snowflake[48];
        for (int i = 0; i < flakes.length; i++) {
            double delay = i * .058 + random.nextDouble(0, .11);
            flakes[i] = new Snowflake(random.nextDouble(), delay, random.nextDouble(38, 80),
                random.nextDouble(4, 15), random.nextDouble(0, Math.PI * 2), random.nextDouble(.42, .80),
                random.nextDouble() < .35 ? 3 : 2);
        }
        return flakes;
    }

    protected static final class Snowflake {
        public final double x;
        public final double delay;
        public final double speed;
        public final double drift;
        public final double phase;
        public final double opacity;
        public final int size;
        public Snowflake(double x, double delay, double speed, double drift, double phase, double opacity, int size) { this.x = x; this.delay = delay; this.speed = speed; this.drift = drift; this.phase = phase; this.opacity = opacity; this.size = size; }
        public double x() { return x; }
        public double delay() { return delay; }
        public double speed() { return speed; }
        public double drift() { return drift; }
        public double phase() { return phase; }
        public double opacity() { return opacity; }
        public int size() { return size; }
        @Override public boolean equals(Object o) { return o instanceof Snowflake other && java.util.Objects.equals(x, other.x) && java.util.Objects.equals(delay, other.delay) && java.util.Objects.equals(speed, other.speed) && java.util.Objects.equals(drift, other.drift) && java.util.Objects.equals(phase, other.phase) && java.util.Objects.equals(opacity, other.opacity) && java.util.Objects.equals(size, other.size); }
        @Override public int hashCode() { return java.util.Objects.hash(x, delay, speed, drift, phase, opacity, size); }
    }

    protected static int categoryIcon(String category) {
        return switch (category) {
            case "Combat" -> 0;
            case "Movement" -> 1;
            case "DonutSMP" -> 2;
            case "Bots" -> 16;
            case "Visuals" -> 3;
            case "Utilities" -> 4;
            case "Network" -> 5;
            case "Client settings" -> 6;
            default -> 7;
        };
    }

    protected static int moduleIcon(KothCatalog.Entry item) {
        return switch (item.name()) {
            case "Zoom" -> 8;
            case "Fullbright" -> 9;
            case "AutoTool" -> 10;
            case "FOVSlider" -> 11;
            case "Auto Hotbar", "Inventory HUD", "Auto Inventory Totem" -> 12;
            case "Aim Assist", "Trigger Bot", "Hitboxes" -> 13;
            case "Auto Aggro Pearl", "Pearl Catcher", "Projectile Trail" -> 14;
            case "Armor HUD", "Armor Swap", "Auto Armor" -> 15;
            default -> categoryIcon(item.category());
        };
    }

    protected static final class SettingMeasure {
        public final String description;
        public final int width;
        public SettingMeasure(String description, int width) { this.description = description; this.width = width; }
        public String description() { return description; }
        public int width() { return width; }
        @Override public boolean equals(Object o) { return o instanceof SettingMeasure other && java.util.Objects.equals(description, other.description) && java.util.Objects.equals(width, other.width); }
        @Override public int hashCode() { return java.util.Objects.hash(description, width); }
    }

    protected static String hexColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    protected static String keyLabel(JsonElement value) {
        if (value.isJsonNull()) return "Unbound";
        String text = value.getAsString();
        try {
            return KothKeyChord.label(text);
        } catch (NumberFormatException ignored) {
            return text.isBlank() ? "Unbound" : text;
        }
    }

    protected static JsonElement validOptionValue(String kind, JsonElement value, JsonElement fallback) {
        if (value == null || value.isJsonNull()) return fallback;
        boolean valid = switch (kind) {
            case "multi" -> value.isJsonArray() && value.getAsJsonArray().asList().stream().allMatch(element -> element.isJsonPrimitive() && element.getAsJsonPrimitive().isString());
            case "range" -> value.isJsonArray() && value.getAsJsonArray().size() == 2
                && value.getAsJsonArray().asList().stream().allMatch(element -> element.isJsonPrimitive()
                    && element.getAsJsonPrimitive().isNumber());
            case "check" -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean();
            case "number" -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber();
            default -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
        };
        return valid ? value : fallback;
    }

    protected static JsonArray pair(double left, double right) {
        JsonArray array = new JsonArray();
        array.add(left); array.add(right);
        return array;
    }

    protected static String label(List<JsonElement> option) { return option.getFirst().getAsString(); }

    protected KothReferenceHud referencePreview;

    protected double progress(Long start, int duration) {
        if (start == null || !settings.preferences.motion) return 1;
        double time = Math.clamp((frameTime - start) / (duration * 1_000_000.0), 0, 1);
        return 1 - Math.pow(1 - time, 3);
    }

    /** The loading intro plays on every open; the first open of a session gets a longer one. */
    protected double introLength() { return welcome ? 1750 : 1150; }

    private static double easeOut(double t) { return 1 - Math.pow(1 - Math.clamp(t, 0, 1), 3); }
    private static double easeOutBack(double t) {
        t = Math.clamp(t, 0, 1);
        double c = 1.35, u = t - 1;
        return 1 + (c + 1) * u * u * u + c * u * u;
    }

    /**
     * Loading screen over the window: logo springs in inside an orbit of light, the wordmark rises letter by
     * letter, and a progress bar fills with a glint. Everything fades out together; only cached tiles
     * (fadingPanel) and flat quads are used, so it costs no new textures per frame.
     */
    protected void drawWelcome(double elapsed) {
        if (dashboardFrame == null) return;
        double total = introLength();
        float fade = (float)Math.clamp((total - elapsed) / 380, 0.0, 1.0);
        Box frame = dashboardFrame;
        paint.fadingPanel(graphics, frame.x, frame.y, frame.w, frame.h, 13, OBSIDIAN | 0xFF000000, 0, Math.round(255 * fade));
        int cx = frame.x + frame.w / 2, cy = frame.y + frame.h / 2 - 40;
        double seconds = elapsed / 1000.0;

        // Breathing accent glow behind the mark.
        double breathe = .5 + .5 * Math.sin(seconds * 3.1);
        for (int i = 0; i < 3; i++) {
            int size = 90 + i * 46;
            float strength = (float)((.13 - i * .035) * (.75 + .25 * breathe) * easeOut(elapsed / 500)) * fade;
            paint.fadingPanel(graphics, cx - size / 2, cy - size / 2, size, size, size / 2, accent, 0, Math.round(255 * strength));
        }

        // Orbit: a comet of light circling the logo, its tail fading behind it.
        float orbitIn = (float)easeOut((elapsed - 120) / 420) * fade;
        if (orbitIn > .01f) {
            int dots = 22;
            double head = seconds * 4.2;
            for (int i = 0; i < dots; i++) {
                double angle = head - i * .17;
                float strength = (1 - i / (float)dots);
                int px = cx + (int)Math.round(Math.cos(angle) * 50), py = cy + (int)Math.round(Math.sin(angle) * 50);
                int s = i == 0 ? 3 : 2;
                fill(px - s / 2, py - s / 2, s, s, alpha(mix(accent, 0xFFFFFFFF, .35f * strength), .9f * strength * strength * orbitIn));
            }
        }

        // Logo springs in with a slight overshoot.
        double pop = easeOutBack(elapsed / 560);
        int size = (int)Math.round(64 * (.6 + .4 * pop));
        float logoAlpha = (float)easeOut(elapsed / 260) * fade;
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, cx - size / 2, cy - size / 2, 0, 0, size, size,
            128, 128, 128, 128, alpha(0xFFFFFFFF, logoAlpha));
        dev.koth.ui.KothFestiveLogo.hat(graphics, cx - size / 2, cy - size / 2, size, logoAlpha);

        // KOTH: letters rise one after another.
        String word = "KOTH";
        int wordWidth = 0;
        for (int i = 0; i < word.length(); i++) wordWidth += textWidth(word.substring(i, i + 1), 34, true) + 4;
        wordWidth -= 4;
        int cursor = cx - wordWidth / 2, wordY = cy + 52;
        for (int i = 0; i < word.length(); i++) {
            String letter = word.substring(i, i + 1);
            double shown = easeOut((elapsed - 220 - i * 70) / 360);
            float a = (float)shown * fade;
            if (a > .01f) {
                int rise = (int)Math.round(10 * (1 - shown));
                text(letter, cursor, wordY + rise + 2, 34, alpha(accent, .25f * a), true);
                text(letter, cursor, wordY + rise, 34, alpha(INK, a), true);
            }
            cursor += textWidth(letter, 34, true) + 4;
        }
        float sub = (float)easeOut((elapsed - 520) / 320) * fade;
        String client = "C L I E N T";
        text(client, cx - textWidth(client, 10, false) / 2, wordY + 42, 10, alpha(accent, sub), false);

        // Progress bar: a fixed track, a fill that eases to full, and a glint that runs across it.
        int barW = 168, barX = cx - barW / 2, barY = wordY + 66;
        float barAlpha = (float)easeOut((elapsed - 160) / 300) * fade;
        if (barAlpha > .01f) {
            double loaded = easeOut(elapsed / (total - 300));
            fill(barX, barY, barW, 2, alpha(0xFFFFFFFF, .08f * barAlpha));
            int filled = (int)Math.round(barW * loaded);
            fill(barX, barY, filled, 2, alpha(accent, barAlpha));
            double glint = (seconds * 1.6) % 1.3;
            int gx = barX + (int)Math.round((glint - .15) * barW);
            for (int i = -10; i <= 10; i += 2) {
                int px = gx + i;
                if (px < barX || px >= barX + filled) continue;
                fill(px, barY, 2, 2, alpha(0xFFFFFFFF, .55f * barAlpha * (1 - Math.abs(i) / 10f)));
            }
            String stage = loaded < .4 ? "Loading modules" : loaded < .8 ? "Preparing interface" : "Ready";
            text(stage, cx - textWidth(stage, 9, false) / 2, barY + 10, 9, alpha(MUTED, barAlpha), false);
        }
    }

    protected void switchControl(Box box, boolean enabled, Runnable toggle) {
        switchControl(box, enabled, 1, toggle);
    }

    protected void switchControl(Box box, boolean enabled, double transition, Runnable toggle) {
        boolean classic = settings.preferences.classicSwitch;
        plate(box, classic ? 4 : 8, enabled ? accent : mix(base, surface, .54f), enabled ? accent : mix(base, surface, .37f), line);
        int travel = box.w - 15;
        int x = box.x + 3 + (int)Math.round(travel * (enabled ? transition : 1 - transition));
        int thumb = enabled ? base : MUTED;
        plate(new Box(x, box.y + 3, 9, box.h - 6), classic ? 2 : 5, thumb, thumb, 0);
        tap(box, toggle, null);
    }

    protected void field(Box box, String value, String placeholder, Consumer<String> input, Runnable accept) {
        field(box, value, placeholder, input, accept, true);
    }

    protected void field(Box box, String value, String placeholder, Consumer<String> input, Runnable accept, boolean background) {
        field(view + "/" + placeholder, box, value, placeholder, input, accept, background);
    }

    protected boolean focusedField(String id, Box box) {
        if (edit == null || !id.equals(edit.id)) return false;
        edit.box = box;
        return true;
    }

    protected void field(String id, Box box, String value, String placeholder, Consumer<String> input, Runnable accept, boolean background) {
        field(id, box, value, placeholder, input, accept, background, false);
    }

    protected void field(String id, Box box, String value, String placeholder, Consumer<String> input, Runnable accept,
                       boolean background, boolean commitOnBlur) {
        boolean focused = focusedField(id, box);
        if (focused) { edit.action = input; edit.accept = accept; }
        boolean invalid = focused && edit.invalid;
        if (background || focused) panel(box, 0xDB1B1120, invalid ? 0xFFF88995 : focused ? accent : line);
        String typed = focused ? edit.text : value;
        String shown = typed.isEmpty() ? placeholder : typed;
        text(fit(shown, box.w - (invalid ? 24 : 12), 11, false), box.x + 6, box.y + Math.max(2, (box.h - 11) / 2), 11,
            typed.isEmpty() ? MUTED : INK, false);
        if (invalid) right("!", box.right() - 5, box.y + Math.max(2, (box.h - 11) / 2), 11, 0xFFF88995);
        tap(box, () -> {
            edit = new Edit(id, box, typed, input, accept);
            edit.commitOnBlur = commitOnBlur;
        }, null);
    }

    protected void commitNumber(double min, double max, Consumer<Double> input) {
        if (edit == null) return;
        try {
            double next = Double.parseDouble(edit.text);
            if (Double.isFinite(next) && next >= min && next <= max) {
                input.accept(next);
                settings.save();
                edit = null;
                return;
            }
        } catch (NumberFormatException ignored) { }
        edit.invalid = true;
    }

    protected void numberSlider(String id, Box box, double value, double min, double max, double step, Consumer<Double> input) {
        numberSlider(id, box, value, min, max, step, null, input);
    }

    /**
     * A slider with an exact-value field. Hold Shift while dragging for fine steps, right-click the track to type a
     * value, middle-click it to go back to {@code reset} (when given).
     */
    protected void numberSlider(String id, Box box, double value, double min, double max, double step, Double reset, Consumer<Double> input) {
        numberSlider(id, box, value, min, max, max, step, reset, input);
    }

    /** As above; the exact-value field also accepts typed values up to {@code typedMax} (above the slider's {@code max}). */
    /** A stretch of a slider where the value raises ({@code add > 0}) or lowers the module's blatancy level. */
    protected record RiskZone(double from, double to, int add) {}
    /** Risk zones for the next {@link #numberSlider} call only (it clears them). */
    protected List<RiskZone> sliderRisk = List.of();

    protected void numberSlider(String id, Box box, double value, double min, double max, double typedMax, double step, Double reset, Consumer<Double> input) {
        var zones = sliderRisk;
        sliderRisk = List.of();
        if (max <= min) return;
        String number = value == Math.rint(value) ? Long.toString((long)value) : String.format(Locale.ROOT, "%.2f", value);
        int labelWidth = Math.min(box.w / 2, 58);
        Box track = new Box(box.x, box.y, Math.max(7, box.w - labelWidth - 5), box.h);
        int y = track.y + track.h / 2;
        int knob = track.x + (int)((track.w - 6) * Math.clamp((value - min) / (max - min), 0, 1));
        fill(track.x, y - 1, track.w, 3, line);
        int riskAt = 0;
        for (var zone : zones) {
            // A thin strip under the track marks where the module gets more (or less) obvious, with a tick at the threshold.
            double from = Math.clamp((zone.from() - min) / (max - min), 0, 1), to = Math.clamp((zone.to() - min) / (max - min), 0, 1);
            int zx = track.x + (int)Math.round((track.w - 6) * from) + 3, zw = (int)Math.round((track.w - 6) * (to - from));
            if (zw <= 0) continue;
            int color = zone.add() > 0 ? dev.koth.module.KothBlatancy.color(zone.add() >= 2 ? 9 : 7) : dev.koth.module.KothBlatancy.color(1);
            // The risky stretch tints the track itself (the accent fill paints over it up to the knob), with a
            // short notch at the threshold; it used to be a loose strip under the track that read as a glitch.
            fill(zx, y - 1, zw, 3, alpha(color, zone.add() > 0 ? .42f : .22f));
            int tick = zone.from() > min ? zx : zx + zw - 1;
            if (zone.add() > 0) fill(tick, y - 3, 1, 7, alpha(color, .75f));
            if (zone.add() > 0 && value >= zone.from() && value <= zone.to()) riskAt += zone.add();
        }
        fill(track.x, y - 1, knob - track.x + 3, 3, accent);
        if (riskAt > 0) {
            int color = dev.koth.module.KothBlatancy.color(riskAt >= 2 ? 9 : 7);
            plate(new Box(knob - 4, y - 7, 14, 14), 7, alpha(color, .30f), alpha(color, .30f), alpha(color, .9f));
            String tag = "▲ +" + riskAt + " risk";
            int tw = textWidth(tag, 9, true);
            text(tag, Math.max(track.x, track.right() - tw), y - 17, 9, color, true);
        }
        plate(new Box(knob - 2, y - 5, 10, 10), 5, accent, accent, 0);
        Box exact = new Box(track.right() + 5, box.y, labelWidth, box.h);
        field(id, exact, number, "Value", ignored -> {}, () -> commitNumber(min, typedMax, input), true, true);
        tap(track, () -> {
            drag = new Slider(track, min, max, step, input);
            drag.start(mouseX, (value - min) / (max - min));
        }, () -> {
            edit = new Edit(id, exact, "", ignored -> {}, () -> commitNumber(min, typedMax, input));
            edit.commitOnBlur = true;
        }, reset == null ? null : () -> {
            double target = Math.clamp(reset, min, max);
            if (target != value) { input.accept(target); settings.save(); }
        });
    }

    protected void rail(Box box, String label, int icon, boolean selected, String count, Runnable action) {
        if (selected) {
            paint.glass(graphics, box.x, box.y, box.w, box.h, 7,
                mix(surface, accent, .34f), alpha(surface, .77f), alpha(accent, .66f), 140, false);
            plate(new Box(box.x, box.y + 3, 3, box.h - 6), 1, accent, accent, 0);
        } else if (box.has(mouseX, mouseY)) panel(box, alpha(accent, .10f), 0);
        String glyph = switch (icon) {
            case 0 -> "▦"; case 1 -> "▱"; case 2 -> "♧"; case 3 -> "⌨"; case 4 -> "◫";
            case 5 -> "◉"; case 6 -> "⚙"; case 7 -> "⌕"; default -> switch (label) {
                case "Combat" -> "◇"; case "Movement" -> "↗"; case "DonutSMP" -> "◉"; case "Bots" -> "⬡";
                case "Visuals" -> "◈"; case "Utilities" -> "⚙"; case "Network" -> "⇄"; default -> "◫";
            };
        };
        if (icon == 8) drawModuleIcon(categoryIcon(label), box.x + 6, box.y + 7, 15);
        else text(glyph, box.x + 8, box.y + 8, 12, accent, true);
        text(fit(label, box.w - 38 - textWidth(count, 10, false), 12, selected), box.x + 26, box.y + 9, 12, selected ? INK : MUTED, selected);
        right(count, box.right() - 8, box.y + 10, 10, MUTED);
        tap(box, action, null);
    }

    protected void button(Box box, String label, boolean selected, Runnable action) {
        boolean hovered = box.has(mouseX, mouseY);
        int fill = selected ? accent : mix(base, surface, hovered ? .83f : .52f);
        // Border from the opaque fill: mixing the opaque base with the translucent hairline used to come out
        // near-white at ~30% alpha, which read as a hard white outline on every secondary button.
        plate(box, 7, fill, selected ? mix(fill, surface, .1f) : mix(base, fill, .77f),
            selected ? mix(accent, INK, .24f) : mix(fill, INK, hovered ? .16f : .08f));
        text(label, box.x + Math.max(4, (box.w - textWidth(label, 11, false)) / 2),
            box.y + Math.max(3, (box.h - 11) / 2), 11, selected ? base : INK, selected);
        tap(box, action, null);
    }

    protected void scrollBar(Box box, int offset, int max, int total) {
        if (max <= 0 || total <= 0 || box.h <= 0) return;
        int length = Math.max(12, box.h * box.h / total);
        int y = box.y + (int)((box.h - length) * (float)offset / max);
        fill(box.right() - 3, y, 3, length, line);
    }

    protected void clip(Box box) {
        hitClip = intersection(box, hitClip);
        graphics.enableScissor(box.x, box.y, box.right(), box.bottom());
    }

    protected void unclip() {
        graphics.disableScissor();
        hitClip = null;
    }

    protected static Box intersection(Box a, Box b) {
        if (b == null) return a;
        int x = Math.max(a.x, b.x), y = Math.max(a.y, b.y);
        return new Box(x, y, Math.max(0, Math.min(a.right(), b.right()) - x), Math.max(0, Math.min(a.bottom(), b.bottom()) - y));
    }

    protected void playHoverSound() {
        if (mouseX == hoverX && mouseY == hoverY) return;
        boolean initial = hoverX == Integer.MIN_VALUE;
        hoverX = mouseX;
        hoverY = mouseY;
        Box next = null;
        if (drag == null && colorDrag == null && panelDrag == null && hudDrag == null) {
            for (int index = hits.size() - 1; index >= 0; index--) {
                Hit hit = hits.get(index);
                if ((hit.left != null || hit.right != null) && hit.area.has(mouseX, mouseY)) {
                    next = hit.area;
                    break;
                }
            }
        }
        if (!initial && next != null && !next.equals(previousHover) && frameTime - lastHoverSound >= 60_000_000L) {
            KothUiSounds.hover();
            lastHoverSound = frameTime;
        }
        previousHover = next;
    }

    protected void tap(Box box, Runnable left, Runnable right) { tap(box, left, right, null); }

    protected void tap(Box box, Runnable left, Runnable right, Runnable middle) {
        Box visible = intersection(box, hitClip);
        if (visible.w > 0 && visible.h > 0) hits.add(new Hit(visible, left, right, middle));
    }

    protected void panel(Box box, int color, int border) {
        plate(box, 7, color, color, border);
    }

    protected void plate(Box box, int radius, int top, int bottom, int border) {
        paint.panel(graphics, box.x, box.y, box.w, box.h, radius, top, bottom, border);
    }

    protected void gradient(int x, int y, int w, int h, int first, int last) {
        if (w > 0 && h > 0) graphics.fillGradient(x, y, x + w, y + h, first, last);
    }

    protected void fill(int x, int y, int w, int h, int color) {
        if (w > 0 && h > 0) graphics.fill(x, y, x + w, y + h, color);
    }

    protected void text(String value, int x, int y, int size, int color, boolean bold) {
        typography.draw(graphics, value, x, y, size, color, bold);
    }

    protected int textWidth(String value, int size, boolean bold) {
        return typography.width(value, size, bold);
    }

    protected void right(String value, int x, int y, int size, int color) {
        text(value, x - textWidth(value, size, false), y, size, color, false);
    }

    protected String fit(String value, int width, int size, boolean bold) {
        if (textWidth(value, size, bold) <= width) return value;
        String shortened = value;
        if (width <= 0) return "";
        while (!shortened.isEmpty() && textWidth(shortened + "…", size, bold) > width)
            shortened = shortened.substring(0, shortened.offsetByCodePoints(shortened.length(), -1));
        return shortened + "…";
    }

    protected static Identifier id(String name) { return Identifier.of("kothclient", name); }

    /** The screen this menu returns to when it closes (the setup wizard reopens menus over it). */
    public Screen returnScreen() { return parentScreen; }

    protected static int mix(int a, int b, float amount) { return KothPaint.mix(a, b, amount); }

    protected static int alpha(int color, float opacity) {
        return (color & 0xFFFFFF) | Math.round(255 * Math.clamp(opacity, 0, 1)) << 24;
    }

    protected static int color(String text, int fallback) {
        try {
            if (!text.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) return fallback;
            int value = (int)Long.parseLong(text.substring(1), 16);
            return text.length() == 7 ? 0xFF000000 | value : value;
        }
        catch (RuntimeException ignored) { return fallback; }
    }

    protected static int palette(List<JsonElement> values, int index, int fallback) {
        return values == null || index >= values.size() ? fallback : color(values.get(index).getAsString(), fallback);
    }

    // ---- helpers the Dropdown GUI shares with the Dashboard ----
    protected void elevated(Box box, int radius, int fill, int border) {
        if ((fill >>> 24) < 0x80) {
            glassCard(box, radius, fill, border, 1f);
            return;
        }
        plate(box, radius, mix(fill, 0xFFFFFFFF, .03f) & 0xFFFFFF | fill & 0xFF000000, fill, border);
        edgeLight(box, radius, 1);
    }

    protected void glassCard(Box box, int radius, int fill, int border, float strength) {
        int a = fill >>> 24;
        int top = (fill & 0xFFFFFF) | Math.min(255, a + 0x0C) << 24;
        int bottom = (fill & 0xFFFFFF) | (a * 3 / 5) << 24;
        // Rims read as light catching the edge: never fainter than a clear hairline.
        int rimAlpha = border == 0 ? 0x46 : Math.max(0x46, border >>> 24);
        int rim = (border == 0 || (border & 0xFFFFFF) == 0xFFFFFF ? 0xFFFFFF : mix(border | 0xFF000000, 0xFFFFFFFF, .35f) & 0xFFFFFF) | rimAlpha << 24;
        paint.glassCard(graphics, box.x, box.y, box.w, box.h, radius, top, bottom, rim, Math.round(255 * Math.clamp(strength, 0, 1)));
    }

    protected static final String FAVORITES_MODE = "fav", CUSTOM_MODE = "mode:";
    protected static final int LEVEL_1 = 0x0AFFFFFF, LEVEL_2 = 0x12FFFFFF;
    protected static int LEVEL_3 = 0xF61B1C27;
    protected final java.util.Map<String, Double> buttonHover = new java.util.HashMap<>();
    protected static final String CUSTOM_THEME = "custom";
    protected static final List<String> PALETTE_ROLES = List.of("Accent", "Glow", "Background", "Surface");

    /** The 1 px lit edge along the top of a raised surface. */
    protected void edgeLight(Box box, int radius, float strength) {
        int inset = Math.min(radius, box.w / 3);
        if (box.w - inset * 2 > 0) gradientLine(box.x + inset, box.y, box.w - inset * 2, alpha(0xFFFFFFFF, .09f * strength));
    }

    /** A horizontal 1 px line that fades out at both ends. */
    protected void gradientLine(int x, int y, int w, int color) {
        int half = w / 2;
        graphics.fillGradient(x, y, x + half, y + 1, color & 0xFFFFFF, color);
        graphics.fillGradient(x + half, y, x + w, y + 1, color, color & 0xFFFFFF);
    }

    /** A soft halo of colour around a box (one cached tile drawn at an opacity). */
    protected void glow(Box box, int radius, int color, float strength) {
        if (strength <= .01f || !settings.preferences.motion && strength < .05f) return;
        int spread = 6;
        paint.fadingPanel(graphics, box.x - spread, box.y - spread, box.w + spread * 2, box.h + spread * 2, radius + spread,
            alpha(color, .55f), 0, Math.round(255 * Math.min(1, strength)));
    }

    /**
     * Cursor edge light: a faint highlight along the border of a card or panel, brightest at the point nearest the
     * mouse and gone about 90 px away (Settings: "Cursor edge light"). Nothing is drawn while the mouse is far away.
     */
    protected void edgeReveal(Box box, int radius, float strength) {
        if (!settings.preferences.cursorEdgeReveal || strength <= .01f || box.w < 12 || box.h < 12) return;
        int reach = 90;
        int outsideX = Math.max(Math.max(box.x - mouseX, mouseX - box.right()), 0);
        int outsideY = Math.max(Math.max(box.y - mouseY, mouseY - box.bottom()), 0);
        if (outsideX > reach / 2 || outsideY > reach / 2) return;
        int inset = Math.min(radius, Math.min(box.w, box.h) / 3);
        int peak = Math.round(255 * .12f * Math.min(1f, strength));
        int tint = mix(0xFFFFFFFF, accent, .30f);
        int left = box.x + inset, right = box.right() - inset, top = box.y + inset, bottom = box.bottom() - inset;
        edgeGlow(left, box.y, right, box.y + 1, Math.clamp(mouseX, left, right), box.y, Math.abs(mouseY - box.y), reach, peak, tint);
        edgeGlow(left, box.bottom() - 1, right, box.bottom(), Math.clamp(mouseX, left, right), box.bottom(), Math.abs(mouseY - box.bottom()), reach, peak, tint);
        edgeGlow(box.x, top, box.x + 1, bottom, box.x, Math.clamp(mouseY, top, bottom), Math.abs(mouseX - box.x), reach, peak, tint);
        edgeGlow(box.right() - 1, top, box.right(), bottom, box.right(), Math.clamp(mouseY, top, bottom), Math.abs(mouseX - box.right()), reach, peak, tint);
    }

    /** One border line of {@link #edgeReveal}: a radial glow seen only through a 1 px slit. */
    private void edgeGlow(int x1, int y1, int x2, int y2, int cx, int cy, int distance, int reach, int peak, int tint) {
        if (distance >= reach || x2 - x1 < 1 || y2 - y1 < 1) return;
        float near = 1 - distance / (float)reach;
        int opacity = Math.round(peak * near * near * 2.2f);
        if (opacity < 3) return;
        graphics.enableScissor(x1, y1, x2, y2);
        try {
            paint.softGlow(graphics, cx, cy, reach * 2, tint, Math.min(255, opacity));
        } finally {
            graphics.disableScissor();
        }
    }

    protected static float luminance(int color) {
        return ((color >> 16 & 255) * .299f + (color >> 8 & 255) * .587f + (color & 255) * .114f) / 255f;
    }

    /** The custom palette's colour for a role (0 accent, 1 glow, 2 background, 3 surface). */
    protected int customColor(int role) {
        var palette = settings.preferences.customPalette;
        int[] fallback = {0xFFB58CFF, 0xFF4B2E83, 0xFF120E1C, 0xFF3A2C55};
        return palette != null && palette.size() == 4 && palette.get(role) != null ? palette.get(role) | 0xFF000000 : fallback[role];
    }

    // ---- theme engine ----
    /** The theme card under the mouse this frame (set while drawing) and the one being previewed. */
    protected String frameThemeHover, themeHoverKey;
    protected long themeHoverSince;
    private long themeChangeSeen;
    /** The engine channel this GUI draws with (set by applyThemeLook). */
    protected dev.koth.ui.theme.KothThemeEngine.Channel themeChannel = dev.koth.ui.theme.KothThemeEngine.DASHBOARD;

    /** Call while drawing a theme card the mouse is over: after a moment the whole GUI previews that theme. */
    protected void hoverThemePreview(String key) { frameThemeHover = key; }

    /** The theme being previewed right now (null when none). */
    protected String previewedTheme() {
        return settings.preferences.themeHoverPreview && themeHoverKey != null && System.nanoTime() - themeHoverSince > 180_000_000L ? themeHoverKey : null;
    }

    /**
     * Sets this frame's colours: the chosen theme (or the one being hover-previewed) goes through the theme engine,
     * which eases every surface, text and line colour when it changes.
     */
    protected void applyThemeLook(dev.koth.ui.theme.KothThemeEngine.Channel channel, String themeKey, int chosenAccent,
                                  int baseFallback, int glowFallback, int surfaceFallback) {
        var prefs = settings.preferences;
        themeChannel = channel;
        KothBlatancy.colorblind = prefs.colorblindRisk;
        if (client != null) dev.koth.ui.KothFpsGuard.update(settings, client.getCurrentFps());
        String hovered = frameThemeHover;
        frameThemeHover = null;
        if (!java.util.Objects.equals(hovered, themeHoverKey)) {
            themeHoverKey = hovered;
            themeHoverSince = System.nanoTime();
        }
        String key = themeKey == null ? "" : themeKey;
        int accentTarget = chosenAccent;
        String preview = previewedTheme();
        if (preview != null && !preview.equals(key)) {
            var previewColors = themeColors(preview);
            if (previewColors != null) {
                key = preview;
                accentTarget = palette(previewColors, 1, chosenAccent);
            }
        }
        var colors = themeColors(key);
        int themeBase = palette(colors, 3, baseFallback);
        int glow = palette(colors, 2, glowFallback);
        int themeSurface = palette(colors, 4, surfaceFallback);
        // Remember the real theme's glow (not a hover preview) so the in-game ArrayList can follow the theme.
        if (channel == dev.koth.ui.theme.KothThemeEngine.DASHBOARD && key.equals(themeKey == null ? "" : themeKey)) {
            prefs.themeGlow = glow | 0xFF000000;
        }
        var look = dev.koth.ui.theme.KothThemeEngine.frame(channel, prefs, key, accentTarget, glow, themeBase, themeSurface,
            prefs.ambient ? glow : themeBase);
        accent = look.accent();
        base = look.base();
        surface = look.surface();
        ambient = look.ambient();
        INK = look.ink();
        MUTED = look.muted();
        OBSIDIAN = look.obsidian();
        CHROME = look.chrome();
        ROW_FILL = look.rowFill();
        ROW_HOVER = look.rowHover();
        PANEL_FILL = look.panelFill();
        LEVEL_3 = look.level3();
        HAIRLINE = look.hairline();
        line = HAIRLINE;
        if (themeChanged != themeChangeSeen) {
            if (themeChangeSeen != 0 || System.nanoTime() - themeChanged < 500_000_000L) dev.koth.ui.theme.KothThemeEngine.celebrate(channel, accent);
            themeChangeSeen = themeChanged;
        }
    }

    /** The theme change effect (ripple, sweep or wash) over a box; nothing once it has played. */
    protected void drawThemeTransition(Box frame) {
        if (frame != null) dev.koth.ui.theme.KothThemeEngine.drawTransition(themeChannel, settings.preferences, graphics, paint, frame.x, frame.y, frame.w, frame.h);
    }

    /** Theme colours in catalog order (name, accent, glow, background, surface, description). */
    protected List<JsonElement> themeColors(String id) {
        if (!CUSTOM_THEME.equals(id)) return catalog.themes().get(id);
        var colors = new java.util.ArrayList<JsonElement>();
        colors.add(new com.google.gson.JsonPrimitive("Custom"));
        for (int i = 0; i < 4; i++) colors.add(new com.google.gson.JsonPrimitive(hexColor(customColor(i))));
        colors.add(new com.google.gson.JsonPrimitive("Your four colours"));
        return colors;
    }


    protected static final class Box {
        public final int x;
        public final int y;
        public final int w;
        public final int h;
        public Box(int x, int y, int w, int h) { this.x = x; this.y = y; this.w = w; this.h = h; }
        public int x() { return x; }
        public int y() { return y; }
        public int w() { return w; }
        public int h() { return h; }
        @Override public boolean equals(Object o) { return o instanceof Box other && java.util.Objects.equals(x, other.x) && java.util.Objects.equals(y, other.y) && java.util.Objects.equals(w, other.w) && java.util.Objects.equals(h, other.h); }
        @Override public int hashCode() { return java.util.Objects.hash(x, y, w, h); }
        public int right() { return x + w; }
        public int bottom() { return y + h; }
        public boolean has(double px, double py) { return px >= x && px < right() && py >= y && py < bottom(); }
        public boolean overlaps(Box other) { return x < other.right() && right() > other.x && y < other.bottom() && bottom() > other.y; }
    
    }

    protected static final class Hit {
        public final Box area;
        public final Runnable left;
        public final Runnable right;
        public final Runnable middle;
        public Hit(Box area, Runnable left, Runnable right) { this(area, left, right, null); }
        public Hit(Box area, Runnable left, Runnable right, Runnable middle) { this.area = area; this.left = left; this.right = right; this.middle = middle; }
        public Box area() { return area; }
        public Runnable left() { return left; }
        public Runnable right() { return right; }
        @Override public boolean equals(Object o) { return o instanceof Hit other && java.util.Objects.equals(area, other.area) && java.util.Objects.equals(left, other.left) && java.util.Objects.equals(right, other.right); }
        @Override public int hashCode() { return java.util.Objects.hash(area, left, right); }
    }

    protected static final class KeyCapture {
        public final String module;
        public final String setting;
        public final Consumer<JsonElement> update;
        public KeyCapture(String module, String setting, Consumer<JsonElement> update) { this.module = module; this.setting = setting; this.update = update; }
        public String module() { return module; }
        public String setting() { return setting; }
        public Consumer<JsonElement> update() { return update; }
        @Override public boolean equals(Object o) { return o instanceof KeyCapture other && java.util.Objects.equals(module, other.module) && java.util.Objects.equals(setting, other.setting) && java.util.Objects.equals(update, other.update); }
        @Override public int hashCode() { return java.util.Objects.hash(module, setting, update); }
    }

    protected static final class Scroll {
        public final Box area;
        public final Consumer<Integer> move;
        public final IntPredicate canMove;
        public Scroll(Box area, Consumer<Integer> move, IntPredicate canMove) { this.area = area; this.move = move; this.canMove = canMove; }
        public Box area() { return area; }
        public Consumer<Integer> move() { return move; }
        public IntPredicate canMove() { return canMove; }
        @Override public boolean equals(Object o) { return o instanceof Scroll other && java.util.Objects.equals(area, other.area) && java.util.Objects.equals(move, other.move) && java.util.Objects.equals(canMove, other.canMove); }
        @Override public int hashCode() { return java.util.Objects.hash(area, move, canMove); }
        public Scroll(Box area, Consumer<Integer> move) { this(area, move, ignored -> true); }
    
    }

    protected static final class PanelDrag {
        public final int x;
        public final int y;
        public final float startX;
        public final float startY;
        public PanelDrag(int x, int y, float startX, float startY) { this.x = x; this.y = y; this.startX = startX; this.startY = startY; }
        public int x() { return x; }
        public int y() { return y; }
        public float startX() { return startX; }
        public float startY() { return startY; }
        @Override public boolean equals(Object o) { return o instanceof PanelDrag other && java.util.Objects.equals(x, other.x) && java.util.Objects.equals(y, other.y) && java.util.Objects.equals(startX, other.startX) && java.util.Objects.equals(startY, other.startY); }
        @Override public int hashCode() { return java.util.Objects.hash(x, y, startX, startY); }
    }

    protected static final class HudDrag {
        public final Box stage;
        public final KothHud.Widget widget;
        public final int offsetX;
        public final int offsetY;
        public final float startX;
        public final float startY;
        public HudDrag(Box stage, KothHud.Widget widget, int offsetX, int offsetY, float startX, float startY) { this.stage = stage; this.widget = widget; this.offsetX = offsetX; this.offsetY = offsetY; this.startX = startX; this.startY = startY; }
        public Box stage() { return stage; }
        public KothHud.Widget widget() { return widget; }
        public int offsetX() { return offsetX; }
        public int offsetY() { return offsetY; }
        public float startX() { return startX; }
        public float startY() { return startY; }
        @Override public boolean equals(Object o) { return o instanceof HudDrag other && java.util.Objects.equals(stage, other.stage) && java.util.Objects.equals(widget, other.widget) && java.util.Objects.equals(offsetX, other.offsetX) && java.util.Objects.equals(offsetY, other.offsetY) && java.util.Objects.equals(startX, other.startX) && java.util.Objects.equals(startY, other.startY); }
        @Override public int hashCode() { return java.util.Objects.hash(stage, widget, offsetX, offsetY, startX, startY); }
    }

    protected static final class Edit {
        public final String id;
        public Box box;
        public String text;
        public Consumer<String> action;
        public Runnable accept;
        public final int limit;
        public boolean invalid;
        public boolean commitOnBlur;
        public Edit(String id, Box box, String text, Consumer<String> action, Runnable accept) {
            this(id, box, text, action, accept, 128);
        }
        public Edit(String id, Box box, String text, Consumer<String> action, Runnable accept, int limit) {
            this.id = id;
            this.box = box;
            this.text = text;
            this.action = action;
            this.accept = accept;
            this.limit = limit;
        }
        public void set(String next) { text = next; invalid = false; action.accept(next); }
    }

    protected static final class Popup {
        public final Box anchor;
        public final String current;
        public final List<String> values;
        public final Consumer<String> select;
        public int offset, focused, visible = 1;
        public boolean keyboard;
        public final long opened = System.nanoTime();

        public Popup(Box anchor, String current, List<String> values, Consumer<String> select) {
            this.anchor = anchor;
            this.current = current;
            this.values = values;
            this.select = select;
            focused = current == null ? 0 : Math.max(0, values.indexOf(current));
            offset = Math.max(0, focused - 2);
        }

        public void move(int index) {
            keyboard = true;
            focused = index;
            offset = Math.clamp(offset, Math.max(0, focused - visible + 1), focused);
        }
    }

    protected static final class Slider {
        public final Box box;
        public final double min;
        public final double max;
        public final double step;
        public final Consumer<Double> value;
        public Slider(Box box, double min, double max, double step, Consumer<Double> value) { this.box = box; this.min = min; this.max = max; this.step = step; this.value = value; }
        public Box box() { return box; }
        public double min() { return min; }
        public double max() { return max; }
        public double step() { return step; }
        public Consumer<Double> value() { return value; }
        @Override public boolean equals(Object o) { return o instanceof Slider other && java.util.Objects.equals(box, other.box) && java.util.Objects.equals(min, other.min) && java.util.Objects.equals(max, other.max) && java.util.Objects.equals(step, other.step) && java.util.Objects.equals(value, other.value); }
        @Override public int hashCode() { return java.util.Objects.hash(box, min, max, step, value); }
        private double lastX = Double.NaN, position;

        /** First press: jumps to the cursor, unless Shift is held (then it keeps the value and only moves finely). */
        public void start(double x, double current) {
            position = fine() ? Math.clamp(current, 0, 1) : Math.clamp((x - box.x) / box.w, 0, 1);
            lastX = x;
            if (!fine()) set(x);
        }

        private static boolean fine() {
            var client = net.minecraft.client.MinecraftClient.getInstance();
            return client != null && client.getWindow() != null && (net.minecraft.client.util.InputUtil.isKeyPressed(client.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT)
                || net.minecraft.client.util.InputUtil.isKeyPressed(client.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT));
        }

        public void set(double x) {
            double t;
            if (Double.isNaN(lastX)) t = Math.clamp((x - box.x) / box.w, 0, 1);
            else {
                // Shift: the knob moves a tenth as far as the mouse, for precise values.
                double moved = (x - lastX) / box.w;
                t = position = Math.clamp(position + (fine() ? moved * .1 : moved), 0, 1);
                if (!fine() && x >= box.x && x <= box.right()) t = position = Math.clamp((x - box.x) / box.w, 0, 1);
            }
            lastX = x;
            double requested = min + (max - min) * t;
            value.accept(step > 0 ? Math.clamp(min + Math.round((requested - min) / step) * step, min, max) : requested);
        }
    
    }

    protected static final class ColorPicker {
        public final Box anchor;
        public final String label;
        public final Consumer<JsonElement> save;
        public final boolean transparency;
        public float hue, saturation, brightness;
        public float opacity = 1;
        public int saved;

        public ColorPicker(Box anchor, String label, int rgb, Consumer<JsonElement> save, boolean transparency) {
            this.anchor = anchor;
            this.label = label;
            this.save = save;
            this.transparency = transparency;
            saved = rgb;
            setRgb(rgb);
        }

        public void setRgb(int rgb) {
            opacity = transparency ? (rgb >>> 24) / 255f : 1;
            float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
            if (hsb[1] > 0) hue = hsb[0];
            saturation = hsb[1];
            brightness = hsb[2];
        }

        public int rgb() {
            return Math.round(opacity * 255) << 24 | Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
        }

        public void commit() {
            int current = rgb();
            if (current == saved) return;
            save.accept(new JsonPrimitive(transparency ? String.format(Locale.ROOT, "#%08X", current) : hexColor(current)));
            saved = current;
        }
    }

    protected static final class ColorDrag {
        public final Box box;
        public final int mode;
        public ColorDrag(Box box, int mode) { this.box = box; this.mode = mode; }
        public Box box() { return box; }
        public int mode() { return mode; }
        @Override public boolean equals(Object o) { return o instanceof ColorDrag other && java.util.Objects.equals(box, other.box) && java.util.Objects.equals(mode, other.mode); }
        @Override public int hashCode() { return java.util.Objects.hash(box, mode); }
        public void set(ColorPicker picker, double x, double y) {
            float position = (float) Math.clamp((x - box.x) / (box.w - 1), 0, 1);
            if (mode == 2) { picker.opacity = position; return; }
            if (mode == 1) {
                picker.hue = position;
                return;
            }
            picker.saturation = position;
            picker.brightness = 1 - (float) Math.clamp((y - box.y) / (box.h - 1), 0, 1);
        }
    
    }

    // Implemented by a subclass layer.
    protected abstract void drawModuleIcon(int icon, int x, int y, int size);
}
