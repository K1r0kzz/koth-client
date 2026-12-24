package dev.koth.ui.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.config.KothCatalog;
import dev.koth.config.KothKeyChord;
import dev.koth.config.KothSettings;
import dev.koth.config.KothShareCodes;
import dev.koth.hud.KothHudCards;
import dev.koth.module.KothBlatancy;
import dev.koth.module.KothPresets;
import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothLiquidGlass;
import dev.koth.ui.KothUiProfiler;
import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * KOTH Liquid Glass Dropdown ClickGUI v2:
 * Full-height frosted glass category columns, monochrome/theme-synced X/10 blatancy badges,
 * liquid gliding hover pills, exact-click-origin ripple waves, ambient cursor constellation particles,
 * Live Theme Studio, Interactive Command Terminal (":"), Active Keybinds Quick-Map,
 * Figma-style Shift+Click Multi-Select Bulk Action Bar, Smart Virtual Columns, Live Risk Shield,
 * Auto-Peek world transparency, 4 animated layout choreographies, and Empty-Canvas Radial Ring.
 */
public final class KothDropdownGui extends DropdownSettings {
    private static final double OPEN_MS = 290.0;
    private static final double CLOSE_MS = 165.0;

    private final DropdownLayout layout;
    private final DropdownEffects effects = new DropdownEffects();
    private boolean liquid;
    private long closingStarted;
    private long lastPhysicsFrame;
    private long lastSweepAt;
    private long resetAllArmed;

    // Smooth per-module enabled crossfade (0..1) and chevron rotation animations
    private final Map<String, Double> enableBlend = new HashMap<>();
    private final Map<String, Double> chevronAnim = new HashMap<>();

    // Column drag state + magnetic snap guides
    private DropdownLayout.Column draggingCol;
    private double colDragOffsetX, colDragOffsetY;
    private double colDragStartX, colDragStartY;
    private boolean colDraggedMoved;
    private List<DropdownLayout.GuideLine> snapGuides = List.of();
    private long lastHeaderClickTime;
    private String lastHeaderClickKey;

    // Ghost / Peek mode
    private boolean manualPeek;
    private double peekAmount;

    // Popovers (mutually exclusive)
    private enum DockPopover { NONE, RISK, LAYOUT, THEME, KEYBINDS, COLUMN_MENU }
    private DockPopover activePopover = DockPopover.NONE;
    private Box popoverAnchor;
    private String popoverColumnKey;
    private long popoverOpened;
    private int themePreviewAccent;
    private int themeStudioTab;
    private int themeSwatchScroll;

    // Interactive Mini Command Terminal (":")
    private boolean commandBarOpen;
    private long commandBarOpened;
    private String commandText = "";
    private String commandFeedback = "";
    private long commandFeedbackAt;

    // Figma-style Multi-Select (Shift + Left-Click): the selection itself lives in DashboardModules
    private double bulkBarAnim;

    // Empty-canvas right-click Radial Quick-Action Ring
    private RadialMenu radial;

    // Quick config creation inside Loadouts smart column
    private String newConfigName = "";

    // Hover tooltip & z-order occlusion state
    private String hoveredSettingTitle;
    private String hoveredSettingDesc;
    private String frameSettingTitle;
    private String frameSettingDesc;
    private long settingHoverStarted;
    private String frameDockTipTitle;
    private String frameDockTipBody;
    private Box lastDockBox;
    private DropdownLayout.Column topColumnUnderMouse;

    // Press feedback flash
    private Box pressBox;
    private long pressTime;

    // Top search match & keyboard navigation index across search results
    private KothCatalog.Entry topSearchMatch;
    private String topSearchColKey;
    private int searchFocusIdx;
    private int searchTotalMatches;
    private final List<Map.Entry<String, KothCatalog.Entry>> searchMatches = new ArrayList<>();

    // Live column width resize drag state
    private boolean resizingColWidth;
    private double resizeStartX;
    private int resizeStartWidth;

    // Session snapshot for instant 1-click experiment rollback
    private KothSettings.Profile sessionSnapshot;
    private long sessionSnapshotAt;

    // Track radial slice hover transitions for pentatonic chimes
    private int lastRadialSlice = -1;

    // Tactile press bounce key + timestamp
    private String bounceRowKey;
    private long bounceRowAt;

    // Cached telemetry (refreshed every ~200ms)
    private DropdownLayout.RiskReport cachedRisk = new DropdownLayout.RiskReport(0, 0, 0, 0, List.of());
    private int cachedModifiedCount;
    private long riskComputedAt;

    // Slide-In settings: the module each panel shows over its list, the one sliding back out, and the list scroll to restore.
    private final Map<String, String> slidModule = new java.util.LinkedHashMap<>();
    private final Map<String, String> slidLeaving = new HashMap<>();
    private final Map<String, Integer> slidListScroll = new HashMap<>();
    private final Map<String, Double> slideAnim = new HashMap<>();
    /** Name typed for the next saved workspace (Layout studio). */
    private String workspaceName = "";

    public KothDropdownGui(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
        this.layout = new DropdownLayout(settings, catalog);
        this.lastSweepAt = opened;
        KothUiSounds.whoosh();
    }

    /** Opens, expands and scrolls to a specific module (called from runtime hooks, Quick Switch, Keybinds Map or Terminal). */
    public void focusModule(String name) {
        if (name == null || name.isBlank()) return;
        catalog.modules().stream().filter(entry -> entry.name().equals(name)).findFirst().ifPresent(item -> {
            String cat = item.category();
            layout.syncColumns();
            var col = layout.column(cat);
            if (col != null) {
                layout.persisted(cat).collapsed = false;
                col.openProgress = 1.0;
                layout.bringToFront(col);
                if (slideIn()) slideOpen(cat, item);
                else expandedRows.add(rowKey(cat, name));
                selectedModule = name;
                settingsOpened.put(name, System.nanoTime());
                KothUiSounds.panelOpen();
            }
        });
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

    private float windowVisibility() {
        if (!settings.preferences.motion) return 1f;
        double in = Math.clamp((frameTime - opened) / (OPEN_MS * 1_000_000.0), 0, 1);
        double appear = 1 - Math.pow(1 - in, 3);
        if (closingStarted == 0) return (float) appear;
        double out = Math.clamp((frameTime - closingStarted) / (CLOSE_MS * 1_000_000.0), 0, 1);
        return (float) (appear * (1 - out * out));
    }

    @Override
    public void renderBackground(DrawContext g, int x, int y, float delta) {
        if (client != null && client.world == null && dev.koth.ui.menu.KothMenus.styled()) {
            dev.koth.ui.menu.KothMenus.background(g, width, height);
        }
        if (settings.preferences.translucent && settings.preferences.frosted && client != null && client.world == null
                && !dev.koth.ui.KothFpsGuard.throttled()) {
            try { g.applyBlur(); } catch (RuntimeException alreadyBlurred) {}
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
        frameSettingTitle = null;
        frameSettingDesc = null;
        frameDockTipTitle = null;
        frameDockTipBody = null;
        topSearchMatch = null;
        topSearchColKey = null;
        searchMatches.clear();
        searchTotalMatches = 0;
        showcaseAnchorCol = null; if (!showcaseDragging) showcaseCard = null;
        int previewAccent = activePopover == DockPopover.THEME ? themePreviewAccent : 0;
        themePreviewAccent = 0;

        settingsOpened.values().removeIf(start -> frameTime - start >= 450_000_000L);
        switchChanged.values().removeIf(start -> frameTime - start >= 320_000_000L);
        effects.pruneRipples(frameTime);
        typography.family(settings.preferences.uiFont);
        typography.beginFrame();
        paint.beginFrame();

        var prefs = settings.preferences;
        liquid = prefs.translucent && prefs.frosted && client.world != null && !dev.koth.ui.KothFpsGuard.throttled();
        // The workspace name field belongs to the Layout studio: it lets go when the studio closes.
        if (edit != null && "dd-ws-name".equals(edit.id) && activePopover != DockPopover.LAYOUT) edit = null;
        if (liquid) {
            KothLiquidGlass.begin();
            liquid = KothLiquidGlass.active();
        }

        hits.clear();
        scrollers.clear();
        hitClip = null;

        int fbW = Math.max(320, client.getWindow().getFramebufferWidth());
        int fbH = Math.max(220, client.getWindow().getFramebufferHeight());
        // Your size setting on top of the window size (laid out for 1080p), so any GUI scale looks the same.
        float userScale = Math.clamp(prefs.dropdownScale, .75f, 1.25f) * dev.koth.ui.KothUiScale.resolution(fbW, fbH);
        screenWidth = Math.max(320, Math.round(fbW / userScale));
        screenHeight = Math.max(220, Math.round(fbH / userScale));
        unitX = ((float) width / fbW) * userScale;
        unitY = ((float) height / fbH) * userScale;
        mouseX = (int) Math.round(x / unitX);
        mouseY = (int) Math.round(y / unitY);

        applyThemeLook(dev.koth.ui.theme.KothThemeEngine.DROPDOWN, prefs.dropdownTheme,
            previewAccent != 0 ? previewAccent : settings.dropdownAccent(), 0xFF07040F, 0xFF4C1D95, 0xFF150C26);

        if (closingStarted != 0 && frameTime - closingStarted >= CLOSE_MS * 1_000_000.0) {
            if (liquid) KothLiquidGlass.end();
            client.setScreen(parentScreen);
            return;
        }

        double dt = lastPhysicsFrame == 0 ? 0.016 : Math.clamp((frameTime - lastPhysicsFrame) / 1_000_000_000.0, 0, .05);
        lastPhysicsFrame = frameTime;

        int colW = Math.clamp(prefs.dropdownColumnWidth, 200, 320);
        int configuredMaxH = Math.clamp(prefs.dropdownMaxHeight, 240, 960);
        layout.ensureLayout(screenWidth, screenHeight, colW, configuredMaxH);
        layout.stepPhysics(dt, draggingCol, prefs.motion);

        // Ghost / Peek mode (Auto-Peek only fires on active module setting drags!)
        boolean spaceHeld = edit == null && !quickSwitch && !commandBarOpen && keyCapture == null && !shortcutSheet
            && client.getWindow() != null
            && InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_SPACE);
        boolean autoPeek = prefs.dropdownAutoPeek && peekOwnerModule != null && (drag != null || rangeDrag != null || colorDrag != null);
        boolean peeking = manualPeek || spaceHeld || autoPeek;
        double peekTarget = peeking ? 1.0 : 0.0;
        peekAmount += (peekTarget - peekAmount) * (prefs.motion ? -Math.expm1(-16.0 * dt) : 1.0);
        if (Math.abs(peekTarget - peekAmount) < .004) peekAmount = peekTarget;

        // Smooth animation for floating Multi-Select Bulk Action Bar
        double bulkTarget = multiSelected.isEmpty() ? 0.0 : 1.0;
        bulkBarAnim += (bulkTarget - bulkBarAnim) * (prefs.motion ? -Math.expm1(-18.0 * dt) : 1.0);
        if (Math.abs(bulkTarget - bulkBarAnim) < .004) bulkBarAnim = bulkTarget;

        // Precompute dock footprint & top-most column under cursor for airtight z-order occlusion
        boolean dockTop = !"Bottom".equals(prefs.dropdownDockPos);
        int dockH = 44, dockMargin = 14;
        int dockW = Math.min(screenWidth - dockMargin * 2, 1220);
        lastDockBox = new Box((screenWidth - dockW) / 2, dockTop ? 14 : screenHeight - dockH - 14, dockW, dockH);
        topColumnUnderMouse = null;
        boolean overlayBlocking = quickSwitch || radial != null || colorPicker != null
            || activePopover != DockPopover.NONE || popup != null || commandBarOpen || shortcutSheet;
        if (!overlayBlocking && !lastDockBox.has(mouseX, mouseY) && (lastSelectorBox == null || !lastSelectorBox.has(mouseX, mouseY))) {
            List<DropdownLayout.Column> allCols = layout.columns();
            for (int i = allCols.size() - 1; i >= 0; i--) {
                var c = allCols.get(i);
                if (c.closingAt != 0) continue;
                if (mouseX >= c.x && mouseX < c.x + colW && mouseY >= c.y && mouseY < c.y + c.lastRenderedHeight) {
                    topColumnUnderMouse = c;
                    break;
                }
            }
        }

        // Refresh live telemetry every ~200ms
        if (frameTime - riskComputedAt > 200_000_000L) {
            riskComputedAt = frameTime;
            cachedRisk = layout.riskReport(this::conflictNote);
            cachedModifiedCount = layout.modifiedModuleCount();
            categoryCounts.clear();
            for (var item : catalog.modules()) {
                int[] count = categoryCounts.computeIfAbsent(item.category(), ignored -> new int[2]);
                count[1]++;
                if (enabled(item.name())) count[0]++;
            }
        }

        float visibility = windowVisibility();
        double elapsedSec = (frameTime - opened) / 1_000_000_000.0;
        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.scale(unitX, unitY);

            // Soft backdrop veil (fades out cleanly in Peek mode!)
            float dimStrength = (liquid ? .12f : .26f) * visibility * (float) (1.0 - peekAmount * .88);
            if (dimStrength > .005f) fill(0, 0, screenWidth, screenHeight, alpha(0xFF000000, dimStrength));

            // Ambient interactive glass constellation particles behind columns!
            boolean guarded = dev.koth.ui.KothFpsGuard.throttled();
            if (prefs.dropdownParticles && prefs.motion && peekAmount < .6 && !guarded) {
                effects.drawConstellation(graphics, paint, screenWidth, screenHeight, mouseX, mouseY,
                    accent, dt, elapsedSec, visibility * (float) (1.0 - peekAmount));
            }

            // Subtle ambient top aurora wash behind the dock
            if (prefs.ambient && prefs.motion && peekAmount < .5 && !guarded) {
                int ax = (int) Math.round(screenWidth * (.5 + .18 * Math.sin(elapsedSec * .18)));
                paint.softGlow(graphics, ax, dockTop ? 16 : screenHeight - 16, Math.min(720, screenWidth / 2),
                    accent, Math.round(34 * visibility * (1f - (float) peekAmount)));
            }

            // Magnetic snap guide lines while dragging
            if (draggingCol != null && !snapGuides.isEmpty()) drawSnapGuides();

            // Draw all category & smart columns in z-order (front-most last)
            List<DropdownLayout.Column> cols = layout.columns();
            for (int i = 0; i < cols.size(); i++) {
                DropdownLayout.Column col = cols.get(i);
                boolean isPeekOwner = autoPeek && col.key.equals(peekOwnerColumn);
                float colGhost = isPeekOwner ? 0f : (float) peekAmount;
                int bodyBudget = layout.bodyBudgetFor(col, screenHeight, configuredMaxH, prefs.dropdownFillHeight, dockTop);
                int hitsBefore = hits.size(), scrollersBefore = scrollers.size();
                drawColumn(col, colW, bodyBudget, visibility, colGhost, dt, elapsedSec);
                if (col.closingAt != 0) {
                    // A panel popping out is only a picture: nothing in it can be clicked or scrolled.
                    hits.subList(hitsBefore, hits.size()).clear();
                    scrollers.subList(scrollersBefore, scrollers.size()).clear();
                }
            }

            // Floating Liquid-Glass Command Dock, and the category bar right under it
            drawCommandDock(visibility, elapsedSec);
            drawSelectorStrip(visibility, elapsedSec);

            // Interactive Smart Search Tag & Recent Strip (glides cleanly under Search Bar while focused!)
            if (edit != null && "dd-search".equals(edit.id) && activePopover == DockPopover.NONE && !quickSwitch && radial == null && !commandBarOpen) {
                drawSearchTagStrip();
            }

            // Subtle live telemetry footer (when not occluded by bulk bar or command bar)
            if (dockTop && bulkBarAnim < .1 && !commandBarOpen && peekAmount < .25) {
                drawTelemetryFooter(visibility);
            }

            // Floating Bulk Action Bar when Shift+Click multi-select has modules selected
            if (bulkBarAnim > .02) drawBulkActionBar((float) bulkBarAnim, new Box(0, 0, screenWidth, screenHeight), true);

            // Interactive Mini Command Terminal (":")
            if (commandBarOpen) drawCommandTerminal();

            // Peek indicator banner
            if (peekAmount > .15) drawPeekIndicator((float) peekAmount);

            // Click press flash & floating info cards
            drawPress();
            drawTooltips();

            // Floating 3D cosmetic showcase drawn after all module rows & dock so KothShowcaseForce
            // never leaks enabled state into earlier draws in the frame
            if (peekAmount < .5 && !quickSwitch && !commandBarOpen) drawFloatingShowcase();

            // Theme changes: every colour morphs; the chosen effect (ripple, sweep or wash) plays across the screen.
            drawThemeTransition(new Box(0, 0, screenWidth, screenHeight));

            // Overlays (priority: Shortcut sheet > Quick Switch > Radial > ColorPicker > Popover > Popup)
            if (shortcutSheet) drawShortcutSheet(new Box(0, 0, screenWidth, screenHeight));
            else if (quickSwitch) drawQuickSwitch();
            else if (radial != null) drawRadialMenu();
            else if (colorPicker != null) drawColorPicker(colorPicker);
            else if (activePopover != DockPopover.NONE) drawActivePopover();
            else if (popup != null) drawDropdownPopup();

            playHoverSound();
        } finally {
            pose.popMatrix();
        }
        settings.notices.draw(g);
        if (liquid) KothLiquidGlass.end();
        KothUiProfiler.frameFinished();
    }

    // -------------------------------------------------------------------------
    // Floating Liquid-Glass Command Dock
    // -------------------------------------------------------------------------

    private void drawCommandDock(float visibility, double t) {
        var prefs = settings.preferences;
        boolean top = !"Bottom".equals(prefs.dropdownDockPos);
        Box dock = lastDockBox;

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (visibility < 1f) {
                float slide = (top ? -18f : 18f) * (1f - visibility);
                pose.translate(0, slide);
            }
            drawGlassSlab(dock, 16, true, visibility, false, true, t, 0);
            tap(dock, () -> {}, () -> {});

            int x = dock.x + 12;
            int cy = dock.y + dock.h / 2;

            // 1. KOTH Brand Logo + live enabled counter pill
            graphics.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x, cy - 11, 0, 0, 22, 22, 128, 128, 128, 128);
            dev.koth.ui.KothFestiveLogo.hat(graphics, x, cy - 11, 22, 1);
            x += 28;
            text("KOTH", x, cy - 8, 13, INK, true);
            x += textWidth("KOTH", 13, true) + 6;
            String activeTag = cachedRisk.enabledCount() + " on";
            int tagW = textWidth(activeTag, 9, true) + 12;
            Box tagBox = new Box(x, cy - 8, tagW, 16);
            plate(tagBox, 8, alpha(accent, cachedRisk.enabledCount() > 0 ? .26f : .12f),
                alpha(accent, .10f), alpha(accent, cachedRisk.enabledCount() > 0 ? .72f : .26f));
            text(activeTag, tagBox.x + 6, tagBox.y + 3, 9, cachedRisk.enabledCount() > 0 ? INK : MUTED, true);
            x += tagW + 8;

            // Streamer Mode shield and Soft Panic, right next to the counter.
            boolean streaming = enabled(dev.koth.module.KothStreamer.NAME);
            Box streamBtn = new Box(x, cy - 12, 24, 24);
            drawDockIconPill(streamBtn, "◎", streaming, accent, this::toggleStreamerMode, () -> focusModule(dev.koth.module.KothStreamer.NAME));
            dockHoverTip(streamBtn, "Streamer Mode" + (streaming ? " · on" : ""), "Hides your name, server address and coordinates · Right-click for its settings");
            x += 28;
            Box panicBtn = new Box(x, cy - 12, 24, 24);
            drawDockIconPill(panicBtn, "!", softPanicRestore != null, accent, this::toggleSoftPanic, null);
            dockHoverTip(panicBtn, "Soft Panic" + (softPanicRestore != null ? " · active" : ""),
                softPanicRestore != null ? "Click to switch your " + softPanicRestore.size() + " blatant modules back on"
                    : "Switches off every blatant (7/10+) module; click again to restore them exactly");
            x += 30;

            fill(x, dock.y + 11, 1, dock.h - 22, 0x20FFFFFF);
            x += 10;

            // Right-side controls laid out right-to-left so Search flexes cleanly!
            int rx = dock.right() - 10;

            // Switch to Main Dashboard
            String dashLabel = "▦ Dashboard";
            int dashW = textWidth(dashLabel, 10, true) + 20;
            Box dashBtn = new Box(rx - dashW, cy - 13, dashW, 26);
            drawDockPill(dashBtn, dashLabel, false, accent, () -> switchToDashboard(null), () -> openDashboardJumpMenu(dashBtn));
            dockHoverTip(dashBtn, "Main Dashboard", "Click to switch GUI (Ctrl+Tab) · Right-click to jump straight to Themes, HUD, Configs, Keybinds");
            rx = dashBtn.x - 6;

            // Quick Configs pill
            if (dock.w > 860) {
                String cfgName = prefs.loadedConfig != null && !prefs.loadedConfig.isBlank()
                    ? fit(prefs.loadedConfig, 66, 10, false) + " ▾" : "Configs ▾";
                int cfgW = Math.clamp(textWidth(cfgName, 10, false) + 18, 70, 104);
                Box cfgBtn = new Box(rx - cfgW, cy - 13, cfgW, 26);
                drawDockPill(cfgBtn, cfgName, false, accent, () -> {
                    var names = new ArrayList<>(prefs.profiles.keySet());
                    showPopup(cfgBtn, prefs.loadedConfig, names.isEmpty() ? List.of("No saved configs") : names, value -> {
                        if (prefs.profiles.containsKey(value)) loadConfigFromSwitch(value);
                    });
                }, () -> switchToDashboard("Configs"));
                dockHoverTip(cfgBtn, "Quick Configs", "Left-click to load a saved config · Right-click to open Config Manager");
                rx = cfgBtn.x - 6;
            }

            // Live Theme Studio Orb (click = Theme Studio popover, right-click = instant cycle theme!)
            Box themeOrb = new Box(rx - 28, cy - 13, 28, 26);
            drawThemeOrb(themeOrb);
            dockHoverTip(themeOrb, "Live Theme Studio", "Left-click for instant theme & glass studio · Right-click to cycle theme live");
            rx = themeOrb.x - 5;

            // Layout Studio button
            Box layoutBtn = new Box(rx - 28, cy - 13, 28, 26);
            drawDockIconPill(layoutBtn, "◫", activePopover == DockPopover.LAYOUT, accent,
                () -> togglePopover(DockPopover.LAYOUT, layoutBtn, null),
                this::cycleLayoutPreset);
            dockHoverTip(layoutBtn, "Layout Studio", "Left-click for Grid/Wing/Dock/Focus, scale, fill height & animations · Right-click to cycle");
            rx = layoutBtn.x - 5;

            // Keybinds Quick-Map button
            Box kbBtn = new Box(rx - 28, cy - 13, 28, 26);
            drawDockIconPill(kbBtn, "⌨", activePopover == DockPopover.KEYBINDS, accent,
                () -> togglePopover(DockPopover.KEYBINDS, kbBtn, null),
                () -> switchToDashboard("Keybinds"));
            dockHoverTip(kbBtn, "Keybinds Quick-Map", "Left-click to inspect & jump to all bound keys · Right-click for full Keyboard page");
            rx = kbBtn.x - 5;

            // Mini Command Terminal toggle (":")
            Box cmdBtn = new Box(rx - 30, cy - 13, 30, 26);
            drawDockIconPill(cmdBtn, ">_", commandBarOpen, accent, this::toggleCommandBar, null);
            dockHoverTip(cmdBtn, "Command Terminal ( : )", "Open instant command bar: toggle, bind, theme, layout, preset, friend, panic");
            rx = cmdBtn.x - 5;

            // Peek / Ghost Mode eye button
            Box peekBtn = new Box(rx - 28, cy - 13, 28, 26);
            drawDockIconPill(peekBtn, "◉", manualPeek || peekAmount > .5, accent,
                () -> { manualPeek = !manualPeek; KothUiSounds.click(); }, null);
            dockHoverTip(peekBtn, "Ghost Peek Mode", "Fade columns to inspect the live game world (or hold Space anytime)");
            rx = peekBtn.x - 6;

            // Smart Column toggles live in the category bar; the dock keeps them only when the bar is hidden.
            if (!prefs.dropdownSelectorBar) {
            Box loadColBtn = new Box(rx - 26, cy - 13, 26, 26);
            drawDockIconPill(loadColBtn, "◈", prefs.dropdownShowLoadoutsCol, accent,
                () -> toggleSmartColumn(DropdownLayout.SMART_LOADOUTS), null);
            dockHoverTip(loadColBtn, "Loadouts Smart Column", "Toggle floating Configs, PvP Modes & Risk Sweeps column");
            rx = loadColBtn.x - 4;

            Box actColBtn = new Box(rx - 26, cy - 13, 26, 26);
            drawDockIconPill(actColBtn, "●", prefs.dropdownShowActiveCol, accent,
                () -> toggleSmartColumn(DropdownLayout.SMART_ACTIVE), null);
            dockHoverTip(actColBtn, "Active Now Smart Column", "Toggle live column listing only enabled modules");
            rx = actColBtn.x - 4;

            Box favColBtn = new Box(rx - 26, cy - 13, 26, 26);
            drawDockIconPill(favColBtn, "★", prefs.dropdownShowFavoritesCol, accent,
                () -> toggleSmartColumn(DropdownLayout.SMART_FAVORITES), null);
            dockHoverTip(favColBtn, "Favorites Smart Column", "Toggle live column gathering all starred modules");
            rx = favColBtn.x - 8;
            }

            // Clean Monochrome/Theme Risk Shield Pill ("3/10 · Closet" — no red/yellow/green!)
            int peak = cachedRisk.peakRisk();
            String riskLabel = peak == 0 ? "0/10 · Safe" : peak + "/10 · " + KothBlatancy.label(peak);
            if (cachedRisk.conflictCount() > 0) riskLabel += " ⇄";
            int riskW = Math.clamp(textWidth(riskLabel, 10, true) + 20, 72, 128);
            Box riskBtn = new Box(rx - riskW, cy - 13, riskW, 26);
            boolean riskOpen = activePopover == DockPopover.RISK;
            drawDockPill(riskBtn, riskLabel, riskOpen || prefs.dropdownMaxRisk < 10, accent,
                () -> togglePopover(DockPopover.RISK, riskBtn, null),
                this::cloakAllToLegit);
            dockHoverTip(riskBtn, "Blatancy Shield", "Left-click for active module risk audit & ceiling filter · Right-click to Cloak Legit");
            rx = riskBtn.x - 6;

            // Modified-only smart filter pill ("✦ N" — 1 click filters to #changed!)
            if (cachedModifiedCount > 0 && dock.w > 980) {
                boolean changedActive = search.toLowerCase(Locale.ROOT).contains("#changed");
                String modLbl = "✦ " + cachedModifiedCount;
                int mw = textWidth(modLbl, 10, true) + 16;
                Box modBtn = new Box(rx - mw, cy - 13, mw, 26);
                drawDockPill(modBtn, modLbl, changedActive, accent, () -> {
                    if (changedActive) search = search.replaceAll("(?i)#changed\\s*", "").trim();
                    else search = (search.isBlank() ? "#changed" : search.trim() + " #changed");
                    KothUiSounds.click();
                }, null);
                dockHoverTip(modBtn, "Tweaked Modules Filter", cachedModifiedCount + " modules have custom settings · Click to filter (#changed)");
                rx = modBtn.x - 6;
            }

            // PvP Mode pill
            if (dock.w > 720) {
                String pLabel = pvp.isEmpty() ? "PvP ▾" : fit(pvpLabel(pvp), 62, 10, true) + " ▾";
                int pvpW = Math.clamp(textWidth(pLabel, 10, !pvp.isEmpty()) + 18, 56, 94);
                Box pvpBtn = new Box(rx - pvpW, cy - 13, pvpW, 26);
                drawDockPill(pvpBtn, pLabel, !pvp.isEmpty(), accent, () -> showPvpModes(pvpBtn), () -> { pvp = ""; });
                dockHoverTip(pvpBtn, "PvP Mode Filter", "Filter modules by game mode · Right-click to clear");
                rx = pvpBtn.x - 8;
            }

            // Flexible X-Ray Search field fills remaining center space!
            int searchW = Math.max(92, rx - x);
            Box searchBox = new Box(x, cy - 13, searchW, 26);
            boolean searching = edit != null && "dd-search".equals(edit.id);
            if (searching || !search.isEmpty()) glow(searchBox, 13, accent, searching ? .28f : .14f);
            plate(searchBox, 13, searching ? 0x28FFFFFF : 0x16FFFFFF, 0x0EFFFFFF,
                searching ? alpha(accent, .90f) : !search.isEmpty() ? alpha(accent, .55f) : 0x22FFFFFF);
            text("⌕", searchBox.x + 9, searchBox.y + 5, 12, searching || !search.isEmpty() ? accent : MUTED, false);
            int clearReserve = search.isEmpty() ? 6 : 24;
            int hitBadgeW = 0;
            if (!search.isBlank() && searchTotalMatches > 0) {
                String hitStr = searchTotalMatches + (searchTotalMatches == 1 ? " hit" : " hits");
                hitBadgeW = textWidth(hitStr, 8, true) + 12;
                Box hb = new Box(searchBox.right() - clearReserve - hitBadgeW - 2, searchBox.y + 5, hitBadgeW, 16);
                plate(hb, 8, alpha(accent, .24f), alpha(accent, .12f), alpha(accent, .65f));
                text(hitStr, hb.x + 6, hb.y + 4, 8, INK, true);
                hitBadgeW += 6;
            }
            field("dd-search", new Box(searchBox.x + 24, searchBox.y, Math.max(36, searchBox.w - 24 - clearReserve - hitBadgeW), searchBox.h),
                search, "Search or #on #legit #changed #fav…",
                next -> { search = next; searchFocusIdx = 0; },
                () -> {
                    var targetEntry = focusedSearchEntry();
                    if (targetEntry != null) {
                        if (InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT)
                                || InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT)) {
                            toggleRowExpand(targetEntry.getKey(), targetEntry.getValue());
                        } else if (KothRuntimeModules.implemented(targetEntry.getValue().name())) {
                            toggleModule(targetEntry.getValue().name(), enabled(targetEntry.getValue().name()));
                            riskComputedAt = 0;
                        }
                    }
                }, false);
            if (!search.isEmpty()) {
                Box clearBtn = new Box(searchBox.right() - 22, searchBox.y + 3, 20, 20);
                boolean overClr = clearBtn.has(mouseX, mouseY);
                text("×", clearBtn.x + 6, clearBtn.y + 2, 13, overClr ? INK : MUTED, false);
                tap(clearBtn, () -> { search = ""; edit = null; }, null);
            }
        } finally {
            pose.popMatrix();
        }
    }

    // -------------------------------------------------------------------------
    // Category & Panel Selector Bar (centered right under the search dock)
    // -------------------------------------------------------------------------

    private Box lastSelectorBox;
    private final Map<String, int[]> categoryCounts = new HashMap<>();
    /** Modules Soft Panic switched off, to switch back on when it is released (null when not active). */

    private record StripItem(String key, String label, String glyph, String count, int kind, int width) {}

    private static final int STRIP_CATEGORY = 0, STRIP_SMART = 1, STRIP_POPOVER = 2, STRIP_DIVIDER = 3, STRIP_MODE = 4, STRIP_QUICK = 5;

    private void drawSelectorStrip(float visibility, double t) {
        var prefs = settings.preferences;
        if (!prefs.dropdownSelectorBar) {
            lastSelectorBox = null;
            return;
        }
        boolean top = !"Bottom".equals(prefs.dropdownDockPos);
        int h = 28;
        // Shrinks in steps until it fits: utility labels go first, then counters, then category names.
        List<StripItem> items = List.of();
        int total = 0;
        for (int level = 0; level < 4; level++) {
            items = stripItems(level);
            total = 12;
            for (var item : items) total += item.width + 4;
            if (total <= screenWidth - 40) break;
        }
        int w = Math.min(screenWidth - 24, total);
        int x0 = (screenWidth - w) / 2;
        int y0 = top ? lastDockBox.bottom() + 8 : lastDockBox.y - 8 - h;
        Box bar = new Box(x0, y0, w, h);
        lastSelectorBox = bar;
        float fade = visibility * (float) (1.0 - peekAmount * .75);

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (visibility < 1f) pose.translate(0, (top ? -12f : 12f) * (1f - visibility));
            drawGlassSlab(bar, 14, true, fade, false, true, t, 1);
            tap(bar, () -> {}, () -> {});
            int x = bar.x + 6;
            int cy = bar.y + h / 2;
            for (var item : items) {
                Box pill = new Box(x, bar.y + 3, item.width, h - 6);
                switch (item.kind) {
                    case STRIP_DIVIDER -> fill(x + item.width / 2, bar.y + 7, 1, h - 14, alpha(INK, .12f));
                    case STRIP_CATEGORY -> drawCategoryPill(pill, item);
                    case STRIP_SMART -> {
                        boolean open = layout.panelOpen(item.key);
                        drawStripPill(pill, item, open, () -> toggleSmartColumn(item.key), () -> focusPanel(item.key));
                        dockHoverTip(pill, item.label.isEmpty() ? smartTitle(item.key) : item.label + " panel", smartHint(item.key));
                    }
                    case STRIP_POPOVER -> {
                        DockPopover kind = switch (item.key) {
                            case "themes" -> DockPopover.THEME;
                            case "keys" -> DockPopover.KEYBINDS;
                            default -> DockPopover.LAYOUT;
                        };
                        drawStripPill(pill, item, activePopover == kind, () -> togglePopover(kind, pill, null), () -> switchToDashboard(switch (item.key) {
                            case "themes" -> "Themes";
                            case "keys" -> "Keybinds";
                            default -> "Settings";
                        }));
                        dockHoverTip(pill, switch (item.key) { case "themes" -> "Themes"; case "keys" -> "Keybinds"; default -> "GUI Studio"; },
                            "Click for the quick panel · Right-click opens the full Dashboard page");
                    }
                    case STRIP_MODE -> drawModeToggle(pill);
                    case STRIP_QUICK -> {
                        Runnable action = switch (item.key) {
                            case "all" -> this::openAllPanels;
                            case "tidy" -> this::tidyPanels;
                            default -> this::clearPanels;
                        };
                        drawStripPill(pill, item, false, action, null);
                        dockHoverTip(pill, switch (item.key) { case "all" -> "Open all"; case "tidy" -> "Tidy"; default -> "Clear"; },
                            switch (item.key) {
                                case "all" -> "Opens every category panel, neatly arranged";
                                case "tidy" -> "Arranges the open panels cleanly under the bar";
                                default -> "Closes every panel for a clear view of the world";
                            });
                    }
                    default -> {}
                }
                x += item.width + 4;
            }
        } finally {
            pose.popMatrix();
        }
    }

    private List<StripItem> stripItems(int level) {
        List<StripItem> items = new ArrayList<>();
        boolean utilityLabels = level < 1, counters = level < 2, names = level < 3;
        for (String cat : catalog.categories()) {
            String label = names ? cat : "";
            int[] count = categoryCounts.get(cat);
            String counter = counters && count != null ? count[0] + "/" + count[1] : "";
            int width = 10 + 16 + (label.isEmpty() ? 0 : 5 + textWidth(label, 10, true)) + (counter.isEmpty() ? 0 : 6 + textWidth(counter, 8, true) + 8) + 8;
            items.add(new StripItem(cat, label, "", counter, STRIP_CATEGORY, width));
        }
        items.add(new StripItem("", "", "", "", STRIP_DIVIDER, 9));
        String[][] smart = {{DropdownLayout.SMART_FAVORITES, "Favorites", "★"}, {DropdownLayout.SMART_ACTIVE, "Active", "●"}, {DropdownLayout.SMART_LOADOUTS, "Loadouts", "◈"}};
        for (String[] entry : smart) items.add(stripPill(entry[0], utilityLabels ? entry[1] : "", entry[2], STRIP_SMART));
        items.add(new StripItem("", "", "", "", STRIP_DIVIDER, 9));
        String[][] popovers = {{"themes", "Themes", "◉"}, {"keys", "Keybinds", "⌨"}, {"studio", "Studio", "◫"}};
        for (String[] entry : popovers) items.add(stripPill(entry[0], utilityLabels ? entry[1] : "", entry[2], STRIP_POPOVER));
        items.add(new StripItem("", "", "", "", STRIP_DIVIDER, 9));
        items.add(new StripItem("mode", "", "", "", STRIP_MODE, textWidth("Single", 9, true) + textWidth("Multi", 9, true) + 26));
        for (String quick : List.of("All", "Tidy", "Clear")) items.add(stripPill(quick.toLowerCase(Locale.ROOT), quick, "", STRIP_QUICK));
        return items;
    }

    private StripItem stripPill(String key, String label, String glyph, int kind) {
        int width = 16 + (glyph.isEmpty() ? 0 : textWidth(glyph, 10, false)) + (label.isEmpty() ? 0 : (glyph.isEmpty() ? 0 : 5) + textWidth(label, 9, false));
        return new StripItem(key, label, glyph, "", kind, Math.max(24, width));
    }

    private void drawCategoryPill(Box pill, StripItem item) {
        String key = item.key;
        boolean open = layout.panelOpen(key);
        boolean hover = pill.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float) ease(buttonHover, "strip:h:" + key, hover ? 1 : 0, 20);
        // The open state springs in and out instead of snapping.
        float on = (float) ease(buttonHover, "strip:o:" + key, open ? 1 : 0, 16);
        int radius = pill.h / 2;
        if (on > .01f) {
            glow(pill, radius, accent, .20f * on);
            paint.fadingPanel(graphics, pill.x, pill.y, pill.w, pill.h, radius, alpha(accent, .22f), alpha(accent, .62f), Math.round(255 * on));
        }
        if (lift > .01f) paint.fadingPanel(graphics, pill.x, pill.y, pill.w, pill.h, radius, alpha(accent, .10f), alpha(accent, .38f), Math.round(255 * lift * (1 - on * .6f)));
        int x = pill.x + 8;
        int cy = pill.y + pill.h / 2;
        drawModuleIcon(categoryIcon(key), x, cy - 8, 16, open ? mix(accent, 0xFFFFFFFF, .2f) : mix(MUTED, INK, .25f + .5f * lift));
        x += 16;
        if (!item.label.isEmpty()) {
            x += 5;
            text(item.label, x, cy - 6, 10, open ? INK : mix(MUTED, INK, .45f + .55f * lift), open);
            x += textWidth(item.label, 10, open);
        }
        if (!item.count.isEmpty()) {
            x += 6;
            int cw = textWidth(item.count, 8, true) + 8;
            Box badge = new Box(x, cy - 6, cw, 12);
            plate(badge, 6, open ? alpha(accent, .30f) : alpha(INK, .06f), open ? alpha(accent, .30f) : alpha(INK, .06f), 0);
            text(item.count, badge.x + 4, badge.y + 2, 8, open ? INK : MUTED, true);
        }
        // Active glow dot under an open category.
        if (on > .05f) {
            int dotW = Math.round(10 * on);
            fill(pill.x + pill.w / 2 - dotW / 2, pill.bottom() - 2, dotW, 2, alpha(accent, on));
        }
        tap(pill, () -> selectCategoryPanel(key), () -> focusPanel(key));
        if (hover) {
            int[] count = categoryCounts.get(key);
            dockHoverTip(pill, key, (count == null ? "" : count[0] + " of " + count[1] + " enabled · ")
                + ("Single".equals(settings.preferences.dropdownSelectorMode) ? "Click to focus this panel" : "Click to open or close")
                + " · Right-click brings it to the front");
        }
    }

    private void drawStripPill(Box pill, StripItem item, boolean active, Runnable left, Runnable right) {
        boolean hover = pill.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float) ease(buttonHover, "strip:h:" + item.key, hover ? 1 : 0, 20);
        float on = (float) ease(buttonHover, "strip:o:" + item.key, active ? 1 : 0, 16);
        int radius = pill.h / 2;
        if (on > .01f) paint.fadingPanel(graphics, pill.x, pill.y, pill.w, pill.h, radius, alpha(accent, .20f), alpha(accent, .58f), Math.round(255 * on));
        if (lift > .01f) paint.fadingPanel(graphics, pill.x, pill.y, pill.w, pill.h, radius, alpha(accent, .10f), alpha(accent, .36f), Math.round(255 * lift * (1 - on * .6f)));
        int textColor = active ? INK : mix(MUTED, INK, .45f + .55f * lift);
        int contentW = (item.glyph.isEmpty() ? 0 : textWidth(item.glyph, 10, false)) + (item.label.isEmpty() ? 0 : (item.glyph.isEmpty() ? 0 : 5) + textWidth(item.label, 9, false));
        int x = pill.x + (pill.w - contentW) / 2;
        int cy = pill.y + pill.h / 2;
        if (!item.glyph.isEmpty()) {
            text(item.glyph, x, cy - 6, 10, active ? accent : textColor, false);
            x += textWidth(item.glyph, 10, false) + 5;
        }
        if (!item.label.isEmpty()) text(item.label, x, cy - 5, 9, textColor, active);
        tap(pill, left, right);
    }

    private void drawModeToggle(Box box) {
        boolean single = "Single".equals(settings.preferences.dropdownSelectorMode);
        plate(box, box.h / 2, alpha(INK, .05f), alpha(INK, .05f), alpha(INK, .10f));
        int half = box.w / 2;
        // Sliding selection pill (springs between Single and Multi).
        float slide = (float) ease(buttonHover, "strip:mode", single ? 0 : 1, 18);
        Box knob = new Box(box.x + 2 + Math.round((half - 2) * slide), box.y + 2, half - 2, box.h - 4);
        plate(knob, knob.h / 2, alpha(accent, .32f), alpha(accent, .32f), alpha(accent, .75f));
        int sw = textWidth("Single", 9, true), mw = textWidth("Multi", 9, true);
        text("Single", box.x + (half - sw) / 2 + 1, box.y + box.h / 2 - 5, 9, single ? INK : MUTED, single);
        text("Multi", box.x + half + (half - mw) / 2, box.y + box.h / 2 - 5, 9, single ? MUTED : INK, !single);
        tap(new Box(box.x, box.y, half, box.h), () -> setSelectorMode("Single"), null);
        tap(new Box(box.x + half, box.y, box.w - half, box.h), () -> setSelectorMode("Multi"), null);
        dockHoverTip(box, "Panel mode", "Single: one category at a time, perfectly centred · Multi: open any combination side by side");
    }

    private void setSelectorMode(String mode) {
        var prefs = settings.preferences;
        if (mode.equals(prefs.dropdownSelectorMode)) return;
        prefs.dropdownSelectorMode = mode;
        if ("Single".equals(mode)) {
            // Keep only the front-most open category (pinned panels stay).
            String keep = null;
            var cols = layout.columns();
            for (int i = cols.size() - 1; i >= 0 && keep == null; i--) {
                var col = cols.get(i);
                if (!col.smart && col.closingAt == 0) keep = col.key;
            }
            if (keep == null && !catalog.categories().isEmpty()) keep = catalog.categories().getFirst();
            for (String cat : catalog.categories()) {
                if (!cat.equals(keep) && !layout.persisted(cat).locked) layout.setPanelOpen(cat, false);
            }
            if (keep != null) layout.setPanelOpen(keep, true);
        }
        settings.save();
        KothUiSounds.category();
    }

    /** Category pill click: Single focuses that panel (closing the others), Multi opens or closes it. */
    private void selectCategoryPanel(String key) {
        var prefs = settings.preferences;
        boolean open = layout.panelOpen(key);
        if ("Single".equals(prefs.dropdownSelectorMode)) {
            for (String cat : catalog.categories()) {
                if (!cat.equals(key) && !layout.persisted(cat).locked) layout.setPanelOpen(cat, false);
            }
            layout.setPanelOpen(key, true);
            focusPanel(key);
        } else {
            layout.setPanelOpen(key, !open);
            if (!open) focusPanel(key);
        }
        settings.save();
        if (open && !"Single".equals(prefs.dropdownSelectorMode)) KothUiSounds.panelClose();
        else KothUiSounds.panelOpen();
    }

    /** Opens a panel if needed, unfolds it and brings it to the front. */
    private void focusPanel(String key) {
        layout.setPanelOpen(key, true);
        var col = layout.column(key);
        if (col == null) return;
        layout.persisted(key).collapsed = false;
        layout.bringToFront(col);
        if (col.lastSnapFlash == 0 || frameTime - col.lastSnapFlash > 300_000_000L) col.lastSnapFlash = frameTime;
    }

    private void openAllPanels() {
        var prefs = settings.preferences;
        if ("Single".equals(prefs.dropdownSelectorMode)) prefs.dropdownSelectorMode = "Multi";
        for (String cat : catalog.categories()) layout.setPanelOpen(cat, true);
        tidyPanels();
    }

    private void tidyPanels() {
        var prefs = settings.preferences;
        String preset = "Custom".equals(prefs.dropdownLayout) ? "Grid" : prefs.dropdownLayout;
        int colW = Math.clamp(prefs.dropdownColumnWidth, 200, 320);
        int maxH = Math.clamp(prefs.dropdownMaxHeight, 240, 960);
        layout.syncColumns();
        layout.applyLayout(preset, screenWidth, screenHeight, colW, maxH, false, false);
        settings.save();
        KothUiSounds.whoosh();
    }

    private void clearPanels() {
        for (String cat : catalog.categories()) if (!layout.persisted(cat).locked) layout.setPanelOpen(cat, false);
        for (String smart : List.of(DropdownLayout.SMART_FAVORITES, DropdownLayout.SMART_ACTIVE, DropdownLayout.SMART_LOADOUTS)) layout.setPanelOpen(smart, false);
        settings.save();
        KothUiSounds.panelClose();
    }

    private static String smartTitle(String key) {
        return switch (key) {
            case DropdownLayout.SMART_FAVORITES -> "Favorites panel";
            case DropdownLayout.SMART_ACTIVE -> "Active panel";
            default -> "Loadouts panel";
        };
    }

    private static String smartHint(String key) {
        return switch (key) {
            case DropdownLayout.SMART_FAVORITES -> "Every starred module in one panel";
            case DropdownLayout.SMART_ACTIVE -> "Only the modules that are on right now";
            default -> "Configs, PvP modes and one-click risk sweeps";
        };
    }

    private void drawThemeOrb(Box box) {
        boolean active = activePopover == DockPopover.THEME;
        boolean hover = box.has(mouseX, mouseY);
        float lift = (float) ease(buttonHover, "dock.themeorb", hover || active ? 1 : 0, 20);
        plate(box, 9, active ? alpha(accent, .28f) : 0x14FFFFFF, 0x0CFFFFFF,
            active ? alpha(accent, .85f) : hover ? alpha(accent, .6f) : 0x20FFFFFF);
        int cx = box.x + box.w / 2, cy = box.y + box.h / 2;
        if (lift > .05f) paint.softGlow(graphics, cx, cy, 22, accent, Math.round(130 * lift));
        plate(new Box(cx - 6, cy - 6, 12, 12), 6, mix(accent, 0xFFFFFFFF, .25f), accent, 0x70FFFFFF);
        tap(box, () -> togglePopover(DockPopover.THEME, box, null), this::cycleNextTheme);
    }

    private void drawDockPill(Box box, String label, boolean active, int tint, Runnable left, Runnable right) {
        boolean hover = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float) ease(buttonHover, "dock:" + box.x + ":" + label, hover ? 1 : 0, 20);
        int radius = Math.min(12, box.h / 2);
        if (active) {
            glow(box, radius, tint, .30f + .14f * lift);
            plate(box, radius, alpha(tint, .34f + .08f * lift), alpha(tint, .18f), alpha(tint, .88f));
        } else {
            plate(box, radius, 0x14FFFFFF, 0x0CFFFFFF, 0x22FFFFFF);
            if (lift > .01f) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, radius, alpha(tint, .18f), alpha(tint, .70f), Math.round(255 * lift));
        }
        String shown = fit(label, box.w - 10, 10, active);
        int textColor = active ? INK : mix(mix(MUTED, INK, .72f), INK, lift);
        text(shown, box.x + (box.w - textWidth(shown, 10, active)) / 2, box.y + (box.h - 11) / 2, 10, textColor, active);
        tap(box, left, right);
    }

    private void drawDockIconPill(Box box, String glyph, boolean active, int tint, Runnable left, Runnable right) {
        boolean hover = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float) ease(buttonHover, "dico:" + box.x + ":" + glyph, hover ? 1 : 0, 20);
        int radius = 9;
        if (active) {
            glow(box, radius, tint, .32f);
            plate(box, radius, alpha(tint, .32f), alpha(tint, .16f), alpha(tint, .88f));
        } else {
            plate(box, radius, 0x14FFFFFF, 0x0CFFFFFF, 0x22FFFFFF);
            if (lift > .01f) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, radius, alpha(tint, .18f), alpha(tint, .65f), Math.round(255 * lift));
        }
        int col = active ? INK : mix(MUTED, INK, .55f + .45f * lift);
        int sz = glyph.length() > 1 ? 9 : 11;
        int hoverLiftY = settings.preferences.motion ? -Math.round(1.5f * lift) : 0;
        text(glyph, box.x + (box.w - textWidth(glyph, sz, active)) / 2, box.y + (box.h - sz - 1) / 2 + hoverLiftY, sz, col, active);
        tap(box, left, right);
    }

    // -------------------------------------------------------------------------
    // Full-Height Category & Smart Column Rendering
    // -------------------------------------------------------------------------

    private void drawColumn(DropdownLayout.Column col, int colW, int maxBodyH, float visibility,
                            float ghostAmount, double dt, double t) {
        var prefs = settings.preferences;
        var colState = layout.persisted(col.key);
        boolean isLoadouts = DropdownLayout.SMART_LOADOUTS.equals(col.key);
        boolean filtering = !search.isBlank();

        List<DropdownLayout.ModuleMatch> matches = isLoadouts ? List.of()
            : layout.modulesFor(col, search, pvp, this::inPvpMode, this::conflictNote);

        // X-Ray search auto-reveals collapsed columns containing matches
        boolean searchAutoReveal = filtering && !matches.isEmpty() && colState.collapsed;
        double effectiveOpen = searchAutoReveal ? 1.0 : col.openProgress;

        int rowH = prefs.dropdownCompact ? 26 : 33;
        int contentH;
        if (isLoadouts) {
            contentH = measureLoadoutsBody();
        } else if (matches.isEmpty()) {
            contentH = 40;
        } else {
            contentH = 6;
            for (var row : bodyRows(col, matches)) {
                if (row.match() == null) {
                    contentH += SUBHEAD_H + 2;
                    continue;
                }
                var m = row.match();
                contentH += rowH + 2;
                double exp = rowExpansion(col.key, m.entry().name());
                if (exp > .005) {
                    int fullDrawer = measureInlineDrawer(m.entry(), colW - 14);
                    contentH += (int) Math.round(fullDrawer * exp) + 2;
                }
            }
            contentH += 6;
        }
        // Slide-In settings: the module's settings slide over the list; the body grows or shrinks to fit them.
        boolean slidHere = slideIn() && slidModule.containsKey(col.key);
        double slideP = ease(slideAnim, col.key, slidHere ? 1.0 : 0.0, 16.0);
        String slideName = slidHere ? slidModule.get(col.key) : slidLeaving.get(col.key);
        if (!slidHere && slideP < .004) {
            slidLeaving.remove(col.key);
            slideName = null;
        }
        KothCatalog.Entry slideEntry = slideName == null || isLoadouts ? null : moduleEntry(slideName);
        if (slideEntry != null) {
            int slideH = SLIDE_HEAD_H + measureInlineDrawer(slideEntry, colW - 14) + 10;
            contentH = (int) Math.round(contentH + (slideH - contentH) * slideP);
        }
        col.lastBodyHeight = contentH;

        int footerH = effectiveOpen > .85 ? 20 : 0;
        int targetVisibleBody = Math.min(Math.max(40, maxBodyH - footerH), contentH);
        int animatedBodyH = (int) Math.round(targetVisibleBody * effectiveOpen);
        int totalH = DropdownLayout.HEADER_HEIGHT + animatedBodyH + footerH;
        col.lastRenderedHeight = totalH;

        // Staggered cascade entrance (28ms per column left-to-right!)
        double openElapsedMs = (frameTime - opened) / 1_000_000.0;
        double staggerT = prefs.motion ? Math.clamp((openElapsedMs - col.entranceIndex * 28.0) / 320.0, 0, 1) : 1.0;
        double colAppear = staggerT < 1.0 ? easeOutBack(staggerT) : 1.0;
        float colFade = (float) Math.min(1.0, staggerT * 1.55) * visibility;
        // Opened or closed from the category bar: ease-out-quint pop (scale .96 -> 1, up 6 px, fade)
        double popIn = DropdownLayout.popIn(col, frameTime), popOut = DropdownLayout.popOut(col, frameTime);
        double popEase = prefs.motion ? 1 - Math.pow(1 - popIn, 5) : 1;
        double outEase = prefs.motion ? popOut * popOut : (col.closingAt != 0 ? 0 : 1);
        colFade *= (float) (popEase * outEase);
        if (colFade <= .01f) return;

        int colX = (int) Math.round(col.x);
        int colY = (int) Math.round(col.y);
        Box colBox = new Box(colX, colY, colW, totalH);

        if (selectedModule != null && isRowExpanded(col.key, selectedModule)) {
            showcaseAnchorCol = colBox;
        }

        boolean heightAnimating = Math.abs(effectiveOpen - (colState.collapsed && !searchAutoReveal ? 0.0 : 1.0)) > .01
            || matches.stream().anyMatch(m -> {
                double e = expandProgress.getOrDefault("exp:" + rowKey(col.key, m.entry().name()), 0.0);
                return e > .01 && e < .99;
            })
            || slideEntry != null && slideP > .01 && slideP < .99;

        graphics.createNewRootLayer();
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (staggerT < 1.0) {
                float cx = colX + colW / 2f, cy = colY + DropdownLayout.HEADER_HEIGHT / 2f;
                float sc = (float) (.95 + .05 * colAppear);
                pose.translate(0, (float) (-20.0 * (1.0 - colAppear)));
                pose.translate(cx, cy);
                pose.scale(sc, sc);
                pose.translate(-cx, -cy);
            }
            if (popEase < 1 || outEase < 1) {
                float cx = colX + colW / 2f, cy = colY;
                float sc = (float) ((.96 + .04 * popEase) * (.96 + .04 * outEase));
                pose.translate(0, (float) (-6.0 * (1 - popEase) - 6.0 * (1 - outEase)));
                pose.translate(cx, cy);
                pose.scale(sc, sc);
                pose.translate(-cx, -cy);
            }
            if (Math.abs(col.tiltDeg) > .02f) {
                float pivotX = colX + colW / 2f;
                float pivotY = colY + DropdownLayout.HEADER_HEIGHT / 2f;
                pose.translate(pivotX, pivotY);
                pose.rotate((float) Math.toRadians(col.tiltDeg));
                pose.translate(-pivotX, -pivotY);
            }

            // Ghost/Peek mode: ultra-minimal outline so live 3D game world shines through
            if (ghostAmount > .5f) {
                float rem = Math.max(.14f, 1f - ghostAmount * .84f);
                paint.fadingPanel(graphics, colBox.x, colBox.y, colBox.w, colBox.h, 14, 0x480E0F16, alpha(accent, .52f), Math.round(255 * rem));
                text(fit(col.title, colW - 24, 12, true), colBox.x + 12, colBox.y + 13, 12, alpha(INK, rem * 1.4f), true);
                return;
            }

            // Dragged column: a GPU-scaled glow (no new full-size texture per drag, which made tall columns stutter).
            if (col == draggingCol) paint.softGlow(graphics, colBox.x + colBox.w / 2, colBox.y + colBox.h / 2,
                Math.max(colBox.w, colBox.h) + 80, accent, 70);

            // Rich Liquid Glass / Obsidian slab with flowing screen-space waves
            int colRadius = Math.clamp(prefs.panelCornerRadius, 8, 22);
            drawGlassSlab(colBox, colRadius, !heightAnimating, colFade * (1f - ghostAmount * .55f), false, false, t, col.entranceIndex);

            // Occlude clicks behind this column & bring to front on click
            tap(colBox, () -> layout.bringToFront(col), () -> layout.bringToFront(col));

            // Header bar with top accent aura & rotating chevron
            Box header = new Box(colX, colY, colW, DropdownLayout.HEADER_HEIGHT);
            drawColumnHeader(col, header, matches, colState, t);

            // Body viewport
            if (animatedBodyH > 2) {
                gradientLine(colX + 10, colY + DropdownLayout.HEADER_HEIGHT, colW - 20, alpha(accent, .28f));
                Box viewport = new Box(colX + 4, colY + DropdownLayout.HEADER_HEIGHT + 2, colW - 8, Math.max(0, animatedBodyH - 4));
                int maxScroll = Math.max(0, contentH - viewport.h);
                col.scrollTarget = Math.clamp(col.scrollTarget, 0, maxScroll);
                if (maxScroll > 0 && effectiveOpen > .95) {
                    scrollers.add(new Scroll(viewport, delta -> {
                        int prev = col.scrollTarget;
                        col.scrollTarget = Math.clamp(col.scrollTarget + delta, 0, maxScroll);
                        if (col.scrollTarget == prev && delta != 0) col.scrollBump = delta < 0 ? -1.0 : 1.0;
                    }));
                }
                if (Math.abs(col.scrollBump) > .01) col.scrollBump *= Math.exp(-10.0 * dt);
                else col.scrollBump = 0;
                int scrollOffset = col.scrollMotion.offset(col.scrollTarget, maxScroll, frameTime, prefs.motion);

                Box outer = hitClip;
                clip(viewport);
                if (isLoadouts) {
                    drawLoadoutsBody(col, viewport, scrollOffset, maxScroll > 0);
                } else if (slideEntry != null) {
                    drawSlideBody(col, slideEntry, matches, viewport, scrollOffset, rowH, maxScroll > 0, dt, openElapsedMs, slideP);
                } else {
                    drawColumnModules(col, matches, viewport, scrollOffset, rowH, maxScroll > 0, dt, openElapsedMs);
                }

                // Soft top/bottom scroll edge fades + elastic scroll-edge bounce glow
                if (maxScroll > 0 && effectiveOpen > .9) {
                    int fadeH = Math.min(24, viewport.h / 5);
                    if (scrollOffset > 4) gradient(viewport.x, viewport.y, viewport.w, fadeH, 0xCC0D0E14, 0x000D0E14);
                    if (scrollOffset < maxScroll - 4) gradient(viewport.x, viewport.bottom() - fadeH, viewport.w, fadeH, 0x000D0E14, 0xD80D0E14);
                    if (col.scrollBump < -.05) {
                        gradient(viewport.x, viewport.y, viewport.w, 12, alpha(accent, (float) (-col.scrollBump * .26)), alpha(accent, 0f));
                    } else if (col.scrollBump > .05) {
                        gradient(viewport.x, viewport.bottom() - 12, viewport.w, 12, alpha(accent, 0f), alpha(accent, (float) (col.scrollBump * .26)));
                    }
                }
                unclip();
                hitClip = outer;

                if (maxScroll > 0 && effectiveOpen > .8) {
                    scrollBar(viewport, scrollOffset, maxScroll, contentH);
                }

                // Sleek Column Micro-Footer: Sort cycle · More count / Collapse inner · Live Width Resize Grip!
                if (footerH > 0) {
                    Box footer = new Box(colX + 4, colBox.bottom() - footerH, colW - 8, footerH);
                    fill(footer.x + 6, footer.y, footer.w - 12, 1, 0x12FFFFFF);
                    int fy = footer.y + 5;
                    if (!isLoadouts) {
                        String sortMode = colState.sort == null ? "Default" : colState.sort;
                        String sortLbl = "Sort: " + sortMode;
                        int sw = textWidth(sortLbl, 8, false) + 6;
                        Box sortBox = new Box(footer.x + 6, footer.y + 2, sw, 16);
                        boolean overSort = (col == topColumnUnderMouse) && sortBox.has(mouseX, mouseY);
                        text(sortLbl, sortBox.x, fy, 8, overSort ? INK : alpha(MUTED, .82f), overSort);
                        tap(sortBox, () -> {
                            int idx = DropdownLayout.SORT_MODES.indexOf(sortMode);
                            colState.sort = DropdownLayout.SORT_MODES.get((idx + 1) % DropdownLayout.SORT_MODES.size());
                            settings.save();
                            KothUiSounds.category();
                        }, null);
                    }
                    boolean hasExpanded = expandedRows.stream().anyMatch(k -> k.startsWith(col.key + "::"));
                    int hiddenBelow = maxScroll > scrollOffset + 4 ? Math.max(1, (maxScroll - scrollOffset + rowH - 1) / (rowH + 2)) : 0;
                    if (hasExpanded) {
                        String colLbl = "Fold ⌃";
                        int cw = textWidth(colLbl, 8, true);
                        Box foldBox = new Box(footer.right() - 22 - cw, footer.y + 2, cw + 6, 16);
                        boolean overF = (col == topColumnUnderMouse) && foldBox.has(mouseX, mouseY);
                        text(colLbl, foldBox.x + 2, fy, 8, overF ? INK : mix(accent, INK, .35f), true);
                        tap(foldBox, () -> {
                            expandedRows.removeIf(k -> k.startsWith(col.key + "::"));
                            KothUiSounds.panelClose();
                        }, null);
                    } else if (hiddenBelow > 0) {
                        String more = "⌄ " + hiddenBelow + " more";
                        right(more, footer.right() - 20, fy, 8, mix(accent, MUTED, .55f));
                    }
                    // Bottom-right live column-width resize handle
                    Box grip = new Box(footer.right() - 16, footer.y + 2, 16, 16);
                    boolean overGrip = (col == topColumnUnderMouse) && grip.has(mouseX, mouseY);
                    if (overGrip || resizingColWidth) graphics.setCursor(StandardCursors.RESIZE_EW);
                    text("↘", grip.x + 4, fy - 1, 9, overGrip || resizingColWidth ? accent : alpha(MUTED, .55f), false);
                    tap(grip, () -> {
                        resizingColWidth = true;
                        resizeStartX = mouseX;
                        resizeStartWidth = settings.preferences.dropdownColumnWidth;
                    }, () -> {
                        settings.preferences.dropdownFillHeight = !settings.preferences.dropdownFillHeight;
                        settings.save();
                        KothUiSounds.click();
                    });
                }
            }

            // Subtle moody dark-purple glass rim + traveling wave border glint over settled slab (no harsh white glare!)
            float glowStrength = Math.clamp(prefs.borderGlow / 100f, 0f, 1f);
            int liveA = KothPanelWaves.liveAccent(prefs, accent, t);
            int secLive = KothPanelWaves.secondaryColor(prefs, liveA, t);
            if (!heightAnimating && prefs.translucent) {
                paint.glassRim(graphics, colBox.x, colBox.y, colBox.w, colBox.h, colRadius, 0x6C9D7CFF,
                    Math.round((68 + 62 * glowStrength) * colFade));
                int aRim = col == draggingCol ? 225 : Math.round((36 + 115 * glowStrength) * colFade);
                if (aRim > 3) paint.glassRim(graphics, colBox.x, colBox.y, colBox.w, colBox.h, colRadius, accent | 0xFF000000, aRim);
                KothPanelWaves.drawEdgeWaveGlint(graphics, prefs, colBox.x, colBox.y, colBox.w, colBox.h, colRadius,
                    liveA, secLive, t, colFade * (1f - ghostAmount * .55f), screenWidth);
            } else if (!heightAnimating) {
                plate(colBox, colRadius, 0, 0, alpha(accent, .22f + .26f * glowStrength));
                edgeLight(colBox, colRadius, 1.2f);
                KothPanelWaves.drawEdgeWaveGlint(graphics, prefs, colBox.x, colBox.y, colBox.w, colBox.h, colRadius,
                    liveA, secLive, t, colFade * (1f - ghostAmount * .55f), screenWidth);
            }
            if (!heightAnimating && ghostAmount < .3f && col == topColumnUnderMouse) edgeReveal(colBox, colRadius, colFade);
        } finally {
            pose.popMatrix();
        }
    }

    private void drawColumnHeader(DropdownLayout.Column col, Box header,
                                  List<DropdownLayout.ModuleMatch> matches, KothSettings.DropdownColumnState colState, double t) {
        var prefs = settings.preferences;
        boolean isTopCol = col == topColumnUnderMouse;
        boolean hover = isTopCol && header.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY))
            && activePopover == DockPopover.NONE && popup == null && radial == null && !quickSwitch && colorPicker == null;
        if (hover && !colState.locked && draggingCol == null) {
            graphics.setCursor(StandardCursors.RESIZE_ALL);
        }

        // Subtle luminous accent wash inside column header + flowing accent top shimmer wave
        graphics.enableScissor(header.x + 1, header.y + 1, header.right() - 1, header.bottom());
        try {
            gradient(header.x + 1, header.y + 1, header.w - 2, header.h - 1, alpha(accent, hover ? .18f : .12f), alpha(accent, .01f));
            if (prefs.dropdownAccentWave && prefs.motion && !dev.koth.ui.KothFpsGuard.throttled()) {
                double phase = (t * 0.9 - col.entranceIndex * 0.25);
                int waveX = header.x + (int) Math.round(header.w * (.5 + .45 * Math.sin(phase)));
                paint.softGlow(graphics, waveX, header.y + 2, 110, accent, 85);
            }
        } finally {
            graphics.disableScissor();
        }

        int activeInCol = 0;
        for (var m : matches) if (enabled(m.entry().name())) activeInCol++;
        if (col.lastActiveCount >= 0 && activeInCol != col.lastActiveCount) {
            col.activeCountPopAt = frameTime;
        }
        col.lastActiveCount = activeInCol;

        // Live micro active-ratio progress bar along the bottom edge of the header!
        if (!matches.isEmpty() && activeInCol > 0) {
            int barFull = header.w - 20;
            int barFill = Math.max(6, Math.round(barFull * (activeInCol / (float) matches.size())));
            fill(header.x + 10, header.bottom() - 1, barFill, 2, alpha(accent, .78f));
        }

        int x = header.x + 12;
        int cy = header.y + header.h / 2;

        // Category / Smart Column icon (unified in theme accent!)
        if (col.smart) {
            String glyph = switch (col.key) {
                case DropdownLayout.SMART_FAVORITES -> "★";
                case DropdownLayout.SMART_ACTIVE -> "●";
                default -> "◈";
            };
            paint.softGlow(graphics, x + 6, cy, 22, accent, 95);
            text(glyph, x + 1, cy - 7, 13, mix(accent, INK, .2f), true);
        } else {
            paint.softGlow(graphics, x + 7, cy, 22, accent, 65);
            drawModuleIcon(categoryIcon(col.key), x, cy - 8, 16);
        }
        x += 22;

        // Smoothly rotating header collapse chevron (0° open -> -90° collapsed!)
        Box chevBox = new Box(header.right() - 24, header.y + 9, 18, 22);
        boolean overChev = isTopCol && chevBox.has(mouseX, mouseY);
        float chevRot = (float) ease(chevronAnim, "hdr:" + col.key, colState.collapsed ? -Math.PI / 2.0 : 0.0, 20.0);
        drawRotatedGlyph("⌄", chevBox.x + 9, cy, chevRot, 13, overChev ? INK : MUTED);

        Box menuBox = new Box(chevBox.x - 20, header.y + 9, 18, 22);
        boolean overMenu = isTopCol && menuBox.has(mouseX, mouseY);
        if (overMenu || (activePopover == DockPopover.COLUMN_MENU && col.key.equals(popoverColumnKey))) {
            plate(menuBox, 5, 0x1EFFFFFF, 0x10FFFFFF, alpha(accent, .5f));
        }
        text("≡", menuBox.x + 4, menuBox.y + 4, 11, overMenu ? INK : MUTED, true);

        int countRight = menuBox.x - 5;
        if (!DropdownLayout.SMART_LOADOUTS.equals(col.key)) {
            String badge = activeInCol + "/" + matches.size();
            int bw = textWidth(badge, 9, true) + 10;
            Box countPill = new Box(countRight - bw, cy - 8, bw, 16);
            boolean lit = activeInCol > 0;
            float popT = prefs.motion && col.activeCountPopAt != 0
                ? (float) Math.clamp((frameTime - col.activeCountPopAt) / 280_000_000.0, 0, 1) : 1f;
            float popBump = popT < 1f ? (float) Math.sin(Math.PI * popT) * .18f : 0f;
            var p = graphics.getMatrices();
            p.pushMatrix();
            try {
                if (popBump > .005f) {
                    float pcx = countPill.x + countPill.w / 2f, pcy = countPill.y + countPill.h / 2f;
                    p.translate(pcx, pcy);
                    p.scale(1f + popBump, 1f + popBump);
                    p.translate(-pcx, -pcy);
                    glow(countPill, 8, accent, .55f * (1f - popT));
                }
                plate(countPill, 8, lit ? alpha(accent, .26f) : 0x12FFFFFF, 0x08FFFFFF, lit ? alpha(accent, .68f) : 0x1CFFFFFF);
                text(badge, countPill.x + 5, countPill.y + 3, 9, lit ? INK : MUTED, true);
            } finally {
                p.popMatrix();
            }
            countRight = countPill.x - 6;
        }

        String title = (colState.locked ? "▣ " : "") + col.title;
        text(fit(title, Math.max(30, countRight - x), 13, true), x, cy - 7, 13, INK, true);

        tap(new Box(header.x, header.y, menuBox.x - header.x, header.h), () -> {
            layout.bringToFront(col);
            if (colState.locked) {
                toggleColumnCollapse(col);
                return;
            }
            draggingCol = col;
            colDragOffsetX = mouseX - col.targetX;
            colDragOffsetY = mouseY - col.targetY;
            colDragStartX = col.targetX;
            colDragStartY = col.targetY;
            colDraggedMoved = false;
            snapGuides = List.of();
        }, () -> {
            layout.bringToFront(col);
            toggleColumnCollapse(col);
        });

        tap(menuBox, () -> {
            layout.bringToFront(col);
            togglePopover(DockPopover.COLUMN_MENU, menuBox, col.key);
        }, null);

        tap(chevBox, () -> {
            layout.bringToFront(col);
            toggleColumnCollapse(col);
        }, null);
    }

    private void drawColumnModules(DropdownLayout.Column col, List<DropdownLayout.ModuleMatch> matches,
                                   Box viewport, int scrollOffset, int rowH, boolean hasScroll, double dt, double openElapsedMs) {
        if (matches.isEmpty()) {
            String msg = switch (col.key) {
                case DropdownLayout.SMART_FAVORITES -> "Star modules (☆) to pin here";
                case DropdownLayout.SMART_ACTIVE -> "No active modules yet";
                default -> !search.isBlank() ? "No matches in " + col.title : "No modules in this filter";
            };
            text(fit(msg, viewport.w - 14, 10, false), viewport.x + 8, viewport.y + 12, 10, MUTED, false);
            return;
        }

        int rowW = viewport.w - (hasScroll ? 8 : 2);
        int y = viewport.y + 4 - scrollOffset;
        boolean isTopCol = col == topColumnUnderMouse;
        boolean motion = settings.preferences.motion;

        // First pass: detect hovered row Y so our Liquid Sliding Hover Pill glides behind rows!
        var rows = bodyRows(col, matches);
        double hoveredRowY = Double.NaN;
        int scanY = y;
        for (var scanRow : rows) {
            if (scanRow.match() == null) {
                scanY += SUBHEAD_H + 2;
                continue;
            }
            var match = scanRow.match();
            if (isTopCol && scanY + rowH > viewport.y && scanY < viewport.bottom()
                    && mouseX >= viewport.x + 1 && mouseX < viewport.x + 1 + rowW
                    && mouseY >= scanY && mouseY < scanY + rowH) {
                hoveredRowY = scanY;
                break;
            }
            scanY += rowH + 2;
            double exp = rowExpansion(col.key, match.entry().name());
            if (exp > .005) scanY += (int) Math.round(measureInlineDrawer(match.entry(), rowW) * exp) + 2;
        }

        // Update liquid gliding hover pill (VisionOS / Koth style mercury glide!)
        boolean hasHoverTarget = !Double.isNaN(hoveredRowY);
        double targetAlpha = hasHoverTarget ? 1.0 : 0.0;
        col.hoverPillAlpha += (targetAlpha - col.hoverPillAlpha) * (motion ? -Math.expm1(-18.0 * dt) : 1.0);
        if (hasHoverTarget) {
            if (Double.isNaN(col.hoverPillY) || !motion) col.hoverPillY = hoveredRowY;
            else col.hoverPillY += (hoveredRowY - col.hoverPillY) * -Math.expm1(-22.0 * dt);
        }
        if (col.hoverPillAlpha > .02 && !Double.isNaN(col.hoverPillY)) {
            double lag = hasHoverTarget ? Math.min(14.0, Math.abs(hoveredRowY - col.hoverPillY) * 0.22) : 0.0;
            int py = (int) Math.round(col.hoverPillY - lag * 0.35);
            int ph = (int) Math.round(rowH + lag * 0.7);
            paint.fadingPanel(graphics, viewport.x + 1, py, rowW, ph, 9,
                0x1AFFFFFF, alpha(accent, .42f), Math.round(255 * (float) col.hoverPillAlpha));
        }

        // Second pass: draw rows with waterfall entrance, keyboard search focus & inline drawers
        int visibleIdx = 0;
        for (var row : rows) {
            if (row.match() == null) {
                if (y + SUBHEAD_H > viewport.y && y < viewport.bottom()) {
                    drawSubgroupHeading(col, row, new Box(viewport.x + 1, y, rowW, SUBHEAD_H));
                }
                y += SUBHEAD_H + 2;
                continue;
            }
            var match = row.match();
            var item = match.entry();
            String name = item.name();
            boolean kbdFocused = false;
            if (!search.isBlank()) {
                if (topSearchMatch == null) {
                    topSearchMatch = item;
                    topSearchColKey = col.key;
                }
                int myIdx = searchMatches.size();
                searchMatches.add(Map.entry(col.key, item));
                searchTotalMatches = searchMatches.size();
                kbdFocused = myIdx == searchFocusIdx;
            }

            double exp = rowExpansion(col.key, name);
            int fullDrawer = exp > .005 ? measureInlineDrawer(item, rowW) : 0;
            int visDrawer = (int) Math.round(fullDrawer * exp);

            if (y + rowH > viewport.y && y < viewport.bottom()) {
                double wfDelay = col.entranceIndex * 24.0 + Math.min(visibleIdx, 22) * 12.0;
                double wf = motion ? Math.clamp((openElapsedMs - wfDelay) / 260.0, 0, 1) : 1.0;
                double wfEase = 1.0 - Math.pow(1.0 - wf, 3);
                int dy = (int) Math.round(9.0 * (1.0 - wfEase));
                // Tactile micro-press bounce on click!
                float squish = 1f;
                if (motion && (col.key + "::" + name).equals(bounceRowKey)) {
                    double bt = (frameTime - bounceRowAt) / 160_000_000.0;
                    if (bt < 1.0) squish = 1f - 0.022f * (float) Math.sin(Math.PI * bt);
                }
                var pose = graphics.getMatrices();
                pose.pushMatrix();
                try {
                    if (dy != 0) pose.translate(0, dy);
                    if (squish < .999f) {
                        float rcx = viewport.x + 1 + rowW / 2f, rcy = y + rowH / 2f;
                        pose.translate(rcx, rcy);
                        pose.scale(squish, squish);
                        pose.translate(-rcx, -rcy);
                    }
                    drawDropdownModuleRow(col.key, match, new Box(viewport.x + 1, y, rowW, rowH), exp > .05, (float) wfEase, kbdFocused);
                } finally {
                    pose.popMatrix();
                }
                visibleIdx++;
            }
            y += rowH + 2;

            if (visDrawer > 2) {
                Box drawerSlot = new Box(viewport.x + 1, y, rowW, visDrawer);
                if (drawerSlot.bottom() > viewport.y && drawerSlot.y < viewport.bottom()) {
                    Box prevClip = hitClip;
                    Box drawerClip = intersection(drawerSlot, viewport);
                    clip(drawerClip);
                    drawInlineDrawer(col.key, item, new Box(viewport.x + 1, y, rowW, fullDrawer), match.matchedSetting());
                    unclip();
                    hitClip = prevClip;
                }
                y += visDrawer + 2;
            }
        }
    }

    private void drawDropdownModuleRow(String colKey, DropdownLayout.ModuleMatch match, Box box, boolean expanded, float rowAlpha, boolean kbdFocused) {
        var item = match.entry();
        String name = item.name();
        boolean live = KothRuntimeModules.implemented(name);
        boolean active = live && enabled(name);
        boolean selectedMulti = multiSelected.contains(name);
        boolean motion = settings.preferences.motion;
        boolean isTopCol = topColumnUnderMouse != null && colKey.equals(topColumnUnderMouse.key);
        boolean hover = isTopCol && box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY))
            && activePopover == DockPopover.NONE && popup == null && radial == null && !quickSwitch && colorPicker == null && !commandBarOpen;
        if (hover) frameHoveredModule = name;

        float lift = (float) ease(rowHover, "ddrow:" + colKey + ":" + name, hover ? 1.0 : 0.0, 22.0);
        float onBlend = (float) ease(enableBlend, "en:" + name, active ? 1.0 : 0.0, 18.0);
        boolean overRisk = !match.passesRisk();

        // Inactive rows are bare; on, expanded, keyboard-focused and multi-selected rows get a tinted panel.
        if (selectedMulti) {
            paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 9, alpha(accent, .22f), alpha(accent, .92f), Math.round(255 * rowAlpha));
        } else if (kbdFocused && !search.isBlank()) {
            paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 9, alpha(accent, .18f), alpha(accent, .90f), Math.round(255 * rowAlpha));
        } else if (expanded) {
            paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 9, alpha(accent, .20f), alpha(accent, .78f), Math.round(255 * rowAlpha));
        } else if (onBlend > .02f) {
            paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 9,
                alpha(accent, .17f), alpha(accent, .56f), Math.round(255 * onBlend * rowAlpha));
        }

        // Click acknowledgement: a short, soft wash from where you clicked, gone in 240 ms.
        var ripple = effects.rippleFor(colKey + "::" + name);
        if (motion && ripple != null) {
            double p = Math.clamp((frameTime - ripple.started) / 240_000_000.0, 0, 1);
            if (p < 1.0) {
                double grow = 1.0 - Math.pow(1.0 - p, 3);
                graphics.enableScissor(box.x + 1, box.y + 1, box.right() - 1, box.bottom() - 1);
                try {
                    paint.softGlow(graphics, ripple.originX, ripple.originY,
                        (int) Math.round(18 + box.w * 1.2 * grow),
                        accent, Math.round(255 * (float) ((ripple.enabling ? .16 : .08) * (1.0 - p))));
                } finally {
                    graphics.disableScissor();
                }
            }
        }

        int cy = box.y + box.h / 2;
        int lx = box.x + 10 + Math.round(2f * lift);

        // Multi-select checkbox badge (only shown when multi-selected)
        if (selectedMulti) {
            plate(new Box(lx, cy - 6, 12, 12), 4, accent, accent, 0);
            text("✓", lx + 2, cy - 6, 9, luminance(accent) > .6f ? 0xFF0B0B10 : 0xFFFFFFFF, true);
            lx += 16;
        }

        // Pinned marker (no red/green/yellow dots!)
        if (layout.isPinned(name)) {
            text("◆", lx, cy - 5, 8, accent, true);
            lx += 10;
        }

        // Right-side elements: Rotating expand chevron + Clean monochrome "X/10" blatancy badge + Keybind chip + Conflict badge
        Box expBtn = new Box(box.right() - 21, box.y + 3, 18, box.h - 6);
        boolean overExp = isTopCol && expBtn.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float rowChevRot = (float) ease(chevronAnim, "row:" + colKey + ":" + name, expanded ? Math.PI / 2.0 : 0.0, 22.0);
        drawRotatedGlyph("›", expBtn.x + 9, cy, rowChevRot, 12,
            expanded ? accent : overExp ? INK : mix(MUTED, INK, .35f + .5f * lift));
        int rx = expBtn.x - 3;

        // Clean monochrome / subtle theme-accent "1/10" .. "10/10" blatancy badge (ZERO red/green/yellow!)
        var score = KothBlatancy.score(name);
        String lvlText = score.level() + "/10";
        int lvlW = textWidth(lvlText, 9, false);
        int lvlColor = score.level() >= 7
            ? mix(accent, INK, .35f)
            : score.level() >= 4 ? mix(MUTED, INK, .45f) : alpha(MUTED, .75f);
        if (overRisk) lvlColor = alpha(lvlColor, .45f);
        text(lvlText, rx - lvlW, cy - 5, 9, alpha(lvlColor, rowAlpha), score.level() >= 7);
        rx -= lvlW + 6;

        // Bound keycap or live key-capture badge
        boolean listening = keyCapture != null && keyCapture.module.equals(name) && keyCapture.setting.isEmpty();
        int keyCode = KothRuntimeModules.hasModuleKey(name) ? KothRuntimeModules.moduleKeyCode(name) : -1;
        if (listening || keyCode > 0) {
            String bind = listening ? "Key…" : KothHudCards.shortKey(KothRuntimeModules.moduleKey(name));
            int kw = Math.min(54, textWidth(bind, 8, true) + 9);
            Box cap = new Box(rx - kw, cy - 7, kw, 14);
            plate(cap, 4, listening ? accent : active ? mix(accent, INK, .12f) : alpha(accent, .18f),
                listening || active ? accent : alpha(accent, .10f), alpha(accent, listening || active ? 1f : .65f));
            text(fit(bind, kw - 6, 8, true), cap.x + 4, cap.y + 2, 8,
                listening || active ? (luminance(accent) > .6f ? 0xFF0B0B10 : 0xFFFFFFFF) : mix(accent, INK, .5f), true);
            rx = cap.x - 5;
        }

        // Conflict badge (clean theme/ink pill)
        String conflict = conflictNote(name);
        if (conflict != null) {
            Box clash = new Box(rx - 14, cy - 7, 14, 14);
            boolean clashHover = isTopCol && clash.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(clash, 7, clashHover ? alpha(accent, .38f) : alpha(accent, .18f), 0x18FFFFFF, alpha(accent, .75f));
            text("⇄", clash.x + 2, clash.y + 1, 9, INK, true);
            if (clashHover) frameConflictNote = name + "\n" + conflict;
            rx = clash.x - 4;
        }

        // Matched setting mini-tag during X-Ray search
        if (match.matchedSetting() != null && rx - lx > 94) {
            String tag = "· " + match.matchedSetting();
            int mw = Math.min(72, textWidth(tag, 8, false) + 4);
            text(fit(tag, mw, 8, false), rx - mw, cy - 4, 8, alpha(accent, .88f), false);
            rx -= mw + 4;
        }

        // Crisp 12px module name + subtle customized (✦), starred (★), and live active Mode subtitle!
        int baseNameColor = !live ? MUTED
            : mix(mix(MUTED, INK, .78f + .22f * lift), mix(accent, INK, .26f), onBlend);
        if (overRisk) baseNameColor = alpha(baseNameColor, .40f);
        String disp = KothCatalog.displayName(name);
        boolean hasCustom = layout.hasModifiedSettings(name);
        boolean isStar = favorite(name) && !DropdownLayout.SMART_FAVORITES.equals(colKey);
        int markerW = (hasCustom ? 9 : 0) + (isStar ? 10 : 0);
        int nameRoom = Math.max(24, rx - lx - markerW);
        String fittedName = fit(disp, nameRoom, 12, active);
        boolean nameCut = !fittedName.equals(disp);
        if (nameCut) marqueeText("dd:" + colKey + ":" + name, disp, lx, cy - 6, nameRoom, 12, alpha(baseNameColor, rowAlpha), active, hover);
        else text(fittedName, lx, cy - 6, 12, alpha(baseNameColor, rowAlpha), active);
        int afterName = lx + (nameCut ? nameRoom : textWidth(fittedName, 12, active)) + 4;
        if (isStar && afterName + 9 <= rx) {
            text("★", afterName, cy - 5, 9, alpha(accent, .78f * rowAlpha), false);
            afterName += 10;
        }
        if (hasCustom && afterName + 8 <= rx) {
            text("✦", afterName, cy - 5, 8, alpha(accent, .72f * rowAlpha), false);
            afterName += 9;
        }
        // Live active Mode tag softly beside module name (e.g. "Aim Assist  Adaptive")
        if (settings.preferences.dropdownShowModes && match.matchedSetting() == null && rx - afterName >= 42) {
            String mode = layout.primaryMode(item);
            if (mode != null) {
                text(fit(mode, rx - afterName - 2, 9, false), afterName + 2, cy - 4, 9, alpha(MUTED, (.68f + .25f * lift) * rowAlpha), false);
            }
        }

        // Interactions: LMB toggle (or Shift+LMB multi-select), RMB inline settings, MMB quick-bind
        Runnable quickBind = KothRuntimeModules.hasModuleKey(name) ? () -> {
            edit = null;
            keyCapture = new KeyCapture(name, "", value -> KothRuntimeModules.setModuleKey(name, value.getAsInt()));
            KothUiSounds.click();
        } : null;

        tap(new Box(box.x, box.y, expBtn.x - box.x, box.h), () -> {
            bounceRowKey = colKey + "::" + name;
            bounceRowAt = System.nanoTime();
            boolean shiftHeld = client.getWindow() != null
                && (InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT)
                    || InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT));
            if (shiftHeld) {
                if (!multiSelected.remove(name)) {
                    multiSelected.add(name);
                    KothUiSounds.comboPop(multiSelected.size());
                } else {
                    KothUiSounds.pop(.84f);
                }
                return;
            }
            if (live) {
                effects.spawnRipple(colKey + "::" + name, mouseX, mouseY, !active);
                toggleModule(name, active);
                riskComputedAt = 0;
            }
        }, () -> toggleRowExpand(colKey, item), quickBind);

        tap(expBtn, () -> toggleRowExpand(colKey, item), () -> toggleRowExpand(colKey, item), quickBind);
    }

    private void drawRotatedGlyph(String glyph, int cx, int cy, float radians, int size, int color) {
        int gw = textWidth(glyph, size, true);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(cx, cy);
            if (Math.abs(radians) > .01f) pose.rotate(radians);
            text(glyph, -gw / 2, -size / 2 - 1, size, color, true);
        } finally {
            pose.popMatrix();
        }
    }

    // -------------------------------------------------------------------------
    // Smart Virtual Column: ◈ Loadouts
    // -------------------------------------------------------------------------

    private int measureLoadoutsBody() {
        int configs = settings.preferences.profiles.size();
        int modesCount = PVP.size() + settings.preferences.customModes.size();
        int modeRows = (modesCount + 1) / 2;
        return 10 + 18 + Math.max(1, configs) * 24 + 28
            + 12 + 18 + modeRows * 22
            + 12 + 18 + 76 + 10;
    }

    private void drawLoadoutsBody(DropdownLayout.Column col, Box viewport, int scrollOffset, boolean hasScroll) {
        var prefs = settings.preferences;
        int x = viewport.x + 6;
        int w = viewport.w - 12 - (hasScroll ? 6 : 0);
        int y = viewport.y + 6 - scrollOffset;

        text("CONFIGS", x, y, 9, MUTED, true);
        y += 16;
        if (prefs.profiles.isEmpty()) {
            text("No configs saved yet", x + 2, y + 3, 10, MUTED, false);
            y += 22;
        } else {
            for (String cfgName : new ArrayList<>(prefs.profiles.keySet())) {
                boolean loaded = cfgName.equals(prefs.loadedConfig);
                Box row = new Box(x, y, w, 21);
                boolean over = row.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
                plate(row, 6, loaded ? alpha(accent, .24f) : over ? 0x1AFFFFFF : 0x10FFFFFF,
                    0x0AFFFFFF, loaded ? alpha(accent, .78f) : over ? alpha(accent, .48f) : 0x1AFFFFFF);
                if (loaded) paint.fadingPanel(graphics, row.x + 6, row.y + 8, 5, 5, 3, accent, 0, 255);
                text(fit(cfgName, row.w - (loaded ? 54 : 42), 10, loaded), row.x + (loaded ? 15 : 7), row.y + 5, 10,
                    loaded ? INK : mix(MUTED, INK, .8f), loaded);
                Box saveBtn = new Box(row.right() - 22, row.y + 2, 19, 17);
                boolean overSave = saveBtn.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
                text("↺", saveBtn.x + 5, saveBtn.y + 2, 10, overSave ? accent : MUTED, true);
                tap(new Box(row.x, row.y, saveBtn.x - row.x, row.h), () -> loadConfigFromSwitch(cfgName), null);
                tap(saveBtn, () -> {
                    try {
                        settings.overwriteConfig(cfgName);
                        settings.notices.add("cfg-save", "Saved " + cfgName, true);
                        KothUiSounds.click();
                    } catch (java.io.IOException err) { KothUiSounds.reject(); }
                }, null);
                y += 24;
            }
        }
        Box newField = new Box(x, y, w - 42, 22);
        field("dd-new-cfg", newField, newConfigName, "New config…", val -> { if (val.length() <= 32) newConfigName = val; },
            this::quickCreateConfig, true);
        Box addBtn = new Box(newField.right() + 4, y, 38, 22);
        button(addBtn, "Save", !newConfigName.isBlank(), this::quickCreateConfig);
        y += 32;

        fill(x, y, w, 1, 0x14FFFFFF);
        y += 8;
        text("PVP MODES", x, y, 9, MUTED, true);
        y += 16;
        List<Map.Entry<String, String>> modeEntries = new ArrayList<>();
        PVP.forEach((k, v) -> modeEntries.add(Map.entry(k, k.isEmpty() ? "All" : v)));
        prefs.customModes.keySet().forEach(k -> modeEntries.add(Map.entry(CUSTOM_MODE + k, "◆ " + k)));
        int half = (w - 4) / 2;
        for (int i = 0; i < modeEntries.size(); i++) {
            var entry = modeEntries.get(i);
            boolean sel = pvp.equals(entry.getKey());
            Box chip = new Box(x + (i % 2) * (half + 4), y + (i / 2) * 22, half, 19);
            boolean over = chip.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(chip, 6, sel ? alpha(accent, .28f) : over ? 0x18FFFFFF : 0x0EFFFFFF, 0x08FFFFFF,
                sel ? alpha(accent, .8f) : over ? alpha(accent, .45f) : 0x18FFFFFF);
            String lbl = fit(entry.getValue(), chip.w - 10, 9, sel);
            text(lbl, chip.x + (chip.w - textWidth(lbl, 9, sel)) / 2, chip.y + 4, 9,
                sel ? INK : over ? INK : MUTED, sel);
            tap(chip, () -> { pvp = entry.getKey(); KothUiSounds.category(); }, null);
        }
        y += ((modeEntries.size() + 1) / 2) * 22 + 10;

        fill(x, y, w, 1, 0x14FFFFFF);
        y += 8;
        text("BLATANCY SHIELD", x, y, 9, MUTED, true);
        y += 16;
        drawActionRow(new Box(x, y, w, 22), "Cloak active to Legit", accent, this::cloakAllToLegit);
        y += 25;
        drawActionRow(new Box(x, y, w, 22), "Disable ≥ 6/10 modules", accent, this::disableRiskyModules);
        y += 25;
        boolean armed = System.currentTimeMillis() - resetAllArmed < 4000;
        drawActionRow(new Box(x, y, w, 22), armed ? "Click again to reset all!" : "↺ Reset all modules",
            armed ? accent : MUTED, () -> {
                if (System.currentTimeMillis() - resetAllArmed >= 4000) {
                    resetAllArmed = System.currentTimeMillis();
                    KothUiSounds.click();
                    return;
                }
                resetAllArmed = 0;
                resetAllModules();
            });
    }

    private void drawActionRow(Box box, String label, int tint, Runnable action) {
        boolean over = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(box, 6, over ? alpha(tint, .28f) : alpha(tint, .13f), alpha(tint, .08f), alpha(tint, over ? .88f : .42f));
        String shown = fit(label, box.w - 12, 10, true);
        text(shown, box.x + (box.w - textWidth(shown, 10, true)) / 2, box.y + 5, 10, over ? INK : mix(tint, INK, .45f), true);
        tap(box, action, null);
    }

    private void quickCreateConfig() {
        String clean = newConfigName.strip();
        String problem = settings.configNameProblem(clean, null);
        if (problem != null) {
            if (edit != null) edit.invalid = true;
            settings.notices.add("cfg-err", problem, false);
            KothUiSounds.reject();
            return;
        }
        try {
            settings.createConfig(clean);
            newConfigName = "";
            edit = null;
            settings.notices.add("cfg-new", "Created config: " + clean, true);
            KothUiSounds.sparkle();
        } catch (java.io.IOException err) {
            settings.notices.add("cfg-err", err.getMessage(), false);
            KothUiSounds.reject();
        }
    }

    // -------------------------------------------------------------------------
    // Upgraded Liquid Glass Surface Engine (High Contrast on Both Dark & Bright Backdrops!)
    // -------------------------------------------------------------------------

    private void drawGlassSlab(Box box, int radius, boolean settled, float opacity, boolean elevatedDrag,
                               boolean isDock, double t, int colIndex) {
        var prefs = settings.preferences;
        boolean motion = prefs.motion;
        int op = Math.round(255 * Math.clamp(opacity, 0f, 1f));
        int secStatic = KothPanelWaves.staticSecondaryColor(prefs, accent);
        int liveA = KothPanelWaves.liveAccent(prefs, accent, t);
        int secLive = KothPanelWaves.secondaryColor(prefs, liveA, t);
        int terLive = KothPanelWaves.tertiaryColor(prefs, liveA, secLive, t);

        if (settled) paint.dialogShadow(graphics, box.x, box.y, box.w, box.h);

        if (prefs.translucent) {
            if (liquid) {
                KothLiquidGlass.draw(graphics, box.x, box.y, box.w, box.h, radius, liveA | 0xFF000000, 0x99C4B5FD, op);
            }
            // Deep, moody obsidian-purple glass veil (darker, never bright or washed out!)
            float veil = liquid
                ? Math.clamp(prefs.dropdownGlassOpacity / 100f * .92f, .42f, .92f)
                : Math.clamp(.68f + prefs.dropdownGlassOpacity / 100f * .28f, .74f, .96f);
            int[] tints = KothPanelWaves.cleanGlassTints(prefs, accent, secStatic, base, ambient, surface, veil, opacity, true);
            int tintTop = tints[0], tintBottom = tints[1];

            if (settled) {
                int angle = switch (prefs.gradientDirection) {
                    case "Vertical" -> 180;
                    case "Horizontal" -> 90;
                    case "Reverse diagonal" -> 225;
                    default -> 135;
                };
                paint.panel(graphics, box.x, box.y, box.w, box.h, radius, tintTop, tintBottom, 0, prefs.dropdownGradient ? angle : 180);
                // Ultra-subtle violet glass sheen (no harsh white frost!)
                paint.panel(graphics, box.x, box.y, box.w, box.h, radius, alpha(0xFFA78BFA, .04f * opacity), alpha(0xFF000000, .06f * opacity), 0, 165);
            } else {
                gradient(box.x + 1, box.y + 1, box.w - 2, box.h - 2, tintTop, tintBottom);
                fill(box.x + 1, box.y + 1, box.w - 2, 1, alpha(accent, .26f * opacity));
                fill(box.x + 1, box.bottom() - 2, box.w - 2, 1, alpha(secLive, .22f * opacity));
            }

            // Screen-space continuous flowing dark-purple waves passing right THROUGH all columns & the dock!
            KothPanelWaves.drawPanelWaves(graphics, paint, prefs, box.x, box.y, box.w, box.h, radius,
                liveA, secLive, terLive, t, opacity, screenWidth, screenHeight);

            // Deep harmonized caustics & subtle purple cursor aura inside glass slab
            if (box.h > 44) {
                graphics.enableScissor(box.x + 2, box.y + 2, box.right() - 2, box.bottom() - 2);
                try {
                    double drift = motion ? t : 0;
                    int pool = Math.max(box.w, Math.min(box.h, 360));
                    paint.softGlow(graphics,
                        box.x + (int) Math.round(box.w * (.80 + .12 * Math.sin(drift * .24 + colIndex * .9))),
                        box.y + (int) Math.round(box.h * (.10 + .07 * Math.cos(drift * .19))),
                        pool, liveA, Math.round(32 * opacity));
                    paint.softGlow(graphics,
                        box.x + (int) Math.round(box.w * (.16 + .10 * Math.cos(drift * .18 + colIndex))),
                        box.y + (int) Math.round(box.h * (.88 - .08 * Math.sin(drift * .21))),
                        pool * 4 / 5, secLive, Math.round(34 * opacity));
                    if (motion && box.has(mouseX, mouseY)) {
                        paint.softGlow(graphics, mouseX, mouseY, Math.max(140, box.w), accent, Math.round(14 * opacity));
                    }
                } finally {
                    graphics.disableScissor();
                }
            }
            if (isDock && settled) {
                float glowStrength = Math.clamp(prefs.borderGlow / 100f, 0f, 1f);
                paint.glassRim(graphics, box.x, box.y, box.w, box.h, radius, 0x6C9D7CFF, Math.round((64 + 56 * glowStrength) * opacity));
                paint.glassRim(graphics, box.x, box.y, box.w, box.h, radius, accent | 0xFF000000, Math.round((38 + 100 * glowStrength) * opacity));
                KothPanelWaves.drawEdgeWaveGlint(graphics, prefs, box.x, box.y, box.w, box.h, radius, liveA, secLive, t, opacity, screenWidth);
            }
            if (motion && settled) {
                double sweep = (frameTime - lastSweepAt) / 1_000_000.0 / 820.0;
                if (sweep >= 0 && sweep < 1) drawGlassBand(box, sweep);
            }
            return;
        }

        // Solid Obsidian / Clean Gradient mode (also receives flowing waves!)
        int[] solidTints = KothPanelWaves.cleanGlassTints(prefs, accent, secStatic, base, ambient, surface, .97f, opacity, true);
        int top = solidTints[0], bottom = solidTints[1];
        if (settled) {
            paint.panel(graphics, box.x, box.y, box.w, box.h, radius, top, bottom, elevatedDrag ? alpha(accent, .8f) : 0x26FFFFFF);
        } else {
            gradient(box.x + 1, box.y + 1, box.w - 2, box.h - 2, top, bottom);
        }
        KothPanelWaves.drawPanelWaves(graphics, paint, prefs, box.x, box.y, box.w, box.h, radius,
            liveA, secLive, terLive, t, opacity, screenWidth, screenHeight);
        if (isDock && settled) {
            KothPanelWaves.drawEdgeWaveGlint(graphics, prefs, box.x, box.y, box.w, box.h, radius, liveA, secLive, t, opacity, screenWidth);
        }
    }

    private void drawGlassBand(Box box, double progress) {
        double eased = 1 - Math.pow(1 - progress, 3);
        int band = Math.max(64, box.w / 3);
        int skew = Math.min(200, box.h / 2);
        int center = box.x - band - skew + (int) Math.round((box.w + band * 2 + skew) * eased);
        float fade = (float) Math.sin(Math.PI * progress);
        graphics.enableScissor(box.x + 1, box.y + 1, box.right() - 1, box.bottom() - 1);
        try {
            int rows = 10, rowH = Math.max(1, (box.h + rows - 1) / rows);
            for (int r = 0; r < rows; r++) {
                int y = box.y + r * rowH;
                int offset = (int) Math.round(skew * (1 - (double) r / rows));
                for (int i = -band / 2; i < band / 2; i += 4) {
                    float k = 1 - Math.abs(i) / (band / 2f);
                    fill(center + offset + i, y, 4, rowH, alpha(0xFFFFFFFF, .08f * k * k * fade));
                }
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private void drawSnapGuides() {
        for (var guide : snapGuides) {
            if (guide.vertical()) {
                fill(guide.coord(), guide.from(), 1, Math.max(1, guide.to() - guide.from()), alpha(accent, .80f));
                fill(guide.coord() - 3, guide.from(), 7, 1, accent);
                fill(guide.coord() - 3, guide.to(), 7, 1, accent);
            } else {
                fill(guide.from(), guide.coord(), Math.max(1, guide.to() - guide.from()), 1, alpha(accent, .80f));
                fill(guide.from(), guide.coord() - 3, 1, 7, accent);
                fill(guide.to(), guide.coord() - 3, 1, 7, accent);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Floating Bulk Action Bar (Shift + Click Multi-Select) & Command Terminal & Footer
    // -------------------------------------------------------------------------

    private void drawCommandTerminal() {
        graphics.createNewRootLayer();
        float open = (float) progress(commandBarOpened, 180);
        int w = Math.min(screenWidth - 32, 620);
        boolean hasFeedback = !commandFeedback.isEmpty() && frameTime - commandFeedbackAt < 6_000_000_000L;
        int h = hasFeedback ? 60 : 38;
        int x = (screenWidth - w) / 2;
        int y = screenHeight - h - 16 + (int) Math.round(18f * (1f - open));
        Box box = new Box(x, y, w, h);

        paint.dialogShadow(graphics, box.x, box.y, box.w, box.h);
        elevated(box, 12, LEVEL_3 | 0xFF000000, alpha(accent, .78f));
        tap(box, () -> {}, () -> {});

        text(">_", box.x + 12, box.y + 12, 11, accent, true);
        String suggestion = effects.autocomplete(commandText, catalog, settings);
        int inputX = box.x + 34, inputW = box.w - 92;

        // Ghost autocomplete suggestion behind live typed text
        if (!suggestion.isEmpty() && (commandText.isEmpty() || suggestion.toLowerCase(Locale.ROOT).startsWith(commandText.toLowerCase(Locale.ROOT)))) {
            text(fit(suggestion, inputW, 11, false), inputX, box.y + 12, 11, alpha(MUTED, .55f), false);
        }
        if (!commandText.isEmpty()) {
            text(fit(commandText, inputW, 11, true), inputX, box.y + 12, 11, INK, true);
        }
        right("Tab · Enter", box.right() - 12, box.y + 13, 9, MUTED);

        if (hasFeedback) {
            fill(box.x + 12, box.y + 34, box.w - 24, 1, 0x16FFFFFF);
            text(fit(commandFeedback, box.w - 24, 9, false), box.x + 12, box.y + 41, 9, mix(accent, INK, .45f), false);
        }
    }

    private void drawTelemetryFooter(float visibility) {
        int fps = client.getCurrentFps();
        StringBuilder sb = new StringBuilder();
        sb.append(fps).append(" FPS");
        if (client.player != null && !client.isInSingleplayer() && client.getNetworkHandler() != null) {
            var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) sb.append("  ·  ").append(entry.getLatency()).append(" ms");
        }
        sb.append("  ·  RMB canvas: Radial  ·  : Command  ·  Shift+Click: Multi-Select  ·  Space: Peek");
        String info = sb.toString();
        int undoCount = undo.size();
        String undoLbl = undoCount > 0 ? "↺ Undo (" + undoCount + ")" : "";
        int uw = undoCount > 0 ? textWidth(undoLbl, 9, true) + 14 : 0;
        int iw = textWidth(info, 9, false);
        int totalW = Math.min(screenWidth - 28, iw + (uw > 0 ? uw + 14 : 0) + 22);
        Box pill = new Box((screenWidth - totalW) / 2, screenHeight - 25, totalW, 19);
        paint.fadingPanel(graphics, pill.x, pill.y, pill.w, pill.h, 9, 0xAA0C0D14, 0x1CFFFFFF, Math.round(210 * visibility));
        int tx = pill.x + 11;
        if (uw > 0) {
            Box ub = new Box(tx, pill.y + 2, uw, 15);
            boolean overU = ub.has(mouseX, mouseY);
            plate(ub, 5, overU ? alpha(accent, .30f) : alpha(accent, .14f), 0x0AFFFFFF, alpha(accent, .55f));
            text(undoLbl, ub.x + 7, ub.y + 3, 9, overU ? INK : mix(accent, INK, .4f), true);
            tap(ub, this::undoLast, null);
            tx = ub.right() + 10;
        }
        text(fit(info, pill.right() - tx - 8, 9, false), tx, pill.y + 4, 9, alpha(MUTED, .9f * visibility), false);
    }

    private void drawPeekIndicator(float strength) {
        String text = manualPeek ? "◉ Peek mode · click eye or press Esc to return" : "◉ Live world peek";
        int w = textWidth(text, 10, true) + 24;
        int x = (screenWidth - w) / 2;
        int y = "Bottom".equals(settings.preferences.dropdownDockPos) ? 16 : screenHeight - 36;
        Box pill = new Box(x, y, w, 24);
        paint.fadingPanel(graphics, pill.x, pill.y, pill.w, pill.h, 12, 0xCC0C0D12, alpha(accent, .75f), Math.round(230 * strength));
        text(text, pill.x + 12, pill.y + 6, 10, alpha(mix(accent, INK, .45f), strength), true);
    }

    // -------------------------------------------------------------------------
    // Popovers: Blatancy Shield, Layout Studio, Live Theme Studio, Keybinds Map, Column Options
    // -------------------------------------------------------------------------

    private void togglePopover(DockPopover kind, Box anchor, String colKey) {
        popup = null;
        radial = null;
        if (commandBarOpen) closeCommandBar();
        if (colorPicker != null) closeColorPicker();
        if (activePopover == kind && (colKey == null || colKey.equals(popoverColumnKey))) {
            activePopover = DockPopover.NONE;
            return;
        }
        activePopover = kind;
        popoverAnchor = anchor;
        popoverColumnKey = colKey;
        popoverOpened = System.nanoTime();
        KothUiSounds.panelOpen();
    }

    private void drawActivePopover() {
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        float open = (float) progress(popoverOpened, 180);

        switch (activePopover) {
            case RISK -> drawRiskPopover(open);
            case LAYOUT -> drawLayoutPopover(open);
            case THEME -> drawThemeStudioPopover(open);
            case KEYBINDS -> drawKeybindsPopover(open);
            case COLUMN_MENU -> drawColumnMenuPopover(open);
            default -> {}
        }
    }

    private void drawThemeStudioPopover(float open) {
        var prefs = settings.preferences;
        double t = (frameTime - opened) / 1_000_000_000.0;
        var themes = new ArrayList<>(catalog.themes().entrySet());
        int w = 342;
        int h = themeStudioTab == 0 ? 512 : 446;
        Box box = placePopover(popoverAnchor, w, h);

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1f) pose.translate(0, -6f * (1f - open));
            paint.dialogShadow(graphics, box.x, box.y, box.w, box.h);
            elevated(box, 13, LEVEL_3 | 0xFF000000, alpha(accent, .50f));
            tap(box, () -> {}, () -> {});

            int x = box.x + 12, rw = box.w - 24, y = box.y + 11;
            text("Live Theme Studio", x, y, 13, INK, true);
            right("RMB orb cycles", x + rw, y + 2, 9, MUTED);
            y += 22;

            // Live animated wave & colorway preview banner!
            Box banner = new Box(x, y, rw, 36);
            KothPanelWaves.drawLiveThemeBanner(graphics, paint, prefs, banner.x, banner.y, banner.w, banner.h, accent, base, ambient, surface, t);
            int liveA = KothPanelWaves.liveAccent(prefs, accent, t);
            int sec = KothPanelWaves.secondaryColor(prefs, liveA, t);
            int ter = KothPanelWaves.tertiaryColor(prefs, liveA, sec, t);
            text(prefs.panelWaveStyle + " · " + prefs.colorHarmony, banner.x + 9, banner.y + 6, 10, INK, true);
            text(prefs.gradientShift ? "Wave gradient shift active" : "Clean static colorway", banner.x + 9, banner.y + 20, 9, mix(MUTED, INK, .4f), false);
            int swX = banner.right() - 14;
            for (int c : new int[]{ter, sec, liveA}) {
                fill(swX - 8, banner.y + 12, 10, 10, c | 0xFF000000);
                fill(swX - 8, banner.y + 12, 10, 1, 0x80FFFFFF);
                swX -= 14;
            }
            y += 42;

            // Studio Tab Bar: Presets | Waves & Style
            int tabW = (rw - 6) / 2;
            button(new Box(x, y, tabW, 24), "◈ Themes & Glass", themeStudioTab == 0, () -> { themeStudioTab = 0; KothUiSounds.category(); });
            button(new Box(x + tabW + 6, y, rw - tabW - 6, 24), "✦ Waves & Colorway", themeStudioTab == 1, () -> { themeStudioTab = 1; KothUiSounds.category(); });
            y += 30;

            if (themeStudioTab == 0) {
                // Scrollable 3-column Theme Swatch Grid (all themes accessible!)
                int cols = 3, gap = 5, rowStep = 27;
                int cw = (rw - gap * (cols - 1) - 8) / cols;
                int totalRows = (themes.size() + cols - 1) / cols;
                int totalGridH = totalRows * rowStep;
                int viewH = 186;
                Box gridArea = new Box(x, y, rw, viewH);
                int maxScroll = Math.max(0, totalGridH - viewH);
                themeSwatchScroll = Math.clamp(themeSwatchScroll, 0, maxScroll);
                if (maxScroll > 0) scrollers.add(new Scroll(gridArea, delta -> themeSwatchScroll = Math.clamp(themeSwatchScroll + delta, 0, maxScroll)));

                Box outerClip = hitClip;
                clip(gridArea);
                for (int i = 0; i < themes.size(); i++) {
                    var entry = themes.get(i);
                    var pal = entry.getValue();
                    int swColor = palette(pal, 1, accent);
                    int swGlow = palette(pal, 2, ambient);
                    String tName = pal.getFirst().getAsString();
                    boolean selected = entry.getKey().equals(prefs.dropdownTheme);
                    int cy = gridArea.y + (i / cols) * rowStep - themeSwatchScroll;
                    if (cy + 24 < gridArea.y || cy > gridArea.bottom()) continue;
                    Box chip = new Box(x + (i % cols) * (cw + gap), cy, cw, 23);
                    boolean over = chip.has(mouseX, mouseY) && gridArea.has(mouseX, mouseY);
                    if (over) {
                        themePreviewAccent = swColor;
                        hoverThemePreview(entry.getKey());
                    }
                    plate(chip, 6, selected ? alpha(swColor, .28f) : over ? 0x1CFFFFFF : 0x12FFFFFF,
                        0x0CFFFFFF, selected ? swColor : over ? alpha(swColor, .7f) : 0x1CFFFFFF);
                    // Clean two-tone dot showing primary + partner accent
                    fill(chip.x + 6, chip.y + 7, 5, 9, swColor | 0xFF000000);
                    fill(chip.x + 11, chip.y + 7, 4, 9, swGlow | 0xFF000000);
                    text(fit(tName, chip.w - 21, 9, selected), chip.x + 19, chip.y + 7, 9, selected || over ? INK : MUTED, selected);
                    if (entry.getKey().startsWith("sig_")) text("♛", chip.right() - 10, chip.y + 7, 8, alpha(swColor, .85f), false);
                    tap(chip, () -> applyTheme(entry.getKey(), swColor), null);
                }
                unclip();
                hitClip = outerClip;
                if (maxScroll > 0) scrollBar(gridArea, themeSwatchScroll, maxScroll, totalGridH);
                y += viewH + 8;

                fill(x, y, rw, 1, 0x16FFFFFF);
                y += 7;

                // Live Glass Opacity slider (Dropdown-only!)
                text("Glass Darkness", x, y + 2, 10, MUTED, false);
                right(prefs.dropdownGlassOpacity + "%", x + rw, y + 2, 10, INK);
                y += 14;
                numberSlider("dd-glass-op", new Box(x, y, rw, 18), prefs.dropdownGlassOpacity, 20, 95, 1, 78.0,
                    v -> prefs.dropdownGlassOpacity = (int) Math.round(v));
                y += 24;

                // Quick toggles (Glass | Gradient | Primary Accent picker)
                int third = (rw - 8) / 3;
                button(new Box(x, y, third, 24), "Glass: " + (prefs.translucent ? "On" : "Off"), prefs.translucent, () -> {
                    prefs.translucent = !prefs.translucent; settings.save();
                });
                button(new Box(x + third + 4, y, third, 24), "Grad: " + (prefs.dropdownGradient ? "On" : "Off"), prefs.dropdownGradient, () -> {
                    prefs.dropdownGradient = !prefs.dropdownGradient; themeChanged = System.nanoTime(); settings.save();
                });
                Box priPick = new Box(x + (third + 4) * 2, y, rw - (third + 4) * 2, 24);
                button(priPick, "Accent ◈", prefs.dropdownCustomAccent != 0, () -> openColorPicker(priPick, "Dropdown Accent", accent, val -> {
                    prefs.dropdownCustomAccent = color(val.getAsString(), accent) | 0xFF000000;
                    themeChanged = System.nanoTime();
                    settings.save();
                }));
                y += 29;

                // Theme engine: how themes change and the surface material (shared with the Dashboard).
                text("THEME CHANGE", x, y + 1, 8, MUTED, true);
                y += 12;
                var transitions = dev.koth.ui.theme.KothThemeEngine.TRANSITIONS;
                String currentFx = dev.koth.ui.theme.KothThemeEngine.transition(prefs);
                int fxW = (rw - 8) / 3;
                for (int i = 0; i < transitions.size(); i++) {
                    String option = transitions.get(i);
                    Box b = new Box(x + i * (fxW + 4), y, i == 2 ? rw - (fxW + 4) * 2 : fxW, 22);
                    button(b, option.substring(option.indexOf(' ') + 1), option.equals(currentFx), () -> {
                        prefs.themeTransition = option;
                        themeChanged = System.nanoTime();
                        settings.save();
                        KothUiSounds.category();
                    });
                }
                y += 27;
                text("SURFACE", x, y + 1, 8, MUTED, true);
                y += 12;
                var materials = dev.koth.ui.theme.KothThemeEngine.MATERIALS;
                String currentMaterial = dev.koth.ui.theme.KothThemeEngine.material(prefs);
                int matW = (rw - 12) / 4;
                for (int i = 0; i < materials.size(); i++) {
                    String option = materials.get(i);
                    String shortName = option.equals(dev.koth.ui.theme.KothThemeEngine.OLED) ? "OLED" : option.substring(0, option.indexOf(' '));
                    Box b = new Box(x + i * (matW + 4), y, i == 3 ? rw - (matW + 4) * 3 : matW, 22);
                    button(b, shortName, option.equals(currentMaterial), () -> {
                        prefs.themeMaterial = option;
                        themeChanged = System.nanoTime();
                        settings.save();
                        KothUiSounds.category();
                    });
                }
                y += 29;

                int half = (rw - 6) / 2;
                button(new Box(x, y, half, 24), "Copy theme code", false, () -> {
                    client.keyboard.setClipboard(KothShareCodes.theme(prefs));
                    settings.notices.add("theme-code", "Theme code copied to clipboard", true);
                    KothUiSounds.sparkle();
                });
                button(new Box(x + half + 6, y, rw - half - 6, 24), "Paste theme code", false, () -> {
                    String code = client.keyboard.getClipboard();
                    boolean ok = KothShareCodes.applyTheme(prefs, code, id -> CUSTOM_THEME.equals(id) || catalog.themes().containsKey(id));
                    if (ok) {
                        themeChanged = System.nanoTime();
                        settings.save();
                        settings.notices.add("theme-code", "Theme code applied", true);
                        KothUiSounds.sparkle();
                    } else {
                        settings.notices.add("theme-code", "No theme code on clipboard", false);
                        KothUiSounds.reject();
                    }
                });
            } else {
                // TAB 2: Full Panel Waves, Dynamic Gradient Shift, Colorway Harmony & Glass Styling!
                text("WAVE STYLE", x, y + 1, 8, MUTED, true);
                y += 13;
                int wsCols = 3, wsGap = 4, wsW = (rw - wsGap * 2) / wsCols;
                for (int i = 0; i < KothPanelWaves.WAVE_STYLES.size(); i++) {
                    String st = KothPanelWaves.WAVE_STYLES.get(i);
                    Box b = new Box(x + (i % wsCols) * (wsW + wsGap), y + (i / wsCols) * 25,
                        (i % wsCols == 2) ? rw - (wsW + wsGap) * 2 : wsW, 22);
                    button(b, st, st.equals(prefs.panelWaveStyle), () -> {
                        prefs.panelWaveStyle = st;
                        themeChanged = System.nanoTime();
                        settings.save();
                    });
                }
                y += 54;

                int half = (rw - 10) / 2;
                text("Wave Intensity", x, y + 1, 9, MUTED, false);
                right(prefs.panelWaveIntensity + "%", x + half, y + 1, 9, accent);
                numberSlider("dd-wave-int", new Box(x, y + 13, half, 17), prefs.panelWaveIntensity, 0, 100, 1, 48.0,
                    v -> prefs.panelWaveIntensity = (int) Math.round(v));

                int rx = x + half + 10, rhW = rw - half - 10;
                text("Wave Speed", rx, y + 1, 9, MUTED, false);
                right(String.format(Locale.ROOT, "%.2fx", prefs.panelWaveSpeed), x + rw, y + 1, 9, accent);
                numberSlider("dd-wave-spd", new Box(rx, y + 13, rhW, 17), prefs.panelWaveSpeed, .2, 2.5, .05, 0.90,
                    v -> prefs.panelWaveSpeed = (float) Math.clamp(v, .2, 2.5));
                y += 36;

                text("COLORWAY HARMONY", x, y + 1, 8, MUTED, true);
                y += 13;
                int hmCols = 4, hmGap = 4;
                for (int i = 0; i < KothPanelWaves.HARMONIES.size(); i++) {
                    String hm = KothPanelWaves.HARMONIES.get(i);
                    int r = i / hmCols, c = i % hmCols;
                    int rowCount = r == 0 ? 4 : KothPanelWaves.HARMONIES.size() - 4;
                    int hmW = (rw - hmGap * (rowCount - 1)) / rowCount;
                    Box b = new Box(x + c * (hmW + hmGap), y + r * 24, c == rowCount - 1 ? rw - c * (hmW + hmGap) : hmW, 21);
                    button(b, hm, hm.equals(prefs.colorHarmony), () -> {
                        prefs.colorHarmony = hm;
                        themeChanged = System.nanoTime();
                        settings.save();
                    });
                }
                y += 52;

                // Secondary wave color picker + Auto button
                int curSec = prefs.secondaryAccent != 0 ? (prefs.secondaryAccent | 0xFF000000) : KothPanelWaves.staticSecondaryColor(prefs, accent);
                text("Secondary wave color", x, y + 5, 10, INK, false);
                Box secSwatch = new Box(x + rw - 118, y + 1, 60, 21);
                plate(secSwatch, 6, curSec, curSec, 0x66FFFFFF);
                String secHex = String.format(Locale.ROOT, "#%06X", curSec & 0xFFFFFF);
                text(secHex, secSwatch.x + (secSwatch.w - textWidth(secHex, 8, true)) / 2, secSwatch.y + 6, 8,
                    luminance(curSec) > .55f ? 0xFF0B0B10 : 0xFFFFFFFF, true);
                tap(secSwatch, () -> openColorPicker(secSwatch, "Secondary Wave Color", curSec, val -> {
                    prefs.secondaryAccent = color(val.getAsString(), curSec) | 0xFF000000;
                    prefs.colorHarmony = "Custom";
                    themeChanged = System.nanoTime();
                    settings.save();
                }), null);
                button(new Box(x + rw - 52, y + 1, 52, 21), "Auto", !"Custom".equals(prefs.colorHarmony) && prefs.secondaryAccent == 0, () -> {
                    prefs.secondaryAccent = 0;
                    if ("Custom".equals(prefs.colorHarmony)) prefs.colorHarmony = "Deep Violet";
                    themeChanged = System.nanoTime();
                    settings.save();
                });
                y += 28;

                y = drawPopoverToggle(x, y, rw, "Waves shift gradient", prefs.gradientShift, () -> prefs.gradientShift = !prefs.gradientShift);
                y = drawPopoverToggle(x, y, rw, "Breathing accent", prefs.breathingAccent, () -> prefs.breathingAccent = !prefs.breathingAccent);
                y += 2;

                // Shift Speed + Border Glow
                text("Shift Speed", x, y + 1, 9, MUTED, false);
                right(String.format(Locale.ROOT, "%.2fx", prefs.gradientShiftSpeed), x + half, y + 1, 9, INK);
                numberSlider("dd-shift-spd", new Box(x, y + 13, half, 17), prefs.gradientShiftSpeed, .2, 2.5, .05, 0.75,
                    v -> prefs.gradientShiftSpeed = (float) Math.clamp(v, .2, 2.5));

                text("Border Glow", rx, y + 1, 9, MUTED, false);
                right(prefs.borderGlow + "%", x + rw, y + 1, 9, INK);
                numberSlider("dd-rim-glow", new Box(rx, y + 13, rhW, 17), prefs.borderGlow, 0, 100, 1, 42.0,
                    v -> prefs.borderGlow = (int) Math.round(v));
                y += 35;

                // Corner Radius + Reset
                int radW = rw - 76;
                text("Corner Radius", x, y + 1, 9, MUTED, false);
                right(prefs.panelCornerRadius + " px", x + radW, y + 1, 9, INK);
                numberSlider("dd-corner-rad", new Box(x, y + 13, radW, 17), prefs.panelCornerRadius, 8, 22, 1, 15.0,
                    v -> prefs.panelCornerRadius = (int) Math.round(v));
                button(new Box(x + rw - 68, y + 6, 68, 24), "Reset", false, () -> {
                    prefs.dropdownTheme = "dark_purple";
                    prefs.dropdownAccent = 0xFF7C3AED;
                    prefs.dropdownCustomAccent = 0;
                    prefs.dropdownGlassOpacity = 78;
                    prefs.dropdownGradient = true;
                    prefs.panelWaveStyle = "Aurora";
                    prefs.panelWaveSpeed = 0.90f;
                    prefs.panelWaveIntensity = 48;
                    prefs.colorHarmony = "Deep Violet";
                    prefs.secondaryAccent = 0;
                    prefs.gradientShift = true;
                    prefs.gradientShiftSpeed = 0.75f;
                    prefs.borderGlow = 42;
                    prefs.panelCornerRadius = 15;
                    prefs.breathingAccent = true;
                    themeChanged = System.nanoTime();
                    settings.save();
                    KothUiSounds.sparkle();
                });
            }
        } finally {
            pose.popMatrix();
        }
    }

    private void openColorPicker(Box anchor, String label, int rgb, Consumer<JsonElement> onChange) {
        colorPicker = new ColorPicker(anchor, label, rgb | 0xFF000000, onChange, false);
        KothUiSounds.panelOpen();
    }

    private void drawKeybindsPopover(float open) {
        var binds = layout.activeKeybinds();
        List<Map.Entry<Integer, List<String>>> rows = new ArrayList<>(binds.entrySet());
        int w = 276;
        int visible = Math.min(9, Math.max(1, rows.size()));
        int h = 66 + visible * 26;
        Box box = placePopover(popoverAnchor, w, h);

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1f) pose.translate(0, -6f * (1f - open));
            paint.dialogShadow(graphics, box.x, box.y, box.w, box.h);
            elevated(box, 12, LEVEL_3 | 0xFF000000, alpha(accent, .46f));
            tap(box, () -> {}, () -> {});

            int x = box.x + 12, rw = box.w - 24, y = box.y + 12;
            text("Active Keybinds", x, y, 13, INK, true);
            right(rows.size() + (rows.size() == 1 ? " key" : " keys"), x + rw, y + 2, 10, accent);
            y += 22;
            text("LMB opens module · RMB unbinds key", x, y, 9, MUTED, false);
            y += 18;

            if (rows.isEmpty()) {
                text("No module keys bound yet (Middle-click any row).", x, y + 4, 10, MUTED, false);
            } else {
                for (int i = 0; i < visible; i++) {
                    var entry = rows.get(i);
                    int code = entry.getKey();
                    List<String> mods = entry.getValue();
                    boolean clash = mods.size() > 1;
                    String keyName = KothHudCards.shortKey(dev.koth.module.KothModuleBackend.keyLabel(code));
                    String modLabel = KothCatalog.displayName(mods.getFirst()) + (clash ? "  +" + (mods.size() - 1) : "");
                    Box row = new Box(x, y, rw, 22);
                    boolean over = row.has(mouseX, mouseY);
                    if (over) plate(row, 6, alpha(accent, .18f), 0x0CFFFFFF, alpha(accent, .55f));
                    int kw = Math.max(28, textWidth(keyName, 9, true) + 12);
                    Box cap = new Box(row.x + 2, row.y + 3, kw, 16);
                    plate(cap, 4, clash ? alpha(accent, .36f) : alpha(accent, .18f), 0x0CFFFFFF, alpha(accent, clash ? .95f : .6f));
                    text(keyName, cap.x + (cap.w - textWidth(keyName, 9, true)) / 2, cap.y + 3, 9, INK, true);
                    text(fit(modLabel, rw - kw - 26, 10, clash), cap.right() + 8, row.y + 5, 10, INK, clash);
                    if (clash) right("⇄", row.right() - 4, row.y + 5, 10, accent);
                    String firstMod = mods.getFirst();
                    tap(row, () -> {
                        activePopover = DockPopover.NONE;
                        focusModule(firstMod);
                    }, () -> {
                        for (String m : mods) KothRuntimeModules.setModuleKey(m, -1);
                        settings.save();
                        settings.notices.add("unbind-key", "Unbound " + keyName, false);
                        KothUiSounds.keyLatch();
                    });
                    y += 26;
                }
            }
        } finally {
            pose.popMatrix();
        }
    }

    private void drawRiskPopover(float open) {
        var prefs = settings.preferences;
        var report = cachedRisk;
        int w = 282;
        int listed = Math.min(6, report.topRisks().size());
        int h = 192 + (listed == 0 ? 22 : listed * 23) + (report.conflictCount() > 0 ? 24 : 0);
        Box box = placePopover(popoverAnchor, w, h);

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1f) pose.translate(0, -6f * (1f - open));
            paint.dialogShadow(graphics, box.x, box.y, box.w, box.h);
            elevated(box, 12, LEVEL_3 | 0xFF000000, alpha(accent, .46f));
            tap(box, () -> {}, () -> {});

            int x = box.x + 12, rw = box.w - 24, y = box.y + 12;
            int peak = report.peakRisk();
            text("Blatancy Shield", x, y, 13, INK, true);
            right(peak == 0 ? "0/10 · Safe" : peak + "/10 · " + KothBlatancy.label(peak), x + rw, y + 2, 10,
                peak >= 6 ? accent : mix(MUTED, INK, .6f));
            y += 22;

            drawThemeBlatancyBar(peak, x, y + 2, (rw - 18) / 10, 4, peak == 0 ? 0 : 1.0, accent);
            y += 14;

            if (report.conflictCount() > 0) {
                Box warn = new Box(x, y, rw, 19);
                plate(warn, 5, alpha(accent, .18f), 0x10FFFFFF, alpha(accent, .55f));
                text("⇄  " + report.conflictCount() + " active conflict / shared key", x + 7, y + 4, 9, INK, true);
                y += 24;
            }

            text("Blatancy ceiling filter", x, y + 2, 10, MUTED, false);
            String ceil = prefs.dropdownMaxRisk >= 10 ? "All (10/10)" : "≤ " + prefs.dropdownMaxRisk + "/10";
            right(ceil, x + rw, y + 2, 10, prefs.dropdownMaxRisk < 10 ? accent : INK);
            y += 16;
            numberSlider("dd-risk-ceil", new Box(x, y, rw, 20), prefs.dropdownMaxRisk, 1, 10, 1, 10.0,
                next -> prefs.dropdownMaxRisk = (int) Math.round(next));
            y += 26;

            int half = (rw - 6) / 2;
            drawActionRow(new Box(x, y, half, 24), "Cloak Legit", accent, () -> { takeSessionSnapshot(false); cloakAllToLegit(); activePopover = DockPopover.NONE; });
            drawActionRow(new Box(x + half + 6, y, rw - half - 6, 24), "Safe Off ≥6", accent, () -> { takeSessionSnapshot(false); disableRiskyModules(); activePopover = DockPopover.NONE; });
            y += 28;
            // 1-Click Session Snapshot Save & Restore!
            drawActionRow(new Box(x, y, half, 22), "Save Snapshot", MUTED, () -> takeSessionSnapshot(true));
            drawActionRow(new Box(x + half + 6, y, rw - half - 6, 22),
                sessionSnapshot != null ? "↺ Restore Snap" : "No Snapshot",
                sessionSnapshot != null ? accent : MUTED, this::restoreSessionSnapshot);
            y += 28;

            fill(x, y, rw, 1, 0x18FFFFFF);
            y += 8;
            text("ACTIVE BY BLATANCY LEVEL (click to disable)", x, y, 8, MUTED, true);
            y += 14;
            if (listed == 0) {
                text("No modules currently enabled.", x, y + 2, 10, MUTED, false);
            } else {
                for (int i = 0; i < listed; i++) {
                    var r = report.topRisks().get(i);
                    Box row = new Box(x, y, rw, 20);
                    boolean over = row.has(mouseX, mouseY);
                    if (over) plate(row, 5, 0x1CFFFFFF, 0x10FFFFFF, alpha(accent, .6f));
                    text(fit(KothCatalog.displayName(r.name()), rw - 78, 10, true), row.x + 6, row.y + 4, 10, INK, true);
                    right(over ? "Turn off ×" : r.level() + "/10 · " + r.label(), row.right() - 5, row.y + 4, 9,
                        over ? INK : r.level() >= 7 ? mix(accent, INK, .25f) : MUTED);
                    tap(row, () -> {
                        toggleModule(r.name(), true);
                        riskComputedAt = 0;
                    }, null);
                    y += 23;
                }
            }
        } finally {
            pose.popMatrix();
        }
    }

    private void drawLayoutPopover(float open) {
        var prefs = settings.preferences;
        int w = 282 + WORKSPACE_COLUMN_W;
        // The workspace list on the right gets a row more for each saved workspace (up to four).
        int h = (prefs.dropdownFillHeight ? 402 : 442) + 25 + 20 * Math.min(4, prefs.dropdownWorkspaces.size());
        Box box = placePopover(popoverAnchor, w, h);

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1f) pose.translate(0, -6f * (1f - open));
            paint.dialogShadow(graphics, box.x, box.y, box.w, box.h);
            elevated(box, 12, LEVEL_3 | 0xFF000000, alpha(accent, .46f));
            tap(box, () -> {}, () -> {});

            int x = box.x + 12, rw = 282 - 24, y = box.y + 12;
            fill(box.x + 282 - 1, box.y + 14, 1, box.h - 28, 0x16FFFFFF);
            drawWorkspaceColumn(new Box(box.x + 282 + 10, box.y + 12, WORKSPACE_COLUMN_W - 22, box.h - 24));
            text("Layout Studio", x, y, 13, INK, true);
            right(prefs.dropdownLayout, x + rw, y + 2, 10, accent);
            y += 24;

            int cw = (rw - 12) / 4;
            for (int i = 0; i < DropdownLayout.LAYOUT_PRESETS.size(); i++) {
                String preset = DropdownLayout.LAYOUT_PRESETS.get(i);
                Box b = new Box(x + i * (cw + 4), y, i == 3 ? rw - i * (cw + 4) : cw, 24);
                boolean sel = preset.equals(prefs.dropdownLayout);
                button(b, preset, sel, () -> triggerLayoutPreset(preset));
            }
            y += 32;

            text("GUI Scale", x, y + 2, 10, MUTED, false);
            right(Math.round(prefs.dropdownScale * 100) + "%", x + rw, y + 2, 10, INK);
            y += 15;
            numberSlider("dd-scale", new Box(x, y, rw, 19), prefs.dropdownScale, .75, 1.25, .05, 1.05,
                v -> prefs.dropdownScale = (float) Math.clamp(v, .75, 1.25));
            y += 24;

            text("Column Width", x, y + 2, 10, MUTED, false);
            right(prefs.dropdownColumnWidth + " px", x + rw, y + 2, 10, INK);
            y += 15;
            numberSlider("dd-colw", new Box(x, y, rw, 19), prefs.dropdownColumnWidth, 200, 320, 4, 248.0,
                v -> prefs.dropdownColumnWidth = (int) Math.round(v));
            y += 25;

            y = drawPopoverToggle(x, y, rw, "Fill screen height", prefs.dropdownFillHeight, () -> prefs.dropdownFillHeight = !prefs.dropdownFillHeight);
            if (!prefs.dropdownFillHeight) {
                text("Max Column Height", x, y + 2, 10, MUTED, false);
                right(prefs.dropdownMaxHeight + " px", x + rw, y + 2, 10, INK);
                y += 15;
                numberSlider("dd-colh", new Box(x, y, rw, 19), prefs.dropdownMaxHeight, 240, 960, 10, 760.0,
                    v -> prefs.dropdownMaxHeight = (int) Math.round(v));
                y += 25;
            }

            fill(x, y, rw, 1, 0x16FFFFFF);
            y += 7;

            y = drawPopoverToggle(x, y, rw, "Category bar under search", prefs.dropdownSelectorBar, () -> {
                prefs.dropdownSelectorBar = !prefs.dropdownSelectorBar;
                // Without the bar every category comes back, so no panel is left unreachable.
                if (!prefs.dropdownSelectorBar) prefs.dropdownOpenPanels = null;
                layout.syncColumns();
                tidyPanels();
            });
            y = drawPopoverToggle(x, y, rw, "Ambient constellation", prefs.dropdownParticles, () -> prefs.dropdownParticles = !prefs.dropdownParticles);
            y = drawPopoverToggle(x, y, rw, "Accent header wave", prefs.dropdownAccentWave, () -> prefs.dropdownAccentWave = !prefs.dropdownAccentWave);
            y = drawPopoverToggle(x, y, rw, "Live Mode tags", prefs.dropdownShowModes, () -> prefs.dropdownShowModes = !prefs.dropdownShowModes);
            y = drawPopoverToggle(x, y, rw, "Tactile audio haptics", prefs.dropdownAudioHaptics, () -> prefs.dropdownAudioHaptics = !prefs.dropdownAudioHaptics);
            y = drawPopoverToggle(x, y, rw, "Auto-Peek on drag", prefs.dropdownAutoPeek, () -> prefs.dropdownAutoPeek = !prefs.dropdownAutoPeek);
            y = drawPopoverToggle(x, y, rw, "Drag velocity tilt", prefs.dropdownDragTilt, () -> prefs.dropdownDragTilt = !prefs.dropdownDragTilt);
            y = drawPopoverToggle(x, y, rw, "Magnetic snap grid", prefs.dropdownSnapGrid, () -> prefs.dropdownSnapGrid = !prefs.dropdownSnapGrid);
            y = drawPopoverToggle(x, y, rw, "Compact rows", prefs.dropdownCompact, () -> prefs.dropdownCompact = !prefs.dropdownCompact);

            y += 4;
            int third = (rw - 8) / 3;
            button(new Box(x, y, third, 24), "Dock: " + prefs.dropdownDockPos, false, () -> {
                prefs.dropdownDockPos = "Top".equals(prefs.dropdownDockPos) ? "Bottom" : "Top";
                settings.save();
            });
            boolean allCollapsed = layout.columns().stream().allMatch(c -> layout.persisted(c.key).collapsed);
            button(new Box(x + third + 4, y, third, 24), allCollapsed ? "Expand all" : "Collapse all", false, this::toggleCollapseAll);
            button(new Box(x + (third + 4) * 2, y, rw - (third + 4) * 2, 24), "Reset", false, () -> {
                prefs.dropdownScale = 1.05f;
                prefs.dropdownColumnWidth = 248;
                prefs.dropdownFillHeight = true;
                prefs.dropdownMaxHeight = 760;
                prefs.dropdownDockPos = "Top";
                prefs.dropdownParticles = true;
                prefs.dropdownAccentWave = true;
                prefs.dropdownShowModes = true;
                prefs.dropdownAudioHaptics = true;
                prefs.dropdownAutoPeek = true;
                prefs.dropdownDragTilt = true;
                prefs.dropdownSnapGrid = true;
                prefs.dropdownCompact = false;
                prefs.dropdownColumns.clear();
                triggerLayoutPreset("Grid");
            });
        } finally {
            pose.popMatrix();
        }
    }

    private int drawPopoverToggle(int x, int y, int rw, String label, boolean on, Runnable toggle) {
        text(label, x, y + 5, 10, on ? INK : MUTED, false);
        drawMiniSwitch(new Box(x + rw - 30, y + 3, 30, 16), "popsw/" + label, on, () -> {
            toggle.run();
            settings.save();
        }, null);
        tap(new Box(x, y, rw - 34, 22), () -> { toggle.run(); settings.save(); }, null);
        return y + 23;
    }

    private void drawColumnMenuPopover(float open) {
        var col = layout.column(popoverColumnKey);
        if (col == null) { activePopover = DockPopover.NONE; return; }
        var state = layout.persisted(col.key);
        boolean isLoadouts = DropdownLayout.SMART_LOADOUTS.equals(col.key);
        int w = 188;
        int h = isLoadouts ? 114 : 216;
        Box box = placePopover(popoverAnchor, w, h);

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1f) pose.translate(0, -5f * (1f - open));
            paint.dialogShadow(graphics, box.x, box.y, box.w, box.h);
            elevated(box, 11, LEVEL_3 | 0xFF000000, alpha(accent, .42f));
            tap(box, () -> {}, () -> {});

            int x = box.x + 8, rw = box.w - 16, y = box.y + 8;
            if (!isLoadouts) {
                text("SORT BY", x + 4, y + 2, 8, MUTED, true);
                y += 14;
                for (String mode : DropdownLayout.SORT_MODES) {
                    boolean sel = mode.equals(state.sort == null ? "Default" : state.sort);
                    y = drawMenuItem(x, y, rw, (sel ? "✓  " : "     ") + mode, sel, () -> {
                        state.sort = mode;
                        settings.save();
                        activePopover = DockPopover.NONE;
                    });
                }
                fill(x + 4, y + 2, rw - 8, 1, 0x16FFFFFF);
                y += 6;
                y = drawMenuItem(x, y, rw, "Collapse settings", false, () -> {
                    expandedRows.removeIf(k -> k.startsWith(col.key + "::"));
                    activePopover = DockPopover.NONE;
                    KothUiSounds.panelClose();
                });
                y = drawMenuItem(x, y, rw, "Disable all in " + fit(col.title, 76, 10, false), false, () -> {
                    disableAllInColumn(col);
                    activePopover = DockPopover.NONE;
                });
            }
            y = drawMenuItem(x, y, rw, state.locked ? "Unlock position" : "Lock position", state.locked, () -> {
                state.locked = !state.locked;
                settings.save();
                activePopover = DockPopover.NONE;
            });
            y = drawMenuItem(x, y, rw, state.collapsed ? "Expand column" : "Collapse column", false, () -> {
                toggleColumnCollapse(col);
                activePopover = DockPopover.NONE;
            });
            if (col.smart) {
                drawMenuItem(x, y, rw, "Hide smart column", false, () -> {
                    toggleSmartColumn(col.key);
                    activePopover = DockPopover.NONE;
                });
            } else {
                drawMenuItem(x, y, rw, "Auto-arrange grid", false, () -> {
                    triggerLayoutPreset("Grid");
                    activePopover = DockPopover.NONE;
                });
            }
        } finally {
            pose.popMatrix();
        }
    }

    private int drawMenuItem(int x, int y, int w, String label, boolean accentTint, Runnable action) {
        Box row = new Box(x, y, w, 22);
        boolean over = row.has(mouseX, mouseY);
        if (over) plate(row, 6, alpha(accent, .20f), alpha(accent, .10f), alpha(accent, .5f));
        text(fit(label, w - 12, 10, accentTint), row.x + 6, row.y + 5, 10,
            accentTint ? accent : over ? INK : mix(MUTED, INK, .65f), accentTint);
        tap(row, action, null);
        return y + 23;
    }

    private Box placePopover(Box anchor, int w, int h) {
        int margin = 10, gap = 6;
        int ax = anchor != null ? anchor.x : (screenWidth - w) / 2;
        int x = Math.clamp(ax, margin, Math.max(margin, screenWidth - w - margin));
        boolean down = anchor == null || (screenHeight - anchor.bottom() - margin - gap >= h)
            || (screenHeight - anchor.bottom() >= anchor.y);
        int y = anchor == null ? (screenHeight - h) / 2
            : Math.clamp(down ? anchor.bottom() + gap : anchor.y - gap - h, margin, Math.max(margin, screenHeight - h - margin));
        return new Box(x, y, w, h);
    }

    // -------------------------------------------------------------------------
    // Empty-Canvas Right-Click Radial Quick-Action Ring
    // -------------------------------------------------------------------------

    private record RadialSlice(String icon, String label, Runnable action) {}

    private static final class RadialMenu {
        final int cx, cy;
        final long opened = System.nanoTime();
        final List<RadialSlice> slices;
        int hovered = -1;

        RadialMenu(int cx, int cy, List<RadialSlice> slices) {
            this.cx = cx;
            this.cy = cy;
            this.slices = slices;
        }
    }

    private void openRadialMenu(int cx, int cy) {
        var prefs = settings.preferences;
        boolean allCollapsed = layout.columns().stream().allMatch(c -> layout.persisted(c.key).collapsed);
        List<RadialSlice> slices = List.of(
            new RadialSlice("◫", "PvP Wing", () -> triggerLayoutPreset("Wing")),
            new RadialSlice("▦", "Grid", () -> triggerLayoutPreset("Grid")),
            new RadialSlice("⌄", allCollapsed ? "Expand All" : "Collapse All", this::toggleCollapseAll),
            new RadialSlice("●", prefs.dropdownShowActiveCol ? "Hide Active" : "Active Col", () -> toggleSmartColumn(DropdownLayout.SMART_ACTIVE)),
            new RadialSlice("★", prefs.dropdownShowFavoritesCol ? "Hide Favs" : "Favorites", () -> toggleSmartColumn(DropdownLayout.SMART_FAVORITES)),
            new RadialSlice("✓", "Cloak Legit", this::cloakAllToLegit),
            new RadialSlice(">_", "Terminal", this::toggleCommandBar),
            new RadialSlice("◈", "Dashboard", () -> switchToDashboard(null))
        );
        int safeX = Math.clamp(cx, 128, Math.max(128, screenWidth - 128));
        int safeY = Math.clamp(cy, 128, Math.max(128, screenHeight - 128));
        radial = new RadialMenu(safeX, safeY, slices);
        activePopover = DockPopover.NONE;
        popup = null;
        KothUiSounds.panelOpen();
    }

    private void drawRadialMenu() {
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();

        RadialMenu menu = radial;
        float t = (float) progress(menu.opened, 210);
        double spring = settings.preferences.motion ? easeOutBack(t) : 1.0;

        double dx = mouseX - menu.cx, dy = mouseY - menu.cy;
        double dist = Math.hypot(dx, dy);
        int n = menu.slices.size();
        if (dist >= 28 && dist <= 155) {
            double angle = Math.atan2(dy, dx) + Math.PI / 2.0;
            if (angle < 0) angle += Math.PI * 2.0;
            menu.hovered = (int) Math.floor((angle + Math.PI / n) / (Math.PI * 2.0 / n)) % n;
        } else {
            menu.hovered = -1;
        }
        // Musical pentatonic chime sweep as cursor glides around radial slices!
        if (menu.hovered != lastRadialSlice) {
            if (menu.hovered >= 0) KothUiSounds.radialSweep(menu.hovered);
            lastRadialSlice = menu.hovered;
        }

        paint.softGlow(graphics, menu.cx, menu.cy, (int) Math.round(260 * spring), accent, Math.round(54 * t));

        double baseRadius = 88.0 * spring;
        for (int i = 0; i < n; i++) {
            RadialSlice slice = menu.slices.get(i);
            boolean hov = i == menu.hovered;
            float lift = (float) ease(buttonHover, "rad:" + i, hov ? 1.0 : 0.0, 22.0);
            double theta = -Math.PI / 2.0 + i * (Math.PI * 2.0 / n);
            double r = baseRadius + 10.0 * lift;
            int sx = menu.cx + (int) Math.round(Math.cos(theta) * r);
            int sy = menu.cy + (int) Math.round(Math.sin(theta) * r);

            int pw = Math.max(78, textWidth(slice.label(), 9, true) + 30);
            int ph = 28;
            Box pill = new Box(sx - pw / 2, sy - ph / 2, pw, ph);
            if (hov) glow(pill, 14, accent, .48f);
            paint.fadingPanel(graphics, pill.x, pill.y, pill.w, pill.h, 14,
                hov ? mix(0xEE141520, accent, .30f) : 0xE20F1018,
                hov ? alpha(accent, .96f) : 0x38FFFFFF,
                Math.round(255 * Math.min(1f, t * 1.4f)));

            int tx = pill.x + 10;
            int isz = slice.icon().length() > 1 ? 9 : 11;
            text(slice.icon(), tx, pill.y + 8, isz, hov ? accent : mix(accent, INK, .45f), true);
            text(slice.label(), tx + 18, pill.y + 8, 9, hov ? INK : mix(MUTED, INK, .72f), hov);
            int sliceIndex = i;
            tap(pill, () -> executeRadial(sliceIndex), null);
        }

        int hubR = (int) Math.round(32 * spring);
        Box hub = new Box(menu.cx - hubR, menu.cy - hubR, hubR * 2, hubR * 2);
        glow(hub, hubR, accent, .32f);
        paint.fadingPanel(graphics, hub.x, hub.y, hub.w, hub.h, hubR, 0xF00E0F17, alpha(accent, .72f), Math.round(255 * t));
        if (menu.hovered >= 0) {
            RadialSlice activeSlice = menu.slices.get(menu.hovered);
            String ico = activeSlice.icon();
            int isz = ico.length() > 1 ? 12 : 16;
            text(ico, menu.cx - textWidth(ico, isz, true) / 2, menu.cy - isz / 2 - 1, isz, accent, true);
        } else {
            graphics.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, menu.cx - 12, menu.cy - 12, 0, 0, 24, 24, 128, 128, 128, 128);
            dev.koth.ui.KothFestiveLogo.hat(graphics, menu.cx - 12, menu.cy - 12, 24, 1);
        }
        tap(hub, () -> { radial = null; KothUiSounds.panelClose(); }, null);
    }

    private void executeRadial(int index) {
        if (radial == null || index < 0 || index >= radial.slices.size()) return;
        Runnable action = radial.slices.get(index).action();
        radial = null;
        action.run();
    }

    // -------------------------------------------------------------------------
    // Quick Switch Fuzzy Command Palette (Ctrl+K)
    // -------------------------------------------------------------------------

    private record QuickResult(String label, String detail, String kind, boolean on, Runnable action, Runnable secondary) {}

    private void openQuickSwitch() {
        if (quickSwitch) return;
        if (colorPicker != null) closeColorPicker();
        if (commandBarOpen) closeCommandBar();
        activePopover = DockPopover.NONE;
        radial = null;
        popup = null;
        quickSwitch = true;
        switchScroll = 0;
        switchOpened = System.nanoTime();
        switchQuery = "";
        switchFocus = 0;
        focusQuickSwitch();
        KothUiSounds.panelOpen();
    }

    private void focusQuickSwitch() {
        edit = new Edit("dd-quick-switch", null, switchQuery, next -> {
            switchQuery = next;
            switchScroll = 0;
            switchFocus = 0;
        }, () -> {
            var list = quickResults();
            if (!list.isEmpty()) list.get(Math.clamp(switchFocus, 0, list.size() - 1)).action().run();
        });
    }

    private void closeQuickSwitch() {
        quickSwitch = false;
        edit = null;
    }

    private List<QuickResult> quickResults() {
        if (switchQuery.startsWith(">")) {
            List<QuickResult> commands = new ArrayList<>();
            for (var command : paletteCommands(switchQuery.substring(1))) {
                Runnable run = command.fill() != null
                    ? () -> {
                        if (edit != null && "dd-quick-switch".equals(edit.id)) edit.set(">" + command.fill());
                        else { switchQuery = ">" + command.fill(); focusQuickSwitch(); }
                    }
                    : () -> { closeQuickSwitch(); command.run().run(); riskComputedAt = 0; };
                commands.add(new QuickResult(">" + command.label(), command.detail(), "Command", false, run, null));
            }
            return commands;
        }
        String q = switchQuery.trim().toLowerCase(Locale.ROOT);
        List<QuickResult> out = new ArrayList<>();

        if (q.isEmpty() || KothDashboard.fuzzyScore(q, "Switch to Dashboard") >= 400) {
            out.add(new QuickResult("Switch to Dashboard", "Main window GUI", "GUI", false, () -> switchToDashboard(null), null));
        }
        if (q.isEmpty()) {
            out.add(new QuickResult(">  Commands", "panic, theme, cfg, hud, export prefs…", "Tip", false, () -> {
                if (edit != null && "dd-quick-switch".equals(edit.id)) edit.set(">");
            }, null));
        }
        if (q.isEmpty() || KothDashboard.fuzzyScore(q, "Emote Wheel 90 dances") >= 400) {
            out.add(new QuickResult("Emote Wheel", "90 procedural 3D dances", "Emotes", dev.koth.module.emote.KothEmotes.isPlaying(),
                () -> { closeQuickSwitch(); dev.koth.module.emote.KothEmotes.openWheel(null); }, null));
        }
        if (q.isEmpty() || KothDashboard.fuzzyScore(q, "Join KOTH Discord server") >= 400) {
            out.add(new QuickResult("Join KOTH Discord", dev.koth.ui.KothDiscordProfile.DISCORD_INVITE_SHORT, "Discord", false,
                () -> { closeQuickSwitch(); dev.koth.ui.KothDiscordProfile.openDiscordInvite(); }, null));
        }
        for (String preset : DropdownLayout.LAYOUT_PRESETS) {
            if (!q.isEmpty() && KothDashboard.fuzzyScore(q, "Layout " + preset) >= 500) {
                out.add(new QuickResult("Layout: " + preset, "Arrange columns", "Layout", preset.equals(settings.preferences.dropdownLayout),
                    () -> { closeQuickSwitch(); triggerLayoutPreset(preset); }, null));
            }
        }
        for (String page : VIEWS) {
            if (!page.equals("Modules") && (q.isEmpty() || KothDashboard.fuzzyScore(q, page) >= 600)) {
                out.add(new QuickResult(page, "Open in Dashboard", "Page", false, () -> switchToDashboard(page), null));
            }
        }

        List<Map.Entry<KothCatalog.Entry, Integer>> scored = new ArrayList<>();
        for (var entry : catalog.modules()) {
            int s = q.isEmpty()
                ? (settings.preferences.recentModules.contains(entry.name()) ? 800 - settings.preferences.recentModules.indexOf(entry.name()) : -1)
                : KothDashboard.fuzzyScore(q, KothCatalog.displayName(entry.name()));
            if (s >= 0) scored.add(Map.entry(entry, s));
        }
        scored.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        for (var e : scored.subList(0, Math.min(18, scored.size()))) {
            var item = e.getKey();
            String name = item.name();
            boolean on = enabled(name);
            out.add(new QuickResult(KothCatalog.displayName(name), item.category(), "Module", on,
                () -> { if (KothRuntimeModules.implemented(name)) toggleModule(name, enabled(name)); },
                () -> { closeQuickSwitch(); focusModule(name); }));
        }

        if (!q.isEmpty()) {
            for (String cfg : settings.preferences.profiles.keySet()) {
                if (KothDashboard.fuzzyScore(q, cfg) >= 0) {
                    out.add(new QuickResult(cfg, cfg.equals(settings.preferences.loadedConfig) ? "loaded" : "Config", "Config",
                        cfg.equals(settings.preferences.loadedConfig), () -> { closeQuickSwitch(); loadConfigFromSwitch(cfg); }, null));
                }
            }
        }
        return out;
    }

    private void drawQuickSwitch() {
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();

        float entry = (float) progress(switchOpened, 260);
        fill(0, 0, screenWidth, screenHeight, alpha(0xFF0A0810, .54f * entry));

        var results = quickResults();
        switchFocus = results.isEmpty() ? 0 : Math.clamp(switchFocus, 0, results.size() - 1);
        int pad = 18, rowH = 32, headerH = 92;
        int total = results.isEmpty() ? 24 : results.size() * rowH;
        int listH = Math.min(total, Math.min(280, Math.max(40, screenHeight - headerH - pad * 2 - 40)));
        int w = Math.min(460, screenWidth - 36);
        int h = headerH + listH + pad;
        Box dialog = new Box((screenWidth - w) / 2, (screenHeight - h) / 2, w, h);
        Box list = new Box(dialog.x + pad, dialog.y + headerH, w - pad * 2, listH);

        if (!results.isEmpty()) {
            int ft = switchFocus * rowH;
            if (ft < switchScroll) switchScroll = ft;
            if (ft + rowH > switchScroll + listH) switchScroll = ft + rowH - listH;
        }
        int max = Math.max(0, total - list.h);
        switchScroll = Math.clamp(switchScroll, 0, max);
        if (max > 0) scrollers.add(new Scroll(list, d -> switchScroll = Math.clamp(switchScroll + d, 0, max)));
        int offset = switchMotion.offset(switchScroll, max, frameTime, settings.preferences.motion);

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (entry < 1f) pose.translate(0, 12f * (1f - entry));
            paint.dialogShadow(graphics, dialog.x, dialog.y, dialog.w, dialog.h);
            elevated(dialog, 14, LEVEL_3 | 0xFF000000, alpha(accent, .48f));
            tap(dialog, () -> {}, () -> {});
            typography.heading(graphics, "Quick switch", dialog.x + pad, dialog.y + 16, 19, INK);
            Box close = new Box(dialog.right() - pad - 24, dialog.y + 16, 24, 22);
            text("×", close.x + 7, close.y + 2, 15, close.has(mouseX, mouseY) ? INK : MUTED, false);
            tap(close, this::closeQuickSwitch, null);

            Box input = new Box(list.x, dialog.y + 48, list.w, 34);
            plate(input, 9, 0xFF1A1822, 0xFF14121B, accent);
            String shown = switchQuery.isEmpty() ? "Jump to module, page or config…  (> for commands)" : switchQuery;
            text(fit(shown, input.w - 20, 13, false), input.x + 10, input.y + 8, 13, switchQuery.isEmpty() ? MUTED : INK, false);
            tap(input, this::focusQuickSwitch, null);

            clip(list);
            if (results.isEmpty()) text("No results.", list.x + 4, list.y + 4, 12, MUTED, false);
            for (int i = offset / rowH; i < results.size(); i++) {
                var item = results.get(i);
                Box row = new Box(list.x, list.y + i * rowH - offset, list.w - (max > 0 ? 8 : 0), rowH - 3);
                if (row.y >= list.bottom()) break;
                if (row.has(mouseX, mouseY)) switchFocus = i;
                boolean focused = i == switchFocus;
                if (focused) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 7, alpha(accent, .18f), alpha(accent, .52f), 255);
                int tx = row.x + 10;
                if (item.kind().equals("Module")) {
                    paint.fadingPanel(graphics, row.x + 9, row.y + 11, 6, 6, 3, item.on() ? accent : 0x38FFFFFF, 0, 255);
                    tx += 14;
                }
                int gearW = item.secondary() != null ? 24 : 0;
                int badgeW = textWidth(item.kind(), 9, true) + 12;
                int room = row.w - (tx - row.x) - badgeW - gearW - 14;
                text(fit(item.label(), room, 11, true), tx, row.y + 8, 11, focused || item.on() ? INK : mix(MUTED, INK, .6f), true);
                int lw = textWidth(item.label(), 11, true);
                if (!item.detail().isEmpty() && lw + 10 < room) {
                    text(fit(item.detail(), room - lw - 10, 9, false), tx + lw + 10, row.y + 10, 9, MUTED, false);
                }
                Box badge = new Box(row.right() - badgeW - gearW - 6, row.y + 7, badgeW, 15);
                plate(badge, 5, 0x12FFFFFF, 0x12FFFFFF, item.on() ? alpha(accent, .6f) : 0x1FFFFFFF);
                text(item.kind(), badge.x + 6, badge.y + 3, 9, MUTED, true);
                tap(row, item.action(), item.secondary());
                if (item.secondary() != null) {
                    Box gear = new Box(row.right() - 24, row.y + 4, 21, 21);
                    if (gear.has(mouseX, mouseY)) plate(gear, 6, alpha(accent, .25f), alpha(accent, .25f), 0);
                    text("⚙", gear.x + 4, gear.y + 4, 11, gear.has(mouseX, mouseY) ? INK : MUTED, false);
                    tap(gear, item.secondary(), null);
                }
            }
            unclip();
            scrollBar(list, offset, max, total);
        } finally {
            pose.popMatrix();
        }
    }

    // -------------------------------------------------------------------------
    // Standard Popup Menu + Rich Glass Tooltips + Press Feedback
    // -------------------------------------------------------------------------

    private void drawDropdownPopup() {
        if (popup == null) return;
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        Popup shown = popup;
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
        if (shown.focused < shown.offset) shown.focused = shown.offset;
        if (shown.focused >= shown.offset + shown.visible) shown.focused = shown.offset + shown.visible - 1;

        float open = (float) progress(shown.opened, 170);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1f) pose.translate(0, (float) ((down ? -6 : 6) * (1 - open)));
            paint.dialogShadow(graphics, x, y, w, h);
            elevated(list, 10, LEVEL_3 | 0xFF000000, alpha(accent, .40f));
            scrollers.add(new Scroll(list, delta -> shown.offset = Math.clamp(shown.offset + Integer.signum(delta), 0, shown.values.size() - shown.visible)));
            for (int i = 0; i < shown.visible; i++) {
                int idx = i + shown.offset;
                String val = shown.values.get(idx);
                Box row = new Box(x + inset, y + inset + i * rowH, w - inset * 2, rowH);
                boolean selected = val.equals(shown.current);
                boolean hi = row.has(mouseX, mouseY) || shown.keyboard && idx == shown.focused;
                float g = (float) ease(rowHover, "ddpop:" + i, hi ? 1 : 0, 22);
                if (g > .01f) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 5, alpha(accent, .18f), 0, Math.round(255 * g));
                text(fit(val, row.w - 24, 11, selected), row.x + 8 + Math.round(2 * g), row.y + 7, 11,
                    selected ? accent : mix(MUTED, INK, .55f + .45f * g), selected);
                if (selected) right("✓", row.right() - 7, row.y + 7, 11, accent);
                tap(row, () -> { popup = null; shown.select.accept(val); }, null);
            }
        } finally {
            pose.popMatrix();
        }
    }

    private void dockHoverTip(Box box, String title, String body) {
        if (box.has(mouseX, mouseY) && activePopover == DockPopover.NONE && popup == null && radial == null && !quickSwitch && colorPicker == null) {
            frameDockTipTitle = title;
            frameDockTipBody = body;
        }
    }

    private void drawTooltips() {
        if (popup != null || quickSwitch || colorPicker != null || radial != null || activePopover != DockPopover.NONE || draggingCol != null || commandBarOpen) return;

        if (frameDockTipTitle != null) {
            if (!java.util.Objects.equals(hoveredSettingTitle, frameDockTipTitle)) {
                hoveredSettingTitle = frameDockTipTitle;
                hoveredSettingDesc = frameDockTipBody;
                settingHoverStarted = frameTime;
            }
            if (frameTime - settingHoverStarted >= 420_000_000L) {
                drawGlassTooltip(hoveredSettingTitle, hoveredSettingDesc, null, 0);
            }
            return;
        }

        if (!java.util.Objects.equals(hoveredSettingTitle, frameSettingTitle)) {
            hoveredSettingTitle = frameSettingTitle;
            hoveredSettingDesc = frameSettingDesc;
            settingHoverStarted = frameTime;
        }
        if (hoveredSettingTitle != null && hoveredSettingDesc != null && frameTime - settingHoverStarted >= 580_000_000L) {
            drawGlassTooltip(hoveredSettingTitle, hoveredSettingDesc, null, 0);
            return;
        }

        if (frameConflictNote != null) {
            int nl = frameConflictNote.indexOf('\n');
            drawGlassTooltip(frameConflictNote.substring(0, nl), frameConflictNote.substring(nl + 1), "Conflict", 0);
            return;
        }

        if (!java.util.Objects.equals(hoveredModule, frameHoveredModule)) {
            hoveredModule = frameHoveredModule;
            moduleHoverStarted = frameTime;
        }
        if (hoveredModule != null && frameTime - moduleHoverStarted >= 650_000_000L) {
            var score = KothBlatancy.score(hoveredModule);
            String desc = MODULE_DESCRIPTIONS.getOrDefault(hoveredModule, score.description());
            if (desc.isBlank()) desc = "Configure " + KothCatalog.displayName(hoveredModule) + ".";
            int modCount = layout.modifiedSettingCount(hoveredModule);
            String tweaked = modCount > 0 ? "  ·  ✦ " + modCount + " tweaked" : "";
            String badge = score.level() + "/10 · " + score.label();
            drawGlassTooltip(KothCatalog.displayName(hoveredModule),
                desc + tweaked + "\nLMB Toggle · RMB Settings · MMB Bind · Shift+LMB Multi-Select", badge, score.level());
        }
    }

    /** Interactive floating Quick-Tag pill bar shown right below the Search Bar when focused. */
    private void drawSearchTagStrip() {
        String[] tags = {"#on", "#changed", "#fav", "#bound", "#legit", "#blatant", "#conflict"};
        int pad = 8, gap = 5, h = 26;
        int totalW = pad * 2;
        for (String tg : tags) totalW += textWidth(tg, 9, true) + 14 + gap;
        totalW -= gap;
        boolean dockTop = !"Bottom".equals(settings.preferences.dropdownDockPos);
        int x = Math.clamp(lastDockBox.x + 124, 12, Math.max(12, screenWidth - totalW - 12));
        int y = dockTop ? lastDockBox.bottom() + 6 : lastDockBox.y - h - 6;
        Box bar = new Box(x, y, totalW, h);

        graphics.createNewRootLayer();
        paint.dialogShadow(graphics, bar.x, bar.y, bar.w, bar.h);
        elevated(bar, 11, LEVEL_3 | 0xFF000000, alpha(accent, .48f));
        tap(bar, () -> {}, () -> {});

        int cx = bar.x + pad;
        for (String tg : tags) {
            boolean active = search.toLowerCase(Locale.ROOT).contains(tg);
            int tw = textWidth(tg, 9, true) + 14;
            Box chip = new Box(cx, bar.y + 4, tw, 18);
            boolean over = chip.has(mouseX, mouseY);
            plate(chip, 9, active ? alpha(accent, .34f) : over ? 0x1EFFFFFF : 0x12FFFFFF,
                0x0AFFFFFF, active ? alpha(accent, .90f) : over ? alpha(accent, .6f) : 0x1EFFFFFF);
            text(tg, chip.x + 7, chip.y + 4, 9, active || over ? INK : MUTED, active);
            tap(chip, () -> {
                if (active) search = search.replaceAll("(?i)" + java.util.regex.Pattern.quote(tg) + "\\s*", "").trim();
                else search = search.isBlank() ? tg : search.trim() + " " + tg;
                searchFocusIdx = 0;
                focusSearchField();
                KothUiSounds.pluck(active ? .92f : 1.16f);
            }, null);
            cx += tw + gap;
        }
    }

    private Map.Entry<String, KothCatalog.Entry> focusedSearchEntry() {
        if (searchMatches.isEmpty()) return topSearchMatch == null || topSearchColKey == null ? null : Map.entry(topSearchColKey, topSearchMatch);
        return searchMatches.get(Math.clamp(searchFocusIdx, 0, searchMatches.size() - 1));
    }

    private void takeSessionSnapshot(boolean announce) {
        sessionSnapshot = settings.snapshot();
        sessionSnapshotAt = System.currentTimeMillis();
        if (announce) {
            settings.notices.add("snap", "Session snapshot saved · Restore anytime in Blatancy Shield", true);
            KothUiSounds.sparkle();
        }
    }

    private void restoreSessionSnapshot() {
        if (sessionSnapshot == null) { KothUiSounds.reject(); return; }
        settings.apply(sessionSnapshot);
        riskComputedAt = 0;
        lastSweepAt = System.nanoTime();
        settings.notices.add("snap", "Session snapshot restored", true);
        KothUiSounds.whoosh();
    }

    private void drawGlassTooltip(String title, String body, String rightBadge, int blatancyLevel) {
        String[] parts = body.split("\n", 2);
        String mainText = parts[0];
        String footer = parts.length > 1 ? parts[1] : null;
        int w = Math.min(300, screenWidth - 24);
        var lines = wrap(mainText, w - 22);
        int h = 34 + lines.size() * 14 + (blatancyLevel > 0 ? 12 : 0) + (footer != null ? 18 : 0);
        int tx = Math.clamp(mouseX + 14, 8, Math.max(8, screenWidth - w - 8));
        int ty = Math.clamp(mouseY + 16, 8, Math.max(8, screenHeight - h - 8));

        graphics.createNewRootLayer();
        paint.dialogShadow(graphics, tx, ty, w, h);
        elevated(new Box(tx, ty, w, h), 10, LEVEL_3 | 0xFF000000, alpha(accent, .48f));
        int badgeReserve = rightBadge == null ? 0 : textWidth(rightBadge, 9, true) + 12;
        text(fit(title, w - 22 - badgeReserve, 11, true), tx + 11, ty + 9, 11, INK, true);
        if (rightBadge != null) right(rightBadge, tx + w - 11, ty + 10, 9, mix(accent, INK, .35f));

        int y = ty + 25;
        if (blatancyLevel > 0) {
            drawThemeBlatancyBar(blatancyLevel, tx + 11, y + 2, (w - 40) / 10, 3, 1.0, accent);
            y += 12;
        }
        for (String ln : lines) {
            text(ln, tx + 11, y, 10, MUTED, false);
            y += 14;
        }
        if (footer != null) {
            fill(tx + 11, y + 2, w - 22, 1, 0x16FFFFFF);
            text(fit(footer, w - 22, 8, false), tx + 11, y + 6, 8, alpha(MUTED, .85f), false);
        }
    }

    private void drawPress() {
        if (pressBox == null || !settings.preferences.motion) return;
        double t = (frameTime - pressTime) / 1_000_000.0;
        if (t >= 230) { pressBox = null; return; }
        float flash = (float) (t < 45 ? t / 45 : 1 - (t - 45) / 185);
        Box b = pressBox;
        paint.fadingPanel(graphics, b.x, b.y, b.w, b.h, 7, 0x1FFFFFFF, alpha(accent, .45f), Math.round(255 * flash));
    }

    // -------------------------------------------------------------------------
    // Actions: Layouts, Themes, Terminal, Multi-Select Bulk Ops, Blatancy Sweeps
    // -------------------------------------------------------------------------

    private void applyTheme(String key, int accentColor) {
        settings.preferences.dropdownTheme = key;
        settings.preferences.dropdownAccent = accentColor;
        settings.preferences.dropdownCustomAccent = 0;
        // Red themes come alive here too: they switch the accent animation on unless you already picked one.
        if (java.util.Set.of("koth_red", "red_ember", "bloodmoon", "crimson").contains(key)
                && dev.koth.config.KothAdaptiveAccent.animation(settings.preferences).equals("Off"))
            settings.preferences.accentAnimation = "Color Shift";
        else if (key.equals("ruby_pulse") && dev.koth.config.KothAdaptiveAccent.animation(settings.preferences).equals("Off"))
            settings.preferences.accentAnimation = "Pulse";
        themeChanged = System.nanoTime();
        lastSweepAt = themeChanged;
        settings.save();
        KothUiSounds.sparkle();
    }

    private void cycleNextTheme() {
        var entries = new ArrayList<>(catalog.themes().entrySet());
        if (entries.isEmpty()) return;
        int cur = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).getKey().equals(settings.preferences.dropdownTheme)) { cur = i; break; }
        }
        var next = entries.get((cur + 1) % entries.size());
        int c = palette(next.getValue(), 1, accent);
        applyTheme(next.getKey(), c);
        settings.notices.add("dd-theme", "Theme: " + next.getValue().getFirst().getAsString(), true);
    }

    private void toggleCommandBar() {
        if (commandBarOpen) {
            closeCommandBar();
            return;
        }
        activePopover = DockPopover.NONE;
        popup = null;
        radial = null;
        if (quickSwitch) closeQuickSwitch();
        if (colorPicker != null) closeColorPicker();
        commandBarOpen = true;
        commandBarOpened = System.nanoTime();
        commandText = "";
        edit = new Edit("dd-cmd", null, commandText, val -> commandText = val, this::submitCommand, 200);
        KothUiSounds.panelOpen();
    }

    private void closeCommandBar() {
        commandBarOpen = false;
        if (edit != null && "dd-cmd".equals(edit.id)) edit = null;
    }

    private void submitCommand() {
        String result = effects.execute(commandText, catalog, settings, new DropdownEffects.CommandHost() {
            @Override public void toggleModuleCmd(String name) { if (KothRuntimeModules.implemented(name)) toggleModule(name, enabled(name)); riskComputedAt = 0; }
            @Override public void setModuleCmd(String name, boolean on) { if (KothRuntimeModules.implemented(name) && enabled(name) != on) toggleModule(name, enabled(name)); riskComputedAt = 0; }
            @Override public void resetModuleCmd(KothCatalog.Entry entry) { resetModule(entry); }
            @Override public void applyPresetCmd(KothCatalog.Entry entry, KothPresets.Preset preset) { applyPreset(entry, preset); riskComputedAt = 0; }
            @Override public void cloakLegitCmd() { cloakAllToLegit(); }
            @Override public void disableRiskyCmd() { disableRiskyModules(); }
            @Override public void applyLayoutCmd(String preset) { triggerLayoutPreset(preset); }
            @Override public void loadConfigCmd(String name) { loadConfigFromSwitch(name); }
            @Override public void applyThemeCmd(String themeKey, int themeAccent) { applyTheme(themeKey, themeAccent); }
            @Override public void focusModuleCmd(String name) { closeCommandBar(); focusModule(name); }
        });
        commandFeedback = result;
        commandFeedbackAt = System.nanoTime();
        if (!result.isEmpty()) settings.notices.add("dd-cmd", result, true);
        commandText = "";
        if (edit != null && "dd-cmd".equals(edit.id)) edit.text = "";
        KothUiSounds.click();
    }

    private void triggerLayoutPreset(String preset) {
        var prefs = settings.preferences;
        int colW = Math.clamp(prefs.dropdownColumnWidth, 200, 320);
        int maxH = Math.clamp(prefs.dropdownMaxHeight, 240, 960);
        layout.applyLayout(preset, screenWidth, screenHeight, colW, maxH, false, true);
        lastSweepAt = System.nanoTime();
        settings.save();
        settings.notices.add("dd-layout", "Layout: " + preset, true);
        KothUiSounds.whoosh();
    }

    private void cycleLayoutPreset() {
        int idx = DropdownLayout.LAYOUT_PRESETS.indexOf(settings.preferences.dropdownLayout);
        String next = DropdownLayout.LAYOUT_PRESETS.get((idx + 1) % DropdownLayout.LAYOUT_PRESETS.size());
        triggerLayoutPreset(next);
    }

    private void toggleSmartColumn(String key) {
        boolean nowOn = !layout.panelOpen(key);
        // Opening or closing pops the panel in or out; the others glide to make room on the next frame.
        layout.setPanelOpen(key, nowOn);
        settings.save();
        if (nowOn) KothUiSounds.panelOpen();
        else KothUiSounds.panelClose();
    }

    private void toggleColumnCollapse(DropdownLayout.Column col) {
        var st = layout.persisted(col.key);
        st.collapsed = !st.collapsed;
        settings.save();
        if (st.collapsed) KothUiSounds.panelClose(); else KothUiSounds.panelOpen();
    }

    private void toggleCollapseAll() {
        boolean anyOpen = layout.columns().stream().anyMatch(c -> !layout.persisted(c.key).collapsed);
        for (var col : layout.columns()) layout.persisted(col.key).collapsed = anyOpen;
        settings.save();
        if (anyOpen) KothUiSounds.panelClose(); else KothUiSounds.panelOpen();
    }

    private void disableAllInColumn(DropdownLayout.Column col) {
        List<String> turnedOff = new ArrayList<>();
        for (var m : layout.modulesFor(col, "", pvp, this::inPvpMode, this::conflictNote)) {
            String name = m.entry().name();
            if (enabled(name) && KothRuntimeModules.setEnabled(name, false)) {
                switchChanged.put(name, System.nanoTime());
                turnedOff.add(name);
            }
        }
        riskComputedAt = 0;
        if (turnedOff.isEmpty()) return;
        remember("Disable " + col.title, "", null,
            () -> turnedOff.forEach(n -> { KothRuntimeModules.setEnabled(n, true); switchChanged.put(n, System.nanoTime()); }),
            () -> turnedOff.forEach(n -> { KothRuntimeModules.setEnabled(n, false); switchChanged.put(n, System.nanoTime()); }));
        settings.notices.add("col-off", "Disabled " + turnedOff.size() + " in " + col.title, false);
        KothUiSounds.panelClose();
    }

    private void loadConfigFromSwitch(String config) {
        try {
            boolean ok = settings.loadConfig(config);
            int issues = settings.lastApplyProblems.size();
            settings.notices.add("config", !ok ? "Could not load " + config
                : issues == 0 ? "Config " + config + " loaded"
                : "Config " + config + " loaded (" + issues + " skipped)", ok && issues == 0);
            riskComputedAt = 0;
            KothUiSounds.panelOpen();
        } catch (java.io.IOException missing) {
            KothUiSounds.reject();
        }
    }

    private void openDashboardJumpMenu(Box anchor) {
        List<String> pages = List.of("Modules (Dashboard)", "Orbit GUI", "Configs", "Themes", "HUD editor", "Keybinds", "Friends", "Settings");
        showPopup(anchor, pages, chosen -> {
            if (chosen.equals("Orbit GUI")) {
                KothUiSounds.whoosh();
                dev.koth.client.KothClient.openOrbit(parentScreen);
            } else switchToDashboard(chosen.startsWith("Modules") ? "Modules" : chosen);
        });
    }

    private void switchToDashboard(String page) {
        if (page == null) {
            settings.preferences.guiStyle = "Dashboard";
            settings.save();
        }
        KothUiSounds.whoosh();
        var dash = new KothDashboard(settings, KothRuntimeModules.catalog(catalog), parentScreen);
        if (page != null && !page.equals("Modules")) dash.showPage(page);
        client.setScreen(dash);
    }

    // -------------------------------------------------------------------------
    // Shared hooks: risk refresh, Ctrl+K commands, "?" sheet, preference import
    // -------------------------------------------------------------------------

    @Override protected void riskChanged() { riskComputedAt = 0; }

    @Override protected void paletteTheme(String key) {
        var colors = catalog.themes().get(key);
        if (colors == null) return;
        applyTheme(key, palette(colors, 1, accent));
        settings.notices.add("dd-theme", "Theme: " + colors.getFirst().getAsString(), true);
    }

    @Override protected void paletteConfig(String name) { loadConfigFromSwitch(name); }

    @Override protected void paletteCategory(String category) {
        focusPanel(category);
        settings.save();
        KothUiSounds.panelOpen();
    }

    @Override protected void paletteHud() { switchToDashboard("HUD editor"); }

    @Override protected void paletteSwitchGui(boolean dropdown) {
        if (dropdown) settings.notices.add("gui", "This is the Dropdown already", true);
        else switchToDashboard(null);
    }

    @Override protected void paletteResetLayout() { triggerLayoutPreset("Grid"); }

    @Override protected void guiPreferencesImported() {
        slidModule.clear();
        slidLeaving.clear();
        slideAnim.clear();
        expandedRows.clear();
        var prefs = settings.preferences;
        layout.syncColumns();
        int colW = Math.clamp(prefs.dropdownColumnWidth, 200, 320);
        if ("Custom".equals(prefs.dropdownLayout)) {
            for (var col : layout.columns()) {
                var state = layout.persisted(col.key);
                if (state.x >= 0 && state.y >= 0) {
                    col.targetX = state.x;
                    col.targetY = state.y;
                }
            }
            layout.clampAllToViewport(screenWidth, screenHeight, colW);
        } else {
            layout.applyLayout(prefs.dropdownLayout, screenWidth, screenHeight, colW, Math.clamp(prefs.dropdownMaxHeight, 240, 960), false, false);
        }
        lastSweepAt = System.nanoTime();
    }

    @Override protected List<String[]> shortcutRows() {
        String quick = "Ctrl + " + settings.preferences.quickKey.toUpperCase(Locale.ROOT);
        return List.of(
            new String[] {null, "General"},
            new String[] {quick, "Quick switch: modules, pages, configs"},
            new String[] {">", "In quick switch: commands (panic, theme, cfg, hud…)"},
            new String[] {":", "Command terminal"},
            new String[] {"/", "Search modules and settings (Ctrl + F too)"},
            new String[] {"Ctrl + Z", "Undo"},
            new String[] {"Ctrl + Y", "Redo"},
            new String[] {"Ctrl + Tab", "Switch to the Dashboard"},
            new String[] {"Alt + 1", "Load config slot 1 (Alt + 2, Alt + 3 too)"},
            new String[] {"Space", "Hold to look at the game behind the GUI"},
            new String[] {"?", "This sheet"},
            new String[] {"Esc", "Back, then close"},
            new String[] {null, "Modules"},
            new String[] {"Click", "Turn a module on or off"},
            new String[] {"Right-click", "Open its settings"},
            new String[] {"Middle-click", "Bind a key to it"},
            new String[] {"Shift + Click", "Select several; the bar at the bottom acts on all"},
            new String[] {"Backspace", "Back from slide-in settings (Mouse 4 too)"},
            new String[] {"Up / Down", "Move through search matches"},
            new String[] {"Right / Left", "Open or close the match's settings"},
            new String[] {"Enter", "Toggle the top search match"},
            new String[] {null, "Panels"},
            new String[] {"Drag header", "Move a panel"},
            new String[] {"Alt + Drag", "Move it without snapping"},
            new String[] {"Click header", "Fold or unfold the panel"},
            new String[] {"Right-click empty", "Quick-action ring"},
            new String[] {"Drag ↘", "Panel width (bottom-right corner)"});
    }

    // -------------------------------------------------------------------------
    // Slide-In settings ("Layout studio" > Settings style)
    // -------------------------------------------------------------------------

    private static final int SLIDE_HEAD_H = 34;

    private boolean slideIn() {
        return "Slide-In".equals(settings.preferences.dropdownSettingsStyle);
    }

    private KothCatalog.Entry moduleEntry(String name) {
        for (var entry : catalog.modules()) if (entry.name().equals(name)) return entry;
        return null;
    }

    @Override protected void toggleRowExpand(String colKey, KothCatalog.Entry item) {
        if (!slideIn()) {
            super.toggleRowExpand(colKey, item);
            return;
        }
        if (item.name().equals(slidModule.get(colKey))) slideBack(colKey);
        else slideOpen(colKey, item);
    }

    @Override protected boolean isRowExpanded(String colKey, String moduleName) {
        return slideIn() ? moduleName.equals(slidModule.get(colKey)) : super.isRowExpanded(colKey, moduleName);
    }

    /** The module's settings slide in over the panel's list (the list scroll is kept for the way back). */
    private void slideOpen(String colKey, KothCatalog.Entry item) {
        var col = layout.column(colKey);
        String name = item.name();
        if (col != null && !slidModule.containsKey(colKey)) slidListScroll.put(colKey, col.scrollTarget);
        slidModule.remove(colKey);
        slidModule.put(colKey, name);
        slidLeaving.remove(colKey);
        if (col != null) col.scrollTarget = 0;
        selectedModule = name;
        settingsOpened.put(name, System.nanoTime());
        var recent = settings.preferences.recentModules;
        recent.remove(name);
        recent.addFirst(name);
        while (recent.size() > 8) recent.removeLast();
        popup = null;
        keyCapture = null;
        edit = null;
        KothUiSounds.panelOpen();
    }

    /** Back from the settings to the list, at the scroll it had. */
    private boolean slideBack(String colKey) {
        String name = slidModule.remove(colKey);
        if (name == null) return false;
        slidLeaving.put(colKey, name);
        var col = layout.column(colKey);
        if (col != null) col.scrollTarget = slidListScroll.getOrDefault(colKey, 0);
        slidListScroll.remove(colKey);
        if (name.equals(selectedModule)) selectedModule = null;
        popup = null;
        keyCapture = null;
        edit = null;
        KothUiSounds.panelClose();
        return true;
    }

    /** Backspace, Mouse 4 or Esc: the panel under the mouse goes back to its list, or else the last one opened. */
    private boolean slideBackAny() {
        if (slidModule.isEmpty()) return false;
        if (topColumnUnderMouse != null && slideBack(topColumnUnderMouse.key)) return true;
        return slideBack(new ArrayList<>(slidModule.keySet()).getLast());
    }

    private void setSettingsStyle(String style) {
        var prefs = settings.preferences;
        if (style.equals(prefs.dropdownSettingsStyle)) return;
        for (String colKey : List.copyOf(slidModule.keySet())) {
            var col = layout.column(colKey);
            if (col != null) col.scrollTarget = slidListScroll.getOrDefault(colKey, col.scrollTarget);
        }
        slidModule.clear();
        slidLeaving.clear();
        slidListScroll.clear();
        slideAnim.clear();
        expandedRows.clear();
        selectedModule = null;
        prefs.dropdownSettingsStyle = style;
        settings.save();
        settings.notices.add("dd-style", style.equals("Slide-In") ? "Settings slide in over the panel · ← Back returns"
            : "Settings open under the module", true);
    }

    /** The panel body while settings slide in or out: the list leaves to the left, the settings come in from the right. */
    private void drawSlideBody(DropdownLayout.Column col, KothCatalog.Entry item, List<DropdownLayout.ModuleMatch> matches,
                               Box viewport, int scrollOffset, int rowH, boolean hasScroll, double dt, double openElapsedMs, double p) {
        boolean showingSettings = slidModule.containsKey(col.key);
        int shift = (int) Math.round(viewport.w * p);
        if (p < .995) {
            int listScroll = showingSettings ? slidListScroll.getOrDefault(col.key, 0) : scrollOffset;
            drawColumnModules(col, matches, new Box(viewport.x - shift, viewport.y, viewport.w, viewport.h), listScroll, rowH, hasScroll, dt, openElapsedMs);
        }
        if (p <= .005) return;
        int panelScroll = showingSettings ? scrollOffset : 0;
        int rowW = viewport.w - (hasScroll ? 8 : 2);
        int sx = viewport.x + 1 + viewport.w - shift;
        int y = viewport.y + 4 - panelScroll;
        if (p < .995) fill(sx - 1, viewport.y, 1, viewport.h, alpha(accent, .30f * (float) p));
        drawSlideHeader(col, item, new Box(sx, y, rowW, SLIDE_HEAD_H - 6));
        drawInlineDrawer(col.key, item, new Box(sx, y + SLIDE_HEAD_H, rowW, measureInlineDrawer(item, rowW)), null);
    }

    private void drawSlideHeader(DropdownLayout.Column col, KothCatalog.Entry item, Box head) {
        String name = item.name();
        boolean live = KothRuntimeModules.implemented(name);
        boolean on = live && enabled(name);
        boolean isTop = col == topColumnUnderMouse && (hitClip == null || hitClip.has(mouseX, mouseY));
        String back = "← Back";
        int bw = textWidth(back, 10, true) + 14;
        Box backBox = new Box(head.x, head.y + 3, bw, head.h - 6);
        boolean overBack = isTop && backBox.has(mouseX, mouseY);
        plate(backBox, 7, overBack ? alpha(accent, .30f) : 0x14FFFFFF, overBack ? alpha(accent, .22f) : 0x0EFFFFFF,
            alpha(accent, overBack ? .85f : .38f));
        text(back, backBox.x + 7, backBox.y + (backBox.h - 10) / 2, 10, overBack ? INK : mix(MUTED, INK, .65f), true);
        tap(backBox, () -> slideBack(col.key), () -> slideBack(col.key));
        Box sw = new Box(head.right() - 32, head.y + (head.h - 16) / 2, 30, 16);
        int nameX = backBox.right() + 8;
        int nameRoom = (live ? sw.x : head.right()) - nameX - 6;
        marqueeText("slide:" + col.key, KothCatalog.displayName(name), nameX, head.y + (head.h - 12) / 2, nameRoom, 12,
            on ? mix(accent, INK, .30f) : INK, true, isTop && head.has(mouseX, mouseY));
        if (live) drawMiniSwitch(sw, "slidesw/" + col.key, on, () -> {
            toggleModule(name, enabled(name));
            riskComputedAt = 0;
        }, null);
        fill(head.x + 4, head.bottom() + 2, head.w - 8, 1, alpha(accent, .22f));
    }

    // -------------------------------------------------------------------------
    // Combat / Visuals sub-sections
    // -------------------------------------------------------------------------

    /** One row of a panel body: a module, or (sub-sections on) a sub-section heading. */
    private record BodyRow(DropdownLayout.ModuleMatch match, String group, int count, int on, boolean folded) {}

    private static final int SUBHEAD_H = 20;

    /**
     * The rows of a panel: Combat and Visuals (sorted "Default", no search) are split into their sub-sections, each
     * under a heading that folds it; every other panel is its module list as it was.
     */
    private List<BodyRow> bodyRows(DropdownLayout.Column col, List<DropdownLayout.ModuleMatch> matches) {
        var prefs = settings.preferences;
        var groups = SUBGROUPS.get(col.key);
        var state = layout.persisted(col.key);
        boolean grouped = prefs.dropdownSubgroups && groups != null && search.isBlank()
            && (state.sort == null || "Default".equals(state.sort));
        List<BodyRow> rows = new ArrayList<>(matches.size() + 6);
        if (!grouped) {
            for (var match : matches) rows.add(new BodyRow(match, null, 0, 0, false));
            return rows;
        }
        Map<String, List<DropdownLayout.ModuleMatch>> byGroup = new java.util.LinkedHashMap<>();
        for (String group : groups) byGroup.put(group, new ArrayList<>());
        for (var match : matches) byGroup.computeIfAbsent(subgroup(match.entry()), ignored -> new ArrayList<>()).add(match);
        for (var entry : byGroup.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            int on = 0;
            for (var match : entry.getValue()) if (enabled(match.entry().name())) on++;
            boolean folded = prefs.foldedSubgroups.contains(col.key + "/" + entry.getKey());
            rows.add(new BodyRow(null, entry.getKey(), entry.getValue().size(), on, folded));
            if (!folded) for (var match : entry.getValue()) rows.add(new BodyRow(match, null, 0, 0, false));
        }
        return rows;
    }

    private void drawSubgroupHeading(DropdownLayout.Column col, BodyRow row, Box box) {
        String key = col.key + "/" + row.group();
        boolean hover = col == topColumnUnderMouse && box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY))
            && activePopover == DockPopover.NONE && popup == null && radial == null && !quickSwitch;
        float lit = (float) ease(rowHover, "subhd:" + key, hover ? 1 : 0, 22);
        if (lit > .02f) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 7, alpha(accent, .12f), 0, Math.round(255 * lit));
        float turn = (float) ease(chevronAnim, "sub:" + key, row.folded() ? 0.0 : Math.PI / 2.0, 22.0);
        drawRotatedGlyph("›", box.x + 9, box.y + box.h / 2, turn, 10, mix(accent, INK, .30f + .40f * lit));
        String label = row.group().toUpperCase(Locale.ROOT);
        text(label, box.x + 19, box.y + 6, 9, mix(accent, INK, .35f + .35f * lit), true);
        String count = row.on() > 0 ? row.on() + "/" + row.count() : String.valueOf(row.count());
        right(count, box.right() - 6, box.y + 6, 9, row.on() > 0 ? mix(accent, INK, .40f) : alpha(MUTED, .80f));
        int lineX = box.x + 19 + textWidth(label, 9, true) + 6;
        int lineEnd = box.right() - 12 - textWidth(count, 9, false);
        if (lineEnd - lineX > 8) fill(lineX, box.y + box.h / 2, lineEnd - lineX, 1, alpha(accent, .16f));
        tap(box, () -> toggleSubgroupFold(key), () -> toggleSubgroupFold(key));
    }

    private void toggleSubgroupFold(String key) {
        var folded = settings.preferences.foldedSubgroups;
        if (folded.remove(key)) KothUiSounds.panelOpen();
        else {
            folded.add(key);
            KothUiSounds.panelClose();
        }
        settings.save();
    }

    // -------------------------------------------------------------------------
    // Saved workspaces + comfort options (second column of the Layout studio)
    // -------------------------------------------------------------------------

    private static final int WORKSPACE_COLUMN_W = 262;
    private static final List<String> BUILT_IN_WORKSPACES = List.of("Clean Focus", "PvP Tuning", "Full Multi-Column");

    private void drawWorkspaceColumn(Box area) {
        var prefs = settings.preferences;
        int x = area.x, rw = area.w, y = area.y;
        text("Workspaces", x, y, 13, INK, true);
        right("RMB deletes", x + rw, y + 3, 9, MUTED);
        y += 22;

        int saveW = 52;
        field("dd-ws-name", new Box(x, y, rw - saveW - 4, 22), workspaceName, "Name (optional)…", next -> workspaceName = next,
            () -> saveWorkspace(workspaceName), true);
        button(new Box(x + rw - saveW, y, saveW, 22), "Save", false, () -> saveWorkspace(workspaceName));
        y += 28;

        // Saved ones first (newest last), then the built-ins; as many as the column has room for.
        int room = Math.max(3, (area.bottom() - y - 264) / 20);
        var saved = new ArrayList<>(prefs.dropdownWorkspaces.entrySet());
        int shownSaved = Math.min(saved.size(), Math.max(0, room - BUILT_IN_WORKSPACES.size()));
        for (int i = saved.size() - shownSaved; i < saved.size(); i++) {
            var entry = saved.get(i);
            var ws = entry.getValue();
            int panels = ws.openPanels.size() + (ws.favorites ? 1 : 0) + (ws.active ? 1 : 0) + (ws.loadouts ? 1 : 0);
            String detail = panels + (panels == 1 ? " panel · " : " panels · ") + ws.layout;
            String name = entry.getKey();
            y = drawWorkspaceRow(x, y, rw, name, detail, false, () -> loadWorkspace(name, ws, false), () -> deleteWorkspace(name));
        }
        if (saved.size() > shownSaved) {
            text("+" + (saved.size() - shownSaved) + " more · delete some to see them", x + 6, y + 4, 9, MUTED, false);
            y += 16;
        }
        y = drawWorkspaceRow(x, y, rw, "Clean Focus", "Combat · Focus · slide-in", true,
            () -> loadWorkspace("Clean Focus", builtInWorkspace("Clean Focus"), true), null);
        y = drawWorkspaceRow(x, y, rw, "PvP Tuning", "Combat + Movement · Wing", true,
            () -> loadWorkspace("PvP Tuning", builtInWorkspace("PvP Tuning"), true), null);
        y = drawWorkspaceRow(x, y, rw, "Full Multi-Column", "Every panel · Grid", true,
            () -> loadWorkspace("Full Multi-Column", builtInWorkspace("Full Multi-Column"), true), null);

        y += 3;
        fill(x, y, rw, 1, 0x16FFFFFF);
        y += 7;
        text("SETTINGS STYLE", x, y + 2, 8, MUTED, true);
        y += 14;
        int half = (rw - 4) / 2;
        boolean inline = !slideIn();
        button(new Box(x, y, half, 22), "Inline", inline, () -> setSettingsStyle("Inline"));
        button(new Box(x + half + 4, y, rw - half - 4, 22), "Slide-In", !inline, () -> setSettingsStyle("Slide-In"));
        y += 28;

        y = drawPopoverToggle(x, y, rw, "Sub-sections (Combat, Visuals)", prefs.dropdownSubgroups,
            () -> prefs.dropdownSubgroups = !prefs.dropdownSubgroups);
        y = drawPopoverToggle(x, y, rw, "Reduced motion", !prefs.motion, () -> prefs.motion = !prefs.motion);
        y = drawPopoverToggle(x, y, rw, "Colour-blind risk colours", prefs.colorblindRisk, () -> {
            prefs.colorblindRisk = !prefs.colorblindRisk;
            KothBlatancy.colorblind = prefs.colorblindRisk;
        });
        y = drawPopoverToggle(x, y, rw, "FPS guard (under " + prefs.fpsGuardThreshold + " FPS)", prefs.fpsGuard,
            () -> prefs.fpsGuard = !prefs.fpsGuard);
        y = drawPopoverToggle(x, y, rw, "Cursor edge light", prefs.cursorEdgeReveal, () -> prefs.cursorEdgeReveal = !prefs.cursorEdgeReveal);

        y += 4;
        int third = (rw - 8) / 3;
        button(new Box(x, y, third, 24), "Export", false, this::exportGuiPreferences);
        button(new Box(x + third + 4, y, third, 24), "Import", false, this::importGuiPreferences);
        button(new Box(x + (third + 4) * 2, y, rw - (third + 4) * 2, 24), "Keys  ?", false, () -> {
            activePopover = DockPopover.NONE;
            openShortcutSheet();
        });
        y += 28;
        boolean armed = resetAllArmed();
        button(new Box(x, y, rw, 24), armed ? "Click again: every module off + default settings" : "Reset all modules", armed,
            this::resetAllModulesClick);
    }

    private int drawWorkspaceRow(int x, int y, int w, String name, String detail, boolean builtIn, Runnable load, Runnable delete) {
        Box row = new Box(x, y, w, 20);
        boolean hover = row.has(mouseX, mouseY);
        float lit = (float) ease(rowHover, "ws:" + name, hover ? 1 : 0, 22);
        if (lit > .02f) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 6, alpha(accent, .16f), alpha(accent, .42f), Math.round(255 * lit));
        text(builtIn ? "◇" : "◆", x + 6, y + 6, 8, alpha(accent, builtIn ? .70f : .95f), true);
        String shownName = fit(name, Math.max(40, w - 120), 10, true);
        text(shownName, x + 18, y + 5, 10, hover ? INK : mix(MUTED, INK, .72f), true);
        int nameEnd = x + 18 + textWidth(shownName, 10, true) + 8;
        if (x + w - 6 - nameEnd > 24) right(fit(detail, x + w - 6 - nameEnd, 9, false), x + w - 6, y + 6, 9, MUTED);
        tap(row, load, delete);
        return y + 21;
    }

    /** The current Dropdown arrangement as a workspace. */
    private KothSettings.DropdownWorkspace captureWorkspace() {
        var prefs = settings.preferences;
        var ws = new KothSettings.DropdownWorkspace();
        for (String category : catalog.categories()) if (layout.panelOpen(category)) ws.openPanels.add(category);
        ws.favorites = prefs.dropdownShowFavoritesCol;
        ws.active = prefs.dropdownShowActiveCol;
        ws.loadouts = prefs.dropdownShowLoadoutsCol;
        ws.selectorMode = prefs.dropdownSelectorMode;
        ws.layout = prefs.dropdownLayout;
        ws.settingsStyle = prefs.dropdownSettingsStyle;
        for (var col : layout.columns()) {
            if (col.closingAt != 0) continue;
            var state = layout.persisted(col.key);
            var copy = new KothSettings.DropdownColumnState();
            copy.x = (float) col.targetX;
            copy.y = (float) col.targetY;
            copy.collapsed = state.collapsed;
            copy.locked = state.locked;
            copy.sort = state.sort;
            ws.columns.put(col.key, copy);
        }
        ws.savedAt = System.currentTimeMillis();
        return ws;
    }

    private KothSettings.DropdownWorkspace builtInWorkspace(String name) {
        var ws = new KothSettings.DropdownWorkspace();
        switch (name) {
            case "Clean Focus" -> {
                ws.openPanels.add("Combat");
                ws.selectorMode = "Single";
                ws.layout = "Focus";
                ws.settingsStyle = "Slide-In";
            }
            case "PvP Tuning" -> {
                ws.openPanels.addAll(List.of("Combat", "Movement"));
                ws.favorites = true;
                ws.active = true;
                ws.layout = "Wing";
            }
            default -> {
                ws.openPanels.addAll(catalog.categories());
                ws.favorites = true;
                ws.layout = "Grid";
            }
        }
        ws.openPanels.retainAll(catalog.categories());
        if (ws.openPanels.isEmpty() && !catalog.categories().isEmpty()) ws.openPanels.add(catalog.categories().getFirst());
        return ws;
    }

    private void saveWorkspace(String typed) {
        var all = settings.preferences.dropdownWorkspaces;
        String name = typed == null ? "" : typed.strip();
        if (name.length() > 24) name = name.substring(0, 24).strip();
        if (name.isEmpty() || BUILT_IN_WORKSPACES.contains(name)) {
            int n = 1;
            while (all.containsKey("Workspace " + n)) n++;
            name = "Workspace " + n;
        }
        if (!all.containsKey(name) && all.size() >= 12) {
            settings.notices.add("workspace", "12 workspaces saved already · right-click one to delete it", false);
            KothUiSounds.reject();
            return;
        }
        boolean replaced = all.containsKey(name);
        all.remove(name);
        all.put(name, captureWorkspace());
        workspaceName = "";
        edit = null;
        settings.save();
        settings.notices.add("workspace", (replaced ? "Workspace updated: " : "Workspace saved: ") + name, true);
        KothUiSounds.sparkle();
    }

    private void deleteWorkspace(String name) {
        var all = settings.preferences.dropdownWorkspaces;
        var removed = all.remove(name);
        if (removed == null) return;
        settings.save();
        remember("Delete workspace " + name, "", null, () -> { all.put(name, removed); settings.save(); },
            () -> { all.remove(name); settings.save(); });
        settings.notices.add("workspace", "Deleted " + name + " · Ctrl+Z brings it back", false);
        KothUiSounds.panelClose();
    }

    private void loadWorkspace(String name, KothSettings.DropdownWorkspace ws, boolean builtIn) {
        var before = captureWorkspace();
        applyWorkspace(ws, builtIn);
        remember("Workspace " + name, "", null, () -> applyWorkspace(before, false), () -> applyWorkspace(ws, builtIn));
        settings.notices.add("workspace", "Workspace: " + name + " · Ctrl+Z goes back", true);
        KothUiSounds.whoosh();
    }

    /** Opens the workspace's panels, puts them where it says and sets its options. */
    private void applyWorkspace(KothSettings.DropdownWorkspace ws, boolean freshLayout) {
        var prefs = settings.preferences;
        prefs.dropdownSelectorMode = "Single".equals(ws.selectorMode) ? "Single" : "Multi";
        setSettingsStyle("Slide-In".equals(ws.settingsStyle) ? "Slide-In" : "Inline");
        boolean custom = "Custom".equals(ws.layout);
        for (var entry : ws.columns.entrySet()) {
            var state = layout.persisted(entry.getKey());
            var saved = entry.getValue();
            state.collapsed = saved.collapsed;
            state.locked = saved.locked;
            state.sort = saved.sort == null ? "Default" : saved.sort;
            if (custom) {
                state.x = saved.x;
                state.y = saved.y;
            }
        }
        if (custom) prefs.dropdownLayout = "Custom";
        layout.setPanelOpen(DropdownLayout.SMART_FAVORITES, ws.favorites);
        layout.setPanelOpen(DropdownLayout.SMART_ACTIVE, ws.active);
        layout.setPanelOpen(DropdownLayout.SMART_LOADOUTS, ws.loadouts);
        for (String category : catalog.categories()) layout.setPanelOpen(category, ws.openPanels.contains(category));
        int colW = Math.clamp(prefs.dropdownColumnWidth, 200, 320);
        if (custom) {
            for (var col : layout.columns()) {
                var saved = ws.columns.get(col.key);
                if (saved != null && saved.x >= 0 && saved.y >= 0) {
                    col.targetX = saved.x;
                    col.targetY = saved.y;
                }
            }
            layout.clampAllToViewport(screenWidth, screenHeight, colW);
        } else {
            String preset = DropdownLayout.LAYOUT_PRESETS.contains(ws.layout) ? ws.layout : "Grid";
            layout.applyLayout(preset, screenWidth, screenHeight, colW, Math.clamp(prefs.dropdownMaxHeight, 240, 960), false, freshLayout);
        }
        lastSweepAt = System.nanoTime();
        settings.save();
    }

    // -------------------------------------------------------------------------
    // Input Handling: Mouse, Drag, Scroll, Keyboard
    // -------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(Click event, boolean twice) {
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
        themeChannel.pointer(mouseX, mouseY);

        // Mouse 4 ("back"): out of slide-in settings.
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_4 && !shortcutSheet && !quickSwitch && popup == null
            && activePopover == DockPopover.NONE && slideBackAny()) return true;

        if (!quickSwitch && !commandBarOpen) {
            if (edit != null && edit.commitOnBlur) edit.accept.run();
            edit = null;
        }

        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && peekAmount < .5 && !quickSwitch && !commandBarOpen && !shortcutSheet
            && grabShowcase(mouseX, mouseY, twice)) return true;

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
                boolean overlay = popup != null || quickSwitch || colorPicker != null || radial != null || activePopover != DockPopover.NONE
                    || commandBarOpen || shortcutSheet;
                if (!overlay && hit.area.w * hit.area.h < screenWidth * screenHeight / 8) {
                    pressBox = hit.area;
                    pressTime = System.nanoTime();
                }
                action.run();
                if (KothUiSounds.playedCount() == sounds) KothUiSounds.click();
                if (drag == null && rangeDrag == null && colorDrag == null && draggingCol == null) settings.save();
                return true;
            }
        }

        if (radial != null) { radial = null; return true; }
        if (commandBarOpen) { closeCommandBar(); return true; }
        if (activePopover != DockPopover.NONE) { activePopover = DockPopover.NONE; return true; }
        if (popup != null) { popup = null; return true; }
        if (colorPicker != null) { closeColorPicker(); return true; }
        if (quickSwitch) { closeQuickSwitch(); return true; }

        // Empty-canvas right-click opens Radial Quick-Action Ring
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            openRadialMenu(mouseX, mouseY);
            return true;
        }
        // Empty-canvas left-click clears multi-select if active
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && !multiSelected.isEmpty()) {
            multiSelected.clear();
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click event, double dx, double dy) {
        double lx = event.x() / unitX;
        double ly = event.y() / unitY;
        if (showcaseDragging && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            moveShowcase(lx, ly);
            return true;
        }

        if (colorDrag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            colorDrag.set(colorPicker, lx, ly);
            return true;
        }
        if (rangeDrag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            rangeDrag.set(lx);
            return true;
        }
        if (drag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            drag.set(lx);
            return true;
        }
        if (resizingColWidth && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int nextW = Math.clamp(resizeStartWidth + (int) Math.round(lx - resizeStartX), 200, 320);
            if (nextW != settings.preferences.dropdownColumnWidth) {
                settings.preferences.dropdownColumnWidth = nextW;
                KothUiSounds.sliderDetent((nextW - 200) / 120f);
            }
            return true;
        }
        if (draggingCol != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            double rawX = lx - colDragOffsetX;
            double rawY = ly - colDragOffsetY;
            if (!colDraggedMoved && Math.hypot(rawX - colDragStartX, rawY - colDragStartY) > 4.0) {
                colDraggedMoved = true;
            }
            if (colDraggedMoved) {
                boolean bypassSnap = client.getWindow() != null
                    && (InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_LEFT_ALT)
                        || InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_RIGHT_ALT));
                int colW = Math.clamp(settings.preferences.dropdownColumnWidth, 200, 320);
                var snapped = layout.snap(draggingCol, rawX, rawY, colW, screenWidth, screenHeight, bypassSnap);
                boolean hasV = snapped.guides().stream().anyMatch(DropdownLayout.GuideLine::vertical);
                boolean hasH = snapped.guides().stream().anyMatch(g -> !g.vertical());
                if ((hasV && !draggingCol.snappedX) || (hasH && !draggingCol.snappedY)) {
                    KothUiSounds.snapLock();
                    draggingCol.lastSnapFlash = System.nanoTime();
                }
                draggingCol.snappedX = hasV;
                draggingCol.snappedY = hasH;
                draggingCol.targetX = snapped.x();
                draggingCol.targetY = snapped.y();
                snapGuides = snapped.guides();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(Click event) {
        double lx = event.x() / unitX;
        double ly = event.y() / unitY;
        if (showcaseDragging && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dropShowcase();
            return true;
        }

        if (radial != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (radial.hovered >= 0 && System.nanoTime() - radial.opened > 140_000_000L) {
                executeRadial(radial.hovered);
                return true;
            }
        }
        if (colorDrag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            colorDrag.set(colorPicker, lx, ly);
            colorPicker.commit();
            colorDrag = null;
            peekOwnerColumn = null;
            peekOwnerModule = null;
            settings.save();
            return true;
        }
        if (rangeDrag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            rangeDrag = null;
            peekOwnerColumn = null;
            peekOwnerModule = null;
            settings.save();
            return true;
        }
        if (drag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            drag = null;
            peekOwnerColumn = null;
            peekOwnerModule = null;
            settings.save();
            return true;
        }
        if (resizingColWidth && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            resizingColWidth = false;
            settings.save();
            return true;
        }
        if (draggingCol != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            var col = draggingCol;
            col.snappedX = false;
            col.snappedY = false;
            draggingCol = null;
            snapGuides = List.of();
            if (colDraggedMoved) {
                settings.preferences.dropdownLayout = "Custom";
                var st = layout.persisted(col.key);
                st.x = (float) col.targetX;
                st.y = (float) col.targetY;
                double sx = colDragStartX, sy = colDragStartY;
                double ex = col.targetX, ey = col.targetY;
                remember("Move " + col.title, "", null, () -> {
                    col.targetX = sx; col.targetY = sy;
                    var s = layout.persisted(col.key); s.x = (float) sx; s.y = (float) sy;
                }, () -> {
                    col.targetX = ex; col.targetY = ey;
                    var s = layout.persisted(col.key); s.x = (float) ex; s.y = (float) ey;
                });
                settings.save();
            } else {
                long now = System.nanoTime();
                if (col.key.equals(lastHeaderClickKey) && now - lastHeaderClickTime < 340_000_000L) {
                    expandedRows.removeIf(k -> k.startsWith(col.key + "::"));
                    layout.persisted(col.key).collapsed = false;
                    lastHeaderClickKey = null;
                    KothUiSounds.panelClose();
                } else {
                    toggleColumnCollapse(col);
                    lastHeaderClickKey = col.key;
                    lastHeaderClickTime = now;
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        double lx = x / unitX, ly = y / unitY;
        double wheelPixels = -vertical * 36;
        if (wheelPixels != 0 && Math.signum(wheelPixels) != Math.signum(wheelRemainder)) wheelRemainder = 0;
        wheelRemainder += wheelPixels;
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
        if (shortcutSheet) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER
                || key == GLFW.GLFW_KEY_SLASH) closeShortcutSheet();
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
        if (commandBarOpen) {
            if (key == GLFW.GLFW_KEY_TAB) {
                String ac = effects.autocomplete(commandText, catalog, settings);
                if (!ac.isEmpty() && !commandText.isEmpty() && ac.toLowerCase(Locale.ROOT).startsWith(commandText.toLowerCase(Locale.ROOT))) {
                    commandText = ac;
                    if (edit != null) edit.text = ac;
                    KothUiSounds.click();
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
                commandText = effects.historyStep(key == GLFW.GLFW_KEY_UP ? -1 : 1, commandText);
                if (edit != null) edit.text = commandText;
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                closeCommandBar();
                return true;
            }
        }
        if (quickSwitch && (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP)) {
            int size = quickResults().size();
            if (size > 0) switchFocus = Math.floorMod(switchFocus + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1), size);
            KothUiSounds.hover();
            return true;
        }

        boolean control = (event.modifiers() & dev.koth.render.KothPlatform.SHORTCUT) != 0;
        boolean shift = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (event.modifiers() & GLFW.GLFW_MOD_ALT) != 0;

        // Alt + 1 / 2 / 3 instant config hot-slot switching!
        if (alt && !commandBarOpen && key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_3) {
            int slot = key - GLFW.GLFW_KEY_1;
            var names = new ArrayList<>(settings.preferences.profiles.keySet());
            if (slot < names.size()) {
                loadConfigFromSwitch(names.get(slot));
                lastSweepAt = System.nanoTime();
                KothUiSounds.sparkle();
            } else {
                settings.notices.add("hotslot", "No config in slot " + (slot + 1) + " yet", false);
                KothUiSounds.reject();
            }
            return true;
        }

        // Arrow-key navigation directly through matched search modules!
        if (!search.isBlank() && !quickSwitch && !commandBarOpen && !searchMatches.isEmpty()) {
            if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
                searchFocusIdx = Math.floorMod(searchFocusIdx + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1), searchMatches.size());
                KothUiSounds.hover();
                return true;
            }
            if (key == GLFW.GLFW_KEY_RIGHT && edit == null) {
                var target = focusedSearchEntry();
                if (target != null && !isRowExpanded(target.getKey(), target.getValue().name())) {
                    toggleRowExpand(target.getKey(), target.getValue());
                    return true;
                }
            }
            if (key == GLFW.GLFW_KEY_LEFT && edit == null) {
                var target = focusedSearchEntry();
                if (target != null && isRowExpanded(target.getKey(), target.getValue().name())) {
                    toggleRowExpand(target.getKey(), target.getValue());
                    return true;
                }
            }
        }

        if (control && key == GLFW.GLFW_KEY_TAB) {
            switchToDashboard(null);
            return true;
        }
        // Shift + / is "?": the shortcut sheet opens from charTyped, so it must not start a search here.
        if (shift && !control && key == GLFW.GLFW_KEY_SLASH && edit == null && !quickSwitch && !commandBarOpen) return true;
        if ((control && key == GLFW.GLFW_KEY_F) || (edit == null && !quickSwitch && !commandBarOpen && key == GLFW.GLFW_KEY_SLASH)) {
            focusSearchField();
            return true;
        }
        if (control && edit == null && !quickSwitch && colorPicker == null && (key == GLFW.GLFW_KEY_Y || key == GLFW.GLFW_KEY_Z && shift)) {
            redoLast();
            return true;
        }
        if (control && key == GLFW.GLFW_KEY_Z && edit == null && !quickSwitch && colorPicker == null) {
            undoLast();
            return true;
        }
        if (control && key == settings.preferences.quickKey.charAt(0)) {
            openQuickSwitch();
            return true;
        }

        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (draggingCol != null) {
                draggingCol.targetX = colDragStartX;
                draggingCol.targetY = colDragStartY;
                draggingCol = null;
                snapGuides = List.of();
                return true;
            }
            if (manualPeek) { manualPeek = false; return true; }
            if (radial != null) { radial = null; return true; }
            if (commandBarOpen) { closeCommandBar(); return true; }
            if (activePopover != DockPopover.NONE) { activePopover = DockPopover.NONE; return true; }
            if (quickSwitch) { closeQuickSwitch(); return true; }
            if (colorPicker != null) { closeColorPicker(); return true; }
            if (edit != null) { edit = null; return true; }
            if (slideBackAny()) return true;
            if (!multiSelected.isEmpty()) { multiSelected.clear(); return true; }
            if (!search.isEmpty()) { search = ""; return true; }
            close();
            return true;
        }

        if (edit == null) {
            if (!quickSwitch && frameTime - opened > 200_000_000L && isGuiToggleKey(event)) {
                close();
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.offsetByCodePoints(search.length(), -1));
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE && slideBackAny()) return true;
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
        String ch = event.asString();
        if (shortcutSheet) return true;
        if (ch.equals("?") && edit == null && !quickSwitch && !commandBarOpen && keyCapture == null) {
            openShortcutSheet();
            return true;
        }
        // Pressing ":" anywhere opens the instant KOTH Mini Command Terminal!
        if (edit == null && !quickSwitch && !commandBarOpen && keyCapture == null && colorPicker == null && radial == null) {
            if (ch.equals(":")) {
                toggleCommandBar();
                return true;
            }
            if (!ch.equals(" ")) {
                focusSearchField();
                edit.set(edit.text + ch);
                return true;
            }
            return false;
        }
        if (edit == null || edit.text.length() >= edit.limit) return false;
        edit.set(edit.text + ch);
        return true;
    }

    private void focusSearchField() {
        edit = new Edit("dd-search", null, search, next -> search = next, () -> {
            if (topSearchMatch != null && KothRuntimeModules.implemented(topSearchMatch.name())) {
                toggleModule(topSearchMatch.name(), enabled(topSearchMatch.name()));
            }
        });
    }

    @Override
    public void removed() {
        if (colorPicker != null) closeColorPicker();
        settings.save();
        if (skyPreview != null) skyPreview.close();
        closeShowcase();
        super.removed();
    }

    @Override protected float glassOpacity() { return settings.preferences.translucent ? settings.preferences.dropdownGlassOpacity / 100f : 1f; }
    @Override protected void restartCatalog() {}

    @Override protected void showPopup(Box origin, List<String> options, Consumer<String> select) {
        showPopup(origin, null, options, select);
    }

    @Override protected void showPopup(Box origin, String current, List<String> options, Consumer<String> select) {
        if (!options.isEmpty()) {
            activePopover = DockPopover.NONE;
            radial = null;
            popup = new Popup(origin, current, options, select);
        }
    }

    @Override protected void onSettingHovered(String label, String description) {
        frameSettingTitle = label;
        frameSettingDesc = description;
    }

    private boolean isGuiToggleKey(KeyInput event) {
        if (client == null || client.options == null) return false;
        for (var binding : client.options.allKeys) {
            String id = binding.getId();
            if ((id.equals("key.kothclient.open") || id.equals("key.kothclient.open_alternate") || id.equals("key.kothclient.open_dropdown"))
                    && binding.matchesKey(event)) {
                return true;
            }
        }
        return false;
    }

    private static double easeOutBack(double t) {
        t = Math.clamp(t, 0, 1);
        double c = 1.25, u = t - 1;
        return 1 + (c + 1) * u * u * u + c * u * u;
    }
}
