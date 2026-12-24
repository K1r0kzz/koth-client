package dev.koth.ui.screen;

import dev.koth.visuals.module.impl.christmas.christmas.SnowfallRenderer;
import com.google.gson.JsonPrimitive;
import dev.koth.config.KothCatalog;
import dev.koth.config.KothKeyChord;
import dev.koth.config.KothSettings;
import dev.koth.module.KothRuntimeModules;
import dev.koth.ui.KothUiProfiler;
import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

/**
 * KOTH PvP GUI: one window with a sidebar (FEATURES: Combat, Movement, Visuals, Player, DonutSMP, Bots, Network; OTHERS: Configs,
 * Friends, Themes, Client Settings), a two-column grid of module cards, and a floating settings panel beside the window.
 *
 * <p>This class owns the frame: scaling, palette, open/close animation, page routing and all input. The parts are
 * drawn by {@link PvpSidebar}, {@link PvpModuleGrid}, {@link PvpSettingsPanel} and {@link PvpPages}; they read the
 * shared state below and use the drawing helpers of {@link DashboardBase} (same package, so protected members are
 * reachable through {@code gui.}).
 */
public final class KothPvpGui extends DropdownSettings {
    // ---- pages ----
    static final List<String> FEATURES = List.of("Combat", "Movement", "Visuals", "Player", "DonutSMP", "Bots", "Network");
    static final List<String> OTHERS = List.of("Configs", "Friends", "Themes", PvpPages.CLIENT_SETTINGS);

    // ---- window metrics (logical pixels, laid out for 1080p) ----
    static final int WINDOW_MAX_W = 1110, WINDOW_MAX_H = 740;
    static final int SIDEBAR_COLLAPSED = 64, SIDEBAR_EXPANDED = 214;
    static final int WINDOW_RADIUS = 14;
    static final int PANEL_W = 340, PANEL_GAP = 16;
    /**
     * Layout system shared by every part: all positions and sizes are multiples of GRID (4 px).
     * PAD = content inner padding, GAP = space between cards, radii for card / pill / chip.
     */
    static final int GRID = 4, PAD = 24, GAP = 12, RADIUS_CARD = 10, RADIUS_PILL = 8, RADIUS_CHIP = 6;
    /** Type scale (font sizes): page title, card title, body, small label, micro label. */
    static final int TYPE_TITLE = 26, TYPE_HEADING = 15, TYPE_BODY = 12, TYPE_LABEL = 11, TYPE_MICRO = 10;
    /** Settings panel slide 0..1 (the window glides left as it opens) and whether it sits beside the window. */
    double panelSlide;
    boolean panelBesideWindow = true;

    // ---- palette, set every frame by applyPvpLook() ----
    /** Window background (alpha follows the Transparent setting), sidebar fill, card fill and card hover fill. */
    int windowFill, sidebarFill, cardFill, cardHover, cardBorder;
    /** Primary text, secondary text, faint text (section labels), and the secondary accent. */
    int ink, muted, faint, accent2;
    boolean light;

    // ---- shared state the parts read and write ----
    /** Current page: one of FEATURES or OTHERS. */
    String page;
    /** Module grid scroll (pixels) per page. */
    final java.util.Map<String, Integer> gridScroll = new java.util.HashMap<>();
    /** Module whose settings panel is open (null when closed). */
    String settingsModule;
    long settingsOpenedAt;
    int settingsScroll;
    /** Sidebar expansion 0..1 (eased from hover, at the Sidebar speed). */
    double sidebarOpen;
    /** Boxes drawn this frame (null until drawn). */
    Box windowBox, sidebarBox, contentBox, settingsBox;

    private long closingStarted;
    private long lastFrame;

    // ---- open / close animation ----
    /** Opacity of everything the window draws this frame (1 outside the open/close animation). */
    float fade = 1f;
    /** Seconds of open / close animation shown so far (-1 = not started); see {@link #motion()}. */
    private double openClock = -1, closeClock = -1;
    /** Module whose settings panel is sliding out after being closed. */
    private String panelLeaving;
    /** Autotest only: keeps the sidebar expanded without a mouse over it. */
    private boolean autotestSidebar;
    /**
     * True while the in-game autotest drives this screen: the real mouse is ignored (hover and clicks), so a cursor
     * left over the game window cannot expand the sidebar or right-click a card and reopen a settings panel.
     */
    private static final boolean AUTOTEST = !System.getProperty("koth.autotest.only", "").isEmpty();

    /**
     * Autotest hook (KothAutoTest, -PprodTestOnly=pvp): "page:Combat", "settings:Aura", "settings:" (close),
     * "search:text", "sidebar:true", "light:true", "close". Returns what it did, for the log.
     */
    public String autotest(String action) {
        int colon = action.indexOf(':');
        String verb = colon < 0 ? action : action.substring(0, colon), value = colon < 0 ? "" : action.substring(colon + 1);
        switch (verb) {
            case "page" -> setPage(value);
            case "settings" -> {
                if (value.isEmpty()) closeSettings();
                else if (!value.equals(settingsModule)) openSettings(value);
            }
            case "search" -> { search = value; gridScroll.clear(); }
            case "sidebar" -> autotestSidebar = Boolean.parseBoolean(value);
            case "light" -> { settings.preferences.pvpLight = Boolean.parseBoolean(value); settings.save(); }
            case "close" -> close();
            default -> { return "unknown " + action; }
        }
        return action + " -> page=" + page + " settings=" + settingsModule + " search=" + search;
    }

    public KothPvpGui(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
        String saved = settings.preferences.pvpPage;
        page = FEATURES.contains(saved) || OTHERS.contains(saved) ? saved : "Combat";
        KothUiSounds.pvpOpen();
    }

    /** Opens the page of a module and its settings panel (from a module's own key or the quick switch). */
    public void focusModule(String name) {
        if (name == null || name.isBlank()) return;
        for (var entry : catalog.modules()) {
            if (!entry.name().equals(name)) continue;
            String target = pageOf(entry.category());
            if (target == null) return;
            setPage(target);
            openSettings(entry.name());
            return;
        }
    }

    // =====================================================================
    // Catalog helpers
    // =====================================================================

    /** The sidebar page a catalog category belongs to; null when there is none. */
    static String pageOf(String category) {
        if (category == null) return null;
        return switch (category) {
            case "Combat" -> "Combat";
            case "Movement" -> "Movement";
            case "Visuals" -> "Visuals";
            case "DonutSMP" -> "DonutSMP";
            case "Bots" -> "Bots";
            case "Network" -> "Network";
            case "Client settings" -> PvpPages.CLIENT_SETTINGS;
            default -> "Player";
        };
    }

    /** Modules of a FEATURES page, A to Z, filtered by the search text (name or description). */
    List<KothCatalog.Entry> modules(String featurePage) {
        String query = search == null ? "" : search.strip();
        // Asked for every frame; the answer only changes with the page, the search or the catalog.
        if (listed == null || listedFrom != catalog.modules() || listedCount != catalog.modules().size()
            || !listedPage.equals(featurePage) || !listedQuery.equals(query)) {
            listed = List.copyOf(query.isEmpty() ? pageModules(featurePage) : found(query));
            listedFrom = catalog.modules();
            listedCount = listedFrom.size();
            listedPage = featurePage;
            listedQuery = query;
        }
        return listed;
    }

    private List<KothCatalog.Entry> listed, listedFrom;
    private int listedCount;
    private String listedPage = "", listedQuery = "";
    private static final java.util.Comparator<KothCatalog.Entry> BY_NAME =
        java.util.Comparator.comparing(entry -> KothCatalog.displayName(entry.name()), String.CASE_INSENSITIVE_ORDER);

    private List<KothCatalog.Entry> pageModules(String featurePage) {
        var result = new ArrayList<KothCatalog.Entry>();
        for (var entry : catalog.modules()) if (featurePage.equals(pageOf(entry.category()))) result.add(entry);
        result.sort(BY_NAME);
        return result;
    }

    /** Matches from all pages: names first, the closest on top, then descriptions. */
    private List<KothCatalog.Entry> found(String query) {
        String words = query.toLowerCase(Locale.ROOT), letters = letters(query);
        var ranks = new java.util.HashMap<KothCatalog.Entry, Integer>();
        for (var entry : catalog.modules()) {
            if (pageOf(entry.category()) == null) continue;
            String name = KothCatalog.displayName(entry.name());
            // A search of signs only, like "+", is taken as written.
            int rank = letters.isEmpty() ? name.toLowerCase(Locale.ROOT).contains(words) ? 0 : -1 : rank(name, letters);
            if (rank < 0 && moduleDescription(entry).toLowerCase(Locale.ROOT).contains(words)) rank = 9;
            if (rank >= 0) ranks.put(entry, rank);
        }
        var result = new ArrayList<>(ranks.keySet());
        result.sort(java.util.Comparator.<KothCatalog.Entry>comparingInt(ranks::get).thenComparing(BY_NAME));
        return result;
    }

    /** How well a name answers the search, 0 best, -1 not at all. Spaces, capitals and accents do not count. */
    private static int rank(String name, String query) {
        if (query.isEmpty()) return -1;
        String all = letters(name);
        if (all.equals(query)) return 0;
        if (all.startsWith(query)) return 1;
        var initials = new StringBuilder();
        int at = 0;
        boolean word = false;
        for (String part : name.split("[^\\p{L}\\p{N}]+")) {
            String plain = letters(part);
            if (plain.isEmpty()) continue;
            initials.append(plain.charAt(0));
            word |= all.startsWith(query, at);
            at += plain.length();
        }
        if (word) return 2;
        if (query.length() > 1 && initials.toString().startsWith(query)) return 3;
        return all.contains(query) ? 4 : -1;
    }

    private static String letters(String text) {
        return java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD).replaceAll("[^\\p{L}\\p{N}]", "").toLowerCase(Locale.ROOT);
    }

    KothCatalog.Entry entry(String name) {
        if (name == null) return null;
        for (var entry : catalog.modules()) if (entry.name().equals(name)) return entry;
        return null;
    }

    /** Modules that are new in this version: their name carries a small "Beta" tag. */
    private static final java.util.Set<String> BETA = java.util.Set.of("Christmas Hat", "Snowy Menus", "World Lyrics", "Surround");
    private static final String BETA_TEXT = "Beta";
    private static final int BETA_H = 16, BETA_PAD = 6;

    /** Room the "Beta" tag of this module needs beside its name, with the gap before it; 0 when it has none. */
    int betaRoom(String name) {
        return BETA.contains(name) ? 8 + textWidth(BETA_TEXT, TYPE_MICRO, true) + BETA_PAD * 2 : 0;
    }

    /** Draws the "Beta" tag after a name that ends at x, centred on cy. */
    void drawBeta(String name, int x, int cy, float opacity) {
        int room = betaRoom(name);
        if (room == 0) return;
        Box tag = new Box(x + 8, cy - BETA_H / 2, room - 8, BETA_H);
        int fill = alpha(accent, (light ? .12f : .16f) * opacity);
        plate(tag, 5, fill, fill, alpha(accent, .34f * opacity));
        int color = light ? accent : mix(accent, 0xFFFFFFFF, .35f);
        text(BETA_TEXT, tag.x + BETA_PAD, Math.round(cy - typography.capMiddle(TYPE_MICRO, true)), TYPE_MICRO, alpha(color, opacity), true);
    }

    boolean moduleEnabled(String name) { return enabled(name); }

    boolean moduleImplemented(String name) { return KothRuntimeModules.implemented(name); }

    void toggle(String name) {
        if (!KothRuntimeModules.implemented(name)) { KothUiSounds.reject(); return; }
        toggleModule(name, enabled(name));
    }

    /** Short key label for a module ("R", "SHIFT") or "" when unbound / not bindable. */
    String bindLabel(String name) {
        if (!KothRuntimeModules.hasModuleKey(name) || KothRuntimeModules.moduleKeyCode(name) < 0) return "";
        String key = dev.koth.hud.KothHudCards.shortKey(KothRuntimeModules.moduleKey(name));
        return key == null ? "" : key.toUpperCase(Locale.ROOT);
    }

    /** Starts listening for a module key (next key or mouse button binds it; Esc cancels, Backspace clears). */
    void listenForBind(String name) {
        if (!KothRuntimeModules.hasModuleKey(name)) { KothUiSounds.reject(); return; }
        edit = null;
        keyCapture = new KeyCapture(name, "", value -> KothRuntimeModules.setModuleKey(name, value.getAsInt()));
    }

    boolean listeningForBind(String name) {
        return keyCapture != null && keyCapture.module.equals(name) && keyCapture.setting.isEmpty();
    }

    // =====================================================================
    // Navigation
    // =====================================================================

    void setPage(String next) {
        if (next == null || next.equals(page)) return;
        page = next;
        settings.preferences.pvpPage = next;
        popup = null;
        if (edit != null && !"pvp-search".equals(edit.id)) edit = null;
        KothUiSounds.category();
    }

    void openSettings(String name) {
        if (name == null) return;
        if (name.equals(settingsModule)) { closeSettings(); return; }
        settingsModule = name;
        settingsOpenedAt = System.nanoTime();
        settingsOpened.put(name, settingsOpenedAt);
        settingsScroll = 0;
        popup = null;
        keyCapture = null;
        KothUiSounds.panelOpen();
    }

    void closeSettings() {
        if (settingsModule == null) return;
        settingsModule = null;
        popup = null;
        KothUiSounds.panelClose();
    }

    void focusSearch() {
        edit = new Edit("pvp-search", null, search, next -> {
            search = next;
            gridScroll.clear();
        }, () -> edit = null);
    }

    // =====================================================================
    // Palette
    // =====================================================================

    /** Sets this frame's palette and the shared control tokens (see {@link PvpTheme}). */
    private void applyPvpLook() { PvpTheme.apply(this); }

    /** The accent at a position 0..1 along the primary to secondary gradient (flat when the gradient is off). */
    int accentAt(double t) {
        if (!settings.preferences.pvpGradient) return accent;
        double wave = settings.preferences.motion ? .5 + .5 * Math.sin(frameTime / 1_000_000_000.0 * 1.6 + t * Math.PI * 2) : t;
        return mix(accent, accent2, (float) Math.clamp(wave, 0, 1));
    }

    // =====================================================================
    // Frame
    // =====================================================================

    /** One frame of the open / close animation. */
    private record Motion(float veil, float fade, float scale, float lift, float tilt, boolean done) {}

    private static double easeOutCubic(double t) {
        return 1 - Math.pow(1 - t, 3);
    }

    /**
     * Open: ease-out quint over the Speed setting. The window fades in over the first 60 % while it grows from 97.5 %
     * (Fade) or 95 % (Tilt, a deeper rise; no rotation) and rises a few pixels into place. Close: 55 % of the time,
     * ease-in, the window shrinks a little and sinks as it fades. Everything fades together through {@link #fade}.
     */
    private Motion motion() {
        var prefs = settings.preferences;
        boolean closing = closingStarted != 0;
        if (!prefs.motion) return new Motion(closing ? 0 : 1, 1, 1, 0, 0, closing);
        double duration = Math.clamp(prefs.pvpAnimSpeed, 100, 1000) / 1000.0;
        boolean deep = "Tilt".equals(prefs.pvpAnimation);
        double p = Math.clamp(openClock / duration, 0, 1);
        double e = 1 - Math.pow(1 - p, 5);
        double fadeIn = easeOutCubic(Math.clamp(p / .6, 0, 1));
        double veil = easeOutCubic(Math.clamp(p / .7, 0, 1));
        float scale = (float) (deep ? .95 + .05 * e : .975 + .025 * e);
        float lift = (float) ((deep ? 18 : 10) * (1 - e));
        if (!closing) return new Motion((float) veil, (float) fadeIn, scale, lift, 0, false);
        double q = Math.clamp(closeClock / (duration * .55), 0, 1);
        double in = q * q;
        return new Motion((float) (veil * (1 - q)), (float) (fadeIn * (1 - in)), scale - .02f * (float) in,
            lift + 6 * (float) in, 0, q >= 1);
    }

    @Override
    public void close() {
        if (settings.preferences.motion && closingStarted == 0) {
            closingStarted = System.nanoTime();
            KothUiSounds.panelClose();
            return;
        }
        client.setScreen(parentScreen);
    }

    @Override
    public void renderBackground(DrawContext g, int x, int y, float delta) {
        if (client != null && client.world == null && dev.koth.ui.menu.KothMenus.styled()) {
            dev.koth.ui.menu.KothMenus.background(g, width, height);
        }
    }

    @Override
    public void render(DrawContext g, int x, int y, float delta) {
        KothUiProfiler.frameStarted();
        graphics = g;
        frameTime = System.nanoTime();
        frameHoveredModule = null;
        frameHoveredWarning = null;
        frameConflictNote = null;
        hoveredSettingTitle = null;
        hoveredSettingDescription = null;
        settingsOpened.values().removeIf(start -> frameTime - start >= 450_000_000L);
        switchChanged.values().removeIf(start -> frameTime - start >= 320_000_000L);
        typography.family(settings.preferences.pvpFont);
        typography.beginFrame();
        paint.beginFrame();
        hits.clear();
        scrollers.clear();
        hitClip = null;

        var prefs = settings.preferences;
        int fbW = Math.max(320, client.getWindow().getFramebufferWidth());
        int fbH = Math.max(220, client.getWindow().getFramebufferHeight());
        float userScale = Math.clamp(prefs.dropdownScale, .75f, 1.25f) * dev.koth.ui.KothUiScale.resolution(fbW, fbH);
        screenWidth = Math.max(320, Math.round(fbW / userScale));
        screenHeight = Math.max(220, Math.round(fbH / userScale));
        unitX = ((float) width / fbW) * userScale;
        unitY = ((float) height / fbH) * userScale;
        mouseX = AUTOTEST ? -10_000 : (int) Math.round(x / unitX);
        mouseY = AUTOTEST ? -10_000 : (int) Math.round(y / unitY);
        applyPvpLook();

        double dt = lastFrame == 0 ? .016 : Math.clamp((frameTime - lastFrame) / 1_000_000_000.0, 0, .05);
        lastFrame = frameTime;
        // The animation clock moves at most 1/60 s a frame, so the slow first frames (fonts and tiles being built)
        // never swallow the start of the animation: it always plays from its first frame.
        double animStep = Math.min(dt, 1 / 60.0);
        openClock = openClock < 0 ? 0 : openClock + animStep;
        if (closingStarted != 0) closeClock = closeClock < 0 ? 0 : closeClock + animStep;
        Motion m = motion();
        if (m.done()) {
            client.setScreen(parentScreen);
            return;
        }

        // Layout: [sidebar | content] is one window; the sidebar pushes the content (never covers it) and the
        // window grows with it. The settings panel sits beside the window; the whole group stays centred, so the
        // window glides left when the panel opens. The content width never changes, so cards do not reflow.
        int h = Math.min(WINDOW_MAX_H, screenHeight - 40);
        int roomForPanel = PANEL_W + PANEL_GAP;
        int contentW = Math.min(WINDOW_MAX_W - SIDEBAR_COLLAPSED, screenWidth - 40 - SIDEBAR_EXPANDED - roomForPanel);
        boolean panelFits = contentW >= 600;
        if (!panelFits) contentW = Math.max(420, Math.min(WINDOW_MAX_W - SIDEBAR_COLLAPSED, screenWidth - 40 - SIDEBAR_EXPANDED));

        // Sidebar: expands while the mouse is over it, at the Sidebar speed.
        int previousW = sidebarBox == null ? SIDEBAR_COLLAPSED : sidebarBox.w;
        boolean overSidebar = autotestSidebar || sidebarBox != null && new Box(sidebarBox.x, sidebarBox.y, previousW, h).has(mouseX, mouseY)
            && popup == null && colorPicker == null && drag == null && rangeDrag == null;
        double speed = Math.clamp(prefs.pvpSidebarSpeed, 50, 600) / 1000.0;
        double step = prefs.motion ? dt / speed : 1;
        sidebarOpen = Math.clamp(sidebarOpen + (overSidebar ? step : -step), 0, 1);
        double eased = sidebarOpen < .5 ? 4 * Math.pow(sidebarOpen, 3) : 1 - Math.pow(-2 * sidebarOpen + 2, 3) / 2;
        int sidebarW = (int) Math.round(SIDEBAR_COLLAPSED + (SIDEBAR_EXPANDED - SIDEBAR_COLLAPSED) * eased);

        // Settings panel slide (0 closed .. 1 open), eased like the sidebar.
        double panelTarget = settingsModule != null && closingStarted == 0 ? 1 : 0;
        panelSlide += (panelTarget - panelSlide) * (prefs.motion ? -Math.expm1(-14 * dt) : 1);
        if (Math.abs(panelTarget - panelSlide) < .002) panelSlide = panelTarget;

        int w = sidebarW + contentW;
        int group = w + (panelFits ? (int) Math.round(roomForPanel * panelSlide) : 0);
        int wx = (screenWidth - group) / 2, wy = (screenHeight - h) / 2;
        windowBox = new Box(wx, wy, w, h);
        sidebarBox = new Box(wx, wy, sidebarW, h);
        contentBox = new Box(wx + sidebarW, wy, contentW, h);
        panelBesideWindow = panelFits;

        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.scale(unitX, unitY);
            // Backdrop veil.
            super.fill(0, 0, screenWidth, screenHeight, alpha(0xFF000000, .30f * m.veil()));

            // Open / close animation around the centre of the window group (window + settings panel).
            float cx = wx + group / 2f, cy = wy + h / 2f;
            pose.translate(cx, cy + m.lift());
            if (m.tilt() != 0) pose.rotate(m.tilt());
            pose.scale(m.scale(), m.scale());
            pose.translate(-cx, -cy);

            fade = m.fade();
            try {
                if (fade > .004f) drawWindow();
                drawSnow(m, cx, cy);
            } finally {
                fade = 1f;
            }
            playHoverSound();
        } finally {
            pose.popMatrix();
        }
        settings.notices.draw(g);
        KothUiProfiler.frameFinished();
    }

    /** Snowy Menus: snow lies on the window and on the settings panel, and the far flakes pass behind both. */
    private void drawSnow(Motion m, float cx, float cy) {
        if (!SnowfallRenderer.active() || fade <= .004f) return;
        snowOn("pvp.window", windowBox, fade, m, cx, cy);
        if (panelSlide <= .02 || settingsModule == null && panelLeaving == null) return;
        // The same slide and fade the panel itself is drawn with.
        double slide = Math.clamp(panelSlide, 0, 1);
        int px = panelBesideWindow ? windowBox.right() + PANEL_GAP : Math.max(8, windowBox.right() - PANEL_W - 12);
        int dx = (int) Math.round((panelBesideWindow ? -20 : 20) * (1 - slide));
        snowOn("pvp.settings", new Box(px + dx, windowBox.y, PANEL_W, windowBox.h), fade * (float) (slide * slide * (3 - 2 * slide)), m, cx, cy);
    }

    private void snowOn(String key, Box box, float alpha, Motion m, float cx, float cy) {
        float factor = (float) client.getWindow().getScaleFactor();
        float sx = unitX * factor, sy = unitY * factor;
        SnowfallRenderer.panel(key, (cx + (box.x - cx) * m.scale()) * sx, (cy + m.lift() + (box.y - cy) * m.scale()) * sy,
            box.w * m.scale() * sx, box.h * m.scale() * sy, WINDOW_RADIUS * m.scale() * sy, alpha);
    }

    private PvpSidebar sidebar;
    private PvpModuleGrid grid;
    private PvpSettingsPanel settingsPanel;
    private PvpPages pages;

    private void drawWindow() {
        if (sidebar == null) {
            sidebar = new PvpSidebar(this);
            grid = new PvpModuleGrid(this);
            settingsPanel = new PvpSettingsPanel(this);
            pages = new PvpPages(this);
        }
        Box frame = windowBox;
        // Shadow and window plate are cached textures keyed by size. The window width changes on every frame of
        // the sidebar animation, so: the shadow width snaps to 24 px steps (a handful of textures, not one per
        // frame) and, once fully shown, the plate keeps one size (content width + a corner under the opaque sidebar).
        if (fade > .5f) {
            int shadowW = Math.max(48, Math.round(frame.w / 24f) * 24);
            paint.dialogShadow(graphics, frame.x + (frame.w - shadowW) / 2, frame.y, shadowW, frame.h);
        }
        Box plateBox = fade < 1f ? frame
            : new Box(contentBox.x - WINDOW_RADIUS * 2, frame.y, contentBox.w + WINDOW_RADIUS * 2, frame.h);
        plate(plateBox, WINDOW_RADIUS, windowFill, windowFill, light ? 0x18000000 : 0x14FFFFFF);

        // Content first, then the sidebar over it (the expanded sidebar overlaps the content).
        Box content = contentBox;
        switch (page) {
            case "Configs" -> pages.drawConfigs(content);
            case "Friends" -> pages.drawFriends(content);
            case "Themes" -> pages.drawThemes(content);
            case PvpPages.CLIENT_SETTINGS -> pages.drawClientSettings(content, grid);
            default -> grid.draw(content);
        }
        graphics.createNewRootLayer();
        sidebar.draw(sidebarBox);

        // Settings panel beside the window.
        settingsBox = null;
        if (settingsModule != null && entry(settingsModule) == null) settingsModule = null;
        if (settingsModule != null) panelLeaving = settingsModule;
        String shownPanel = settingsModule != null ? settingsModule : panelSlide > .01 ? panelLeaving : null;
        if (shownPanel != null && entry(shownPanel) != null) {
            graphics.createNewRootLayer();
            int px = panelBesideWindow ? frame.right() + PANEL_GAP : Math.max(8, frame.right() - PANEL_W - 12);
            Box panelBox = new Box(px, frame.y, PANEL_W, frame.h);
            if (settingsModule != null) {
                settingsBox = panelBox;
                settingsPanel.draw(panelBox, entry(shownPanel));
            } else {
                // Sliding out after a close: drawn only, it takes no clicks or scrolling.
                int hitCount = hits.size(), scrollCount = scrollers.size();
                settingsPanel.draw(panelBox, entry(shownPanel));
                hits.subList(hitCount, hits.size()).clear();
                scrollers.subList(scrollCount, scrollers.size()).clear();
            }
        }

        if (colorPicker != null) { graphics.createNewRootLayer(); drawColorPicker(colorPicker); }
        else if (popup != null) drawPopupList();
    }

    /** Floating list for select settings (same behaviour as the Dropdown GUI's popup). */
    private void drawPopupList() {
        Popup shown = popup;
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        int margin = 8, gap = 5, rowH = 26, inset = 4;
        int w = Math.max(124, shown.anchor.w);
        int x = Math.clamp(shown.anchor.x, margin, Math.max(margin, screenWidth - w - margin));
        int below = screenHeight - shown.anchor.bottom() - margin - gap;
        int above = shown.anchor.y - margin - gap;
        int wanted = Math.min(9, shown.values.size()) * rowH + inset * 2;
        boolean down = below >= wanted || below >= above;
        int available = down ? below : above;
        shown.visible = Math.min(shown.values.size(), Math.clamp((available - inset * 2) / rowH, 1, 9));
        int h = shown.visible * rowH + inset * 2;
        int y = Math.clamp(down ? shown.anchor.bottom() + gap : shown.anchor.y - gap - h, margin, Math.max(margin, screenHeight - h - margin));
        var list = new Box(x, y, w, h);
        shown.offset = Math.clamp(shown.offset, 0, shown.values.size() - shown.visible);
        paint.dialogShadow(graphics, x, y, w, h);
        plate(list, 10, LEVEL_3 | 0xFF000000, LEVEL_3 | 0xFF000000, alpha(accent, .40f));
        scrollers.add(new Scroll(list, delta -> shown.offset = Math.clamp(shown.offset + Integer.signum(delta), 0, shown.values.size() - shown.visible)));
        for (int i = 0; i < shown.visible; i++) {
            int index = i + shown.offset;
            String value = shown.values.get(index);
            Box row = new Box(x + inset, y + inset + i * rowH, w - inset * 2, rowH);
            boolean selected = value.equals(shown.current);
            boolean over = row.has(mouseX, mouseY) || shown.keyboard && index == shown.focused;
            if (over) plate(row, 6, alpha(accent, .16f), alpha(accent, .16f), 0);
            text(fit(value, row.w - 24, 11, selected), row.x + 8, row.y + 7, 11, selected ? accent : over ? ink : muted, selected);
            if (selected) right("✓", row.right() - 7, row.y + 7, 11, accent);
            tap(row, () -> { popup = null; shown.select.accept(value); }, null);
        }
    }

    // =====================================================================
    // Input
    // =====================================================================

    @Override
    public boolean mouseClicked(Click event, boolean twice) {
        if (AUTOTEST) return true;
        if (keyCapture != null) {
            var capture = keyCapture;
            keyCapture = null;
            int modifiers = capture.setting.isEmpty() ? 0 : event.buttonInfo().modifiers();
            capture.update.accept(new JsonPrimitive(KothKeyChord.encode(1000 + event.button(), modifiers)));
            settings.save();
            KothUiSounds.keyLatch();
            return true;
        }
        mouseX = (int) Math.round(event.x() / unitX);
        mouseY = (int) Math.round(event.y() / unitY);
        if (edit != null && edit.commitOnBlur) edit.accept.run();
        Edit before = edit;
        edit = null;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            Runnable action = switch (event.button()) {
                case GLFW.GLFW_MOUSE_BUTTON_LEFT -> hit.left;
                case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> hit.right;
                case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> hit.middle;
                default -> null;
            };
            if (action != null && hit.area.has(mouseX, mouseY)) {
                int sounds = KothUiSounds.playedCount();
                action.run();
                if (KothUiSounds.playedCount() == sounds) KothUiSounds.click();
                if (drag == null && rangeDrag == null && colorDrag == null) settings.save();
                return true;
            }
        }
        if (popup != null) { popup = null; return true; }
        if (colorPicker != null) { closeColorPicker(); return true; }
        // A click outside the window and the panel closes the panel; a second one leaves the search alone.
        boolean inside = windowBox != null && windowBox.has(mouseX, mouseY) || settingsBox != null && settingsBox.has(mouseX, mouseY);
        if (!inside && settingsModule != null) { closeSettings(); return true; }
        if (before != null && "pvp-search".equals(before.id)) return true;
        return true;
    }

    @Override
    public boolean mouseDragged(Click event, double dx, double dy) {
        double lx = event.x() / unitX, ly = event.y() / unitY;
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (colorDrag != null) { colorDrag.set(colorPicker, lx, ly); return true; }
        if (rangeDrag != null) { rangeDrag.set(lx); return true; }
        if (drag != null) { drag.set(lx); return true; }
        return false;
    }

    @Override
    public boolean mouseReleased(Click event) {
        double lx = event.x() / unitX, ly = event.y() / unitY;
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (colorDrag != null) {
            colorDrag.set(colorPicker, lx, ly);
            colorPicker.commit();
            colorDrag = null;
            settings.save();
            return true;
        }
        if (rangeDrag != null) { rangeDrag = null; settings.save(); return true; }
        if (drag != null) { drag = null; settings.save(); return true; }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (AUTOTEST) return true;
        double lx = x / unitX, ly = y / unitY;
        double pixels = -vertical * 36;
        if (pixels != 0 && Math.signum(pixels) != Math.signum(wheelRemainder)) wheelRemainder = 0;
        wheelRemainder += pixels;
        int delta = (int) wheelRemainder;
        if (delta == 0) return vertical != 0;
        wheelRemainder -= delta;
        for (int i = scrollers.size() - 1; i >= 0; i--) {
            Scroll item = scrollers.get(i);
            if (item.area.has(lx, ly) && item.canMove.test(delta)) {
                item.move.accept(delta);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput event) {
        int key = event.key();
        if (keyCapture != null) {
            KeyCapture capture = keyCapture;
            if (!capture.setting.isEmpty() && KothKeyChord.isModifier(key)) return true;
            keyCapture = null;
            if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_UNKNOWN) {
                boolean clear = key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE;
                int mods = clear || capture.setting.isEmpty() ? 0 : event.modifiers();
                capture.update.accept(new JsonPrimitive(KothKeyChord.encode(clear ? -1 : key, mods)));
                settings.save();
                KothUiSounds.keyLatch();
            }
            return true;
        }
        if (popup != null) {
            Popup shown = popup;
            switch (key) {
                case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_TAB -> popup = null;
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                    popup = null;
                    shown.select.accept(shown.values.get(shown.focused));
                }
                case GLFW.GLFW_KEY_UP -> shown.move(Math.floorMod(shown.focused - 1, shown.values.size()));
                case GLFW.GLFW_KEY_DOWN -> shown.move((shown.focused + 1) % shown.values.size());
                default -> {}
            }
            return true;
        }
        boolean control = (event.modifiers() & dev.koth.render.KothPlatform.SHORTCUT) != 0;
        boolean shift = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (colorPicker != null) { closeColorPicker(); return true; }
            if (edit != null) { edit = null; return true; }
            if (settingsModule != null) { closeSettings(); return true; }
            if (!search.isEmpty()) { search = ""; gridScroll.clear(); return true; }
            close();
            return true;
        }
        if (control && key == GLFW.GLFW_KEY_F) { focusSearch(); return true; }
        // Ctrl+Tab: back to the classic Dashboard (HUD editor, full settings).
        if (control && key == GLFW.GLFW_KEY_TAB) { dev.koth.client.KothClient.openClassicDashboard(parentScreen); return true; }
        if (control && edit == null && colorPicker == null && (key == GLFW.GLFW_KEY_Y || key == GLFW.GLFW_KEY_Z && shift)) { redoLast(); return true; }
        if (control && key == GLFW.GLFW_KEY_Z && edit == null && colorPicker == null) { undoLast(); return true; }
        if (edit == null) {
            if (frameTime - opened > 200_000_000L && isGuiToggleKey(event)) { close(); return true; }
            if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.offsetByCodePoints(search.length(), -1));
                gridScroll.clear();
                return true;
            }
            return false;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !edit.text.isEmpty()) {
            edit.set(edit.text.substring(0, edit.text.offsetByCodePoints(edit.text.length(), -1)));
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            edit.accept.run();
        } else if (control && key == GLFW.GLFW_KEY_A) {
            edit.set("");
        } else if (control && key == GLFW.GLFW_KEY_V) {
            String pasted = client.keyboard.getClipboard().replace('\r', ' ').replace('\n', ' ');
            int available = Math.max(0, edit.limit - edit.text.length());
            edit.set(edit.text + pasted.substring(0, Math.min(available, pasted.length())));
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput event) {
        if (!event.isValidChar()) return false;
        String typed = event.asString();
        if (edit == null && keyCapture == null && colorPicker == null && FEATURES.contains(page) && !typed.equals(" ")) {
            // Typing anywhere on a module page searches.
            focusSearch();
            edit.set(edit.text + typed);
            return true;
        }
        if (edit == null || edit.text.length() >= edit.limit) return false;
        edit.set(edit.text + typed);
        return true;
    }

    private boolean isGuiToggleKey(KeyInput event) {
        if (client == null || client.options == null) return false;
        for (var binding : client.options.allKeys) {
            String id = binding.getId();
            if ((id.equals("key.kothclient.open") || id.equals("key.kothclient.open_alternate") || id.equals("key.kothclient.open_dropdown"))
                    && binding.matchesKey(event)) return true;
        }
        return false;
    }

    @Override
    public void removed() {
        if (colorPicker != null) closeColorPicker();
        settings.save();
        if (skyPreview != null) skyPreview.close();
        closeShowcase();
        super.removed();
    }

    // ---- hooks the shared base classes need ----
    @Override protected boolean drawerTray() { return false; }
    @Override protected boolean switchGlow() { return false; }
    @Override protected float glassOpacity() { return 1f; }
    @Override protected void restartCatalog() {}
    @Override protected void showPopup(Box origin, List<String> options, Consumer<String> select) { showPopup(origin, null, options, select); }
    @Override protected void showPopup(Box origin, String current, List<String> options, Consumer<String> select) {
        if (!options.isEmpty()) popup = new Popup(origin, current, options, select);
    }
    /** Setting tooltip text for this frame (the settings panel may show it). */
    String hoveredSettingTitle, hoveredSettingDescription;
    @Override protected void onSettingHovered(String label, String description) {
        hoveredSettingTitle = label;
        hoveredSettingDescription = description;
    }

    // =====================================================================
    // Drawing with the open/close fade: every primitive the parts use multiplies its alpha by fade.
    // =====================================================================

    /** A colour with its alpha multiplied by {@link #fade}. */
    int faded(int color) {
        if (fade >= 1f) return color;
        return Math.round((color >>> 24) * Math.max(0f, fade)) << 24 | color & 0xFFFFFF;
    }

    private static int average(int a, int b) {
        int alpha = ((a >>> 24) + (b >>> 24)) / 2;
        int red = ((a >> 16 & 0xFF) + (b >> 16 & 0xFF)) / 2;
        int green = ((a >> 8 & 0xFF) + (b >> 8 & 0xFF)) / 2;
        int blue = ((a & 0xFF) + (b & 0xFF)) / 2;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    @Override
    protected void fill(int x, int y, int w, int h, int color) {
        super.fill(x, y, w, h, faded(color));
    }

    @Override
    protected void gradient(int x, int y, int w, int h, int first, int last) {
        super.gradient(x, y, w, h, faded(first), faded(last));
    }

    @Override
    protected void gradientLine(int x, int y, int w, int color) {
        super.gradientLine(x, y, w, faded(color));
    }

    @Override
    protected void text(String value, int x, int y, int size, int color, boolean bold) {
        int shown = faded(color);
        // Text with alpha under 4 is drawn opaque by the font renderer: skip it instead.
        if (fade < 1f && (shown >>> 24) < 4) return;
        super.text(value, x, y, size, shown, bold);
    }

    @Override
    protected void plate(Box box, int radius, int top, int bottom, int border) {
        if (fade >= 1f) {
            super.plate(box, radius, top, bottom, border);
            return;
        }
        int opacity = Math.round(255 * Math.max(0f, fade));
        if (opacity <= 0 || box.w < 2 || box.h < 2) return;
        // A flat tinted mask drawn at an opacity: no new texture per animation frame (a two-colour plate bakes
        // its colours into the texture, so it is drawn flat with the average colour while fading).
        paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, radius, top == bottom ? top : average(top, bottom), border, opacity);
    }

    @Override
    protected void glow(Box box, int radius, int color, float strength) {
        super.glow(box, radius, color, strength * fade);
    }

    @Override
    protected void drawModuleIcon(int icon, int x, int y, int size, int tint) {
        super.drawModuleIcon(icon, x, y, size, faded(tint));
    }

    /** {@code paint.bitmap} with the fade applied. */
    void bitmap(Object key, int x, int y, int w, int h, int color, java.util.function.Supplier<java.awt.image.BufferedImage> painter) {
        paint.bitmap(graphics, key, x, y, w, h, faded(color), painter);
    }

    /** {@code paint.fadingPanel} with the fade applied. */
    void fadingPanel(int x, int y, int w, int h, int radius, int fill, int border, int opacity) {
        paint.fadingPanel(graphics, x, y, w, h, radius, fill, border, Math.round(opacity * Math.max(0f, fade)));
    }

    /** {@code paint.softGlow} with the fade applied. */
    void softGlow(int cx, int cy, int diameter, int color, int opacity) {
        paint.softGlow(graphics, cx, cy, diameter, color, Math.round(opacity * Math.max(0f, fade)));
    }
}
