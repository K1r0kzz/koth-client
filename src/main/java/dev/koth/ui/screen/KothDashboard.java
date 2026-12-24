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
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

/** Dashboard screen: frame, sidebar, navigation, popups and input handling. */
public final class KothDashboard extends DashboardHudEditor {
    public KothDashboard(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
    }

    /** Opens a page directly (used by the dev screenshot hook). */
    public void showPage(String page) { openView(page); }

    public void focusModule(String name) {
        catalog.modules().stream().filter(entry -> entry.name().equals(name)).findFirst().ifPresent(this::openCardOptions);
    }

    /** Close plays a short fade/slide out first (180 ms); a second close request closes at once. */
    @Override public void close() {
        if (settings.preferences.motion && closingStarted == 0) { closingStarted = System.nanoTime(); return; }
        finishClose();
    }

    /** Shown as the World GUI panel (DashboardHologram) instead of as a screen. */
    private boolean hologram;

    public void markHologram() { hologram = true; }

    private void finishClose() {
        if (hologram) dev.koth.ui.world.DashboardHologram.closed(this);
        else client.setScreen(parentScreen);
    }

    /** The World GUI sends keys here only while the dashboard waits for text or a key. */
    public boolean wantsKeyboard() {
        return edit != null || keyCapture != null || quickSwitch;
    }

    /** Whether a World GUI click at this point (GUI-scaled) belongs to the dashboard rather than the game. */
    public boolean hologramOwns(double x, double y) {
        if (popup != null || quickSwitch || shortcutSheet || keyCapture != null || hudFullscreen || colorPicker != null) return true;
        Box frame = dashboardFrame;
        if (frame == null) return false;
        double ux = x / unitX, uy = y / unitY;
        return ux >= frame.x - 6 && ux <= frame.right() + 6 && uy >= frame.y - 6 && uy <= frame.bottom() + 6;
    }
    /** The dashboard window's edges as fractions of the picture (left, top, right, bottom), or null before it is drawn. */
    public float[] hologramFrame() {
        Box frame = dashboardFrame;
        if (frame == null || screenWidth <= 0 || screenHeight <= 0) return null;
        return new float[] {(float)frame.x / screenWidth, (float)frame.y / screenHeight,
            (float)frame.right() / screenWidth, (float)frame.bottom() / screenHeight};
    }

    private long closingStarted;
    /** Set when the view or category changes: the content area fades in over it. */
    private long contentChanged;
    private static final double OPEN_MS = 320, CLOSE_MS = 180;

    /** How visible the dashboard is: eases in after opening and out while closing. */
    private float windowVisibility() {
        if (!settings.preferences.motion) return 1;
        double in = Math.clamp((frameTime - opened) / (OPEN_MS * 1_000_000.0), 0, 1);
        double appear = 1 - Math.pow(1 - in, 3);
        if (closingStarted == 0) return (float)appear;
        double out = Math.clamp((frameTime - closingStarted) / (CLOSE_MS * 1_000_000.0), 0, 1);
        return (float)(appear * (1 - out * out));
    }

    /** Outside a world the dashboard sits on the menu wallpaper instead of a black screen. */
    @Override public void renderBackground(DrawContext g, int x, int y, float delta) {
        if (client != null && client.world == null && dev.koth.ui.menu.KothMenus.styled()) dev.koth.ui.menu.KothMenus.background(g, width, height);
    }

    @Override
    public void render(DrawContext g, int x, int y, float delta) {
        KothUiProfiler.frameStarted();
        graphics = g;
        frameTime = System.nanoTime();
        frameHoveredModule = null;
        frameHoveredWarning = null;
        frameConflictNote = null;
        settingsOpened.values().removeIf(start -> frameTime - start >= 450_000_000L);
        switchChanged.values().removeIf(start -> frameTime - start >= 290_000_000L);
        typography.family(settings.preferences.uiFont);
        typography.beginFrame();
        paint.beginFrame();
        hits.clear();
        scrollers.clear();
        hitClip = null;
        // Laid out for 1080p and scaled with the window, so it looks the same at any resolution and GUI scale.
        int fbW = Math.max(1, client.getWindow().getFramebufferWidth()), fbH = Math.max(1, client.getWindow().getFramebufferHeight());
        float ui = dev.koth.ui.KothUiScale.resolution(fbW, fbH);
        screenWidth = Math.max(320, Math.round(fbW / ui));
        screenHeight = Math.max(screenWidth <= 680 ? 320 : 220, Math.round(fbH / ui));
        unitX = (float)width / screenWidth;
        unitY = (float)height / screenHeight;
        mouseX = (int)(x / unitX);
        mouseY = (int)(y / unitY);
        applyThemeLook(dev.koth.ui.theme.KothThemeEngine.DASHBOARD, settings.preferences.dashboardTheme, settings.accent(),
            0xFF19141D, 0xFF70465C, 0xFF564355);
        if (closingStarted != 0 && frameTime - closingStarted >= CLOSE_MS * 1_000_000.0) { finishClose(); return; }
        float visibility = windowVisibility();
        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.scale(unitX, unitY);
            // Dim the world behind the window, then let the window rise into place.
            if (visibility > 0.01f && !hologram) fill(0, 0, screenWidth, screenHeight, alpha(0xFF000000, .30f * visibility));
            if (visibility < 1) pose.translate(0, (float)(18 * (1 - visibility)));
            hudStage = null;
            frameHoveredWarning = null;
        frameConflictNote = null;
            dashboardFrame = null;
            if (hudFullscreen) {
                fill(0, 0, screenWidth, screenHeight, base);
                drawHudPreview(new Box(12, 12, screenWidth - 24, screenHeight - 59));
            } else {
                drawDashboard();
            }
            if (visibility < 1 && dashboardFrame != null) {
                Box frame = dashboardFrame;
                paint.fadingPanel(graphics, frame.x, frame.y, frame.w, frame.h, 13, windowTone, 0, Math.round(255 * (1 - visibility)));
            }
            drawPress();
            drawModuleTooltip();
            // Shift+Click selection: the bulk bar rises along the bottom of the window.
            float bulk = (float)ease(rowHover, "bulk-bar", multiSelected.isEmpty() || !view.equals("Modules") ? 0 : 1, 18);
            if (bulk > .02f && dashboardFrame != null && !hudFullscreen) drawBulkActionBar(bulk, dashboardFrame, false);
            drawPopup();
            playHoverSound();
            // Theme changes: every colour morphs; the chosen effect (ripple, sweep or wash) plays over the window.
            drawThemeTransition(dashboardFrame);
            double elapsed = (frameTime - opened) / 1_000_000.0;
            if (settings.preferences.motion && elapsed < introLength()) drawWelcome(elapsed);
        } finally {
            pose.popMatrix();
        }
        settings.notices.draw(g);
        KothUiProfiler.frameFinished();
    }

    /** Average colour of the window background, for fades that must match it. */
    protected int windowTone = OBSIDIAN;

    /** Flat obsidian, or the two-colour gradient from the Themes page (mixed into obsidian so text stays readable). */
    protected void drawWindowBackground(Box window) {
        var prefs = settings.preferences;
        if (!prefs.gradientWindow) {
            windowTone = OBSIDIAN;
            plate(window, 13, OBSIDIAN, OBSIDIAN, 0);
            return;
        }
        int dark = 0xFF0C0B0F;
        int from = prefs.gradientStart != 0 ? mix(dark, prefs.gradientStart, .62f) : mix(dark, mix(ambient, accent, .35f), .55f);
        int to = prefs.gradientEnd != 0 ? mix(dark, prefs.gradientEnd, .62f) : mix(dark, base, .8f);
        from = alpha(from, (OBSIDIAN >>> 24) / 255f);
        to = alpha(to, (OBSIDIAN >>> 24) / 255f);
        int angle = switch (prefs.gradientDirection) {
            case "Vertical" -> 180;
            case "Horizontal" -> 90;
            case "Reverse diagonal" -> 225;
            default -> 135;
        };
        windowTone = mix(from, to, .5f);
        // A gradient window is one large texture: during a theme morph it follows in a few steps, not every frame.
        if (themeChannel.morphing()) {
            float progress = themeChannel.progress();
            if (gradientStep < 0 || progress < gradientStep || progress - gradientStep >= .2f) {
                gradientStep = progress;
                gradientFrom = from;
                gradientTo = to;
            }
            from = gradientFrom;
            to = gradientTo;
        } else {
            gradientStep = -1;
        }
        paint.panel(graphics, window.x, window.y, window.w, window.h, 13, from, to, 0, angle);
    }

    private float gradientStep = -1;
    private int gradientFrom, gradientTo;

    protected void drawDashboard() {
        var prefs = settings.preferences;
        boolean narrow = screenWidth <= 680;
        // Top navigation is the narrow-screen layout; Left and Right keep the sidebar on that side (Themes page).
        boolean compact = narrow || "Top".equals(prefs.sidebarSide);
        boolean rightSide = !compact && "Right".equals(prefs.sidebarSide);
        int w = Math.min(1320, (int)Math.round(screenWidth * (narrow ? .94 : .89)));
        int h = Math.min(screenHeight - PANEL_MARGIN * 2,
            Math.clamp((int)Math.round(screenHeight * .68), 350, 720));
        // A visual module slides a showcase out to the right; the window moves left to make room.
        KothCatalog.Entry showcase = narrow ? null : showcaseModule();
        if (showcase != null) showcaseEntry = showcase;
        double seconds = Math.clamp((frameTime - showcaseFrame) / 1_000_000_000.0, 0, .05);
        showcaseFrame = frameTime;
        double target = showcase != null ? 1 : 0;
        showcaseSplit += (target - showcaseSplit) * (prefs.motion ? -Math.expm1(-20 * seconds) : 1);
        if (Math.abs(target - showcaseSplit) < .002) showcaseSplit = target;
        int showcaseW = narrow ? 0 : prefs.showcaseCollapsed ? SHOWCASE_TAB : Math.min(330, Math.max(250, (int)(screenWidth * .22)));
        if (showcaseSplit > 0) w = Math.min(w, screenWidth - PANEL_MARGIN * 2 - showcaseW - 14);
        Box window = new Box(panelOffset(screenWidth - w, prefs.dashboardX),
            panelOffset(screenHeight - h, prefs.dashboardY), w, h);
        if (showcaseSplit > 0) {
            int shift = (int)Math.round((showcaseW + 14) / 2.0 * showcaseSplit);
            int x = Math.clamp(window.x - shift, PANEL_MARGIN, Math.max(PANEL_MARGIN, screenWidth - PANEL_MARGIN - w - (int)Math.round((showcaseW + 14) * showcaseSplit)));
            window = new Box(x, window.y, w, h);
        }
        dashboardFrame = window;
        int side = compact ? 0 : 176;
        drawWindowBackground(window);
        clip(window);
        // No decoration behind the content: no cursor light, no shooting stars. The window is a quiet surface.
        if (compact) drawCompactNavigation(window);
        else {
            drawSidebar(new Box(rightSide ? window.right() - side - 1 : window.x + 1, window.y + 1, side, window.h - 2));
        }

        int bodyX = window.x + (rightSide ? 0 : side) + 1;
        int bodyW = (rightSide ? window.right() - side - 1 : window.right()) - bodyX - 1;
        int top = window.y + (compact ? 103 : 1);
        int bodyY = top + 53;
        int bodyH = window.bottom() - bodyY - 30;
        drawTopbar(new Box(bodyX, top, bodyW, 53));
        int padding = compact ? 15 : 21;
        Box content = new Box(bodyX + padding, bodyY + 19, bodyW - padding - 17, Math.max(0, bodyH - 34));
        if (view.equals("Modules")) drawModules(content);
        else drawAuxiliary(content);
        // Switching view or category: the new content fades in from the window colour and rises 6 px.
        if (settings.preferences.motion && contentChanged != 0) {
            double shown = progress(contentChanged, 240);
            if (shown < 1) paint.fadingPanel(graphics, content.x - 4, content.y - 4, content.w + 8, content.h + 8, 0, windowTone, 0, (int)Math.round(255 * (1 - shown)));
            else contentChanged = 0;
        }
        // Zero clutter: no snowfall over the modules; the footer is a flat strip.
        fill(bodyX, window.bottom() - 29, bodyW - 12, 28, CHROME);
        fill(bodyX, window.bottom() - 29, bodyW, 1, line);
        int active = 0;
        for (var item : catalog.modules()) if (enabled(item.name())) active++;
        right(active + (active == 1 ? " module enabled" : " modules enabled"), window.right() - 19, window.bottom() - 19, 10, MUTED);
        unclip();
        plate(window, 13, 0, 0, line);
        // Drawn last: while the preview player is drawn, a switched-off module may answer "enabled"
        // (KothShowcaseForce), and nothing after this reads module state in this frame.
        if (showcaseSplit > .01 && showcaseEntry != null) {
            int reveal = (int)Math.round((showcaseW + 14) * showcaseSplit);
            Box slot = new Box(window.right(), window.y, reveal, h);
            Box outer = hitClip;
            clip(slot);
            drawShowcase(showcaseEntry, new Box(window.right() + 14 - (int)Math.round(24 * (1 - showcaseSplit)), window.y, showcaseW, h));
            unclip();
            hitClip = outer;
        }
    }

    protected void dragHandle(Box handle) {
        if (handle.w <= 0 || handle.h <= 0) return;
        if (popup == null && !quickSwitch && (handle.has(mouseX, mouseY) || panelDrag != null)) {
            graphics.setCursor(StandardCursors.RESIZE_ALL);
        }
        tap(handle, () -> {
            Box panel = dashboardFrame;
            var prefs = settings.preferences;
            panelDrag = new PanelDrag(mouseX - panel.x, mouseY - panel.y, prefs.dashboardX, prefs.dashboardY);
        }, null);
    }

    protected void movePanel(double x, double y) {
        Box panel = dashboardFrame;
        if (panel == null) return;
        int travelX = screenWidth - panel.w - PANEL_MARGIN * 2;
        int travelY = screenHeight - panel.h - PANEL_MARGIN * 2;
        if (travelX > 0) settings.preferences.dashboardX = (float)Math.clamp((x - panelDrag.x - PANEL_MARGIN) / travelX, 0, 1);
        if (travelY > 0) settings.preferences.dashboardY = (float)Math.clamp((y - panelDrag.y - PANEL_MARGIN) / travelY, 0, 1);
    }

    protected void drawSnow(Box canvas) {
        if (canvas.w < 24 || canvas.h < 24 || dev.koth.ui.KothFpsGuard.throttled()) return;
        double elapsed = (frameTime - snowfallStarted) / 1_000_000_000.0;
        int count = Math.clamp(canvas.w * canvas.h / 10_000, 12, SNOWFLAKES.length);
        int width = canvas.w - 16, height = canvas.h - 16;
        for (int i = 0; i < count; i++) {
            var flake = SNOWFLAKES[i];
            double age = elapsed - flake.delay;
            if (age < 0) continue;
            double fallTime = height / flake.speed;
            double cycle = age % (fallTime + .45 + flake.delay * .24);
            if (cycle >= fallTime) continue;
            double travel = cycle * flake.speed;
            double horizontal = flake.x * width + flake.drift * Math.sin(flake.phase + age * .62);
            int x = canvas.x + 8 + Math.clamp((int)horizontal, 0, width - 1);
            int y = canvas.y + 8 + (int)travel;
            double fade = Math.min(1, Math.min(travel, height - travel) / 18);
            float opacity = (float)(fade * flake.opacity);
            fill(x, y, flake.size, flake.size, alpha(0xFFF4FAFF, opacity));
        }
    }

    protected void drawCompactNavigation(Box window) {
        paint.panel(graphics, window.x + 1, window.y + 1, window.w - 2, 102, 12, glassSurface(), base, 0, 130);
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, window.x + 14, window.y + 8, 0, 0, 30, 30, 128, 128, 128, 128);
        dev.koth.ui.KothFestiveLogo.hat(graphics, window.x + 14, window.y + 8, 30, 1);
        text("KOTH", window.x + 52, window.y + 10, 22, INK, true);
        dragHandle(new Box(window.x + 1, window.y + 1, window.w - 2, 38));
        toolStrip(new Box(window.x + 14, window.y + 41, window.w - 28, 27), VIEWS, view, true);
        List<String> categories = new ArrayList<>();
        categories.add("All modules");
        categories.addAll(catalog.categories());
        toolStrip(new Box(window.x + 14, window.y + 71, window.w - 28, 27), categories,
            view.equals("Modules") ? category : "", false);
    }

    protected void toolStrip(Box box, List<String> labels, String selected, boolean tools) {
        int total = labels.stream().mapToInt(label -> textWidth(label, 11, false) + 23).sum() - 4;
        int max = Math.max(0, total - box.w);
        int offset = Math.clamp(tools ? compactViews : compactCategories, 0, max);
        if (max > 0) scrollers.add(new Scroll(box, amount -> {
            if (tools) compactViews = Math.clamp(offset + amount, 0, max);
            else compactCategories = Math.clamp(offset + amount, 0, max);
        }));
        Box outer = hitClip;
        clip(box);
        int x = box.x - offset;
        for (String label : labels) {
            int width = textWidth(label, 11, false) + 19;
            button(new Box(x, box.y, width, box.h), label, label.equals(selected),
                () -> { if (tools) openView(label); else selectCategory(label); });
            x += width + 4;
        }
        unclip();
        hitClip = outer;
    }

    protected float glassOpacity() {
        return settings.preferences.translucent ? settings.preferences.glassOpacity / 100f : 1;
    }

    protected int glassSurface() { return alpha(surface, glassOpacity()); }

    protected void drawSidebar(Box side) {
        // Same obsidian material as the rest of the window; only a hairline separates the sidebar.
        fill(side.right() - 1, side.y + 10, 1, side.h - 20, HAIRLINE);
        boolean editing = profileEditing != null;
        int contentHeight = 76 + VIEWS.size() * 30 + 40 + (catalog.categories().size() + 1) * 28 + 12 + 104 + (editing ? 40 : 0);
        int maxScroll = Math.max(0, contentHeight - side.h);
        railScroll = Math.clamp(railScroll, 0, maxScroll);
        if (maxScroll > 0) scrollers.add(new Scroll(side, amount -> railScroll = Math.clamp(railScroll + amount, 0, maxScroll)));
        Box outer = hitClip;
        clip(side);
        int x = side.x + 10;
        int width = side.w - 21 - (maxScroll > 0 ? 8 : 0);
        int railOffset = railMotion.offset(railScroll, maxScroll, frameTime, settings.preferences.motion);
        int top = side.y - railOffset;
        drawSidebarAmbience(side);
        drawWordmark(x, top, width);
        dragHandle(new Box(x, top + 10, width, 58));

        // Lay the rails out first so the selection indicator can glide to the chosen one.
        record Rail(Box box, String label, int icon, boolean selected, String count, Runnable action) {}
        List<Rail> rails = new ArrayList<>();
        int cursor = top + 76;
        for (int i = 0; i < VIEWS.size(); i++) {
            String target = VIEWS.get(i);
            rails.add(new Rail(new Box(x, cursor, width, 28), target, i, view.equals(target), "", () -> openView(target)));
            cursor += 30;
        }
        int categoriesTop = cursor;
        cursor += 40;
        rails.add(new Rail(new Box(x, cursor, width, 26), "All", 0, view.equals("Modules") && category.equals("All modules"),
            catalog.modules().stream().filter(item -> enabled(item.name())).count() + "/" + catalog.modules().size(),
            () -> selectCategory("All modules")));
        cursor += 28;
        for (String name : catalog.categories()) {
            long count = catalog.modules().stream().filter(item -> item.category().equals(name)).count();
            long on = catalog.modules().stream().filter(item -> item.category().equals(name) && enabled(item.name())).count();
            rails.add(new Rail(new Box(x, cursor, width, 26), name, 8, view.equals("Modules") && category.equals(name),
                on + "/" + count, () -> selectCategory(name)));
            cursor += 28;
        }
        Rail chosen = rails.stream().filter(Rail::selected).findFirst().orElse(null);
        if (chosen != null) {
            // Positions are kept relative to the rail list so scrolling the sidebar doesn't animate them.
            double y = glide("rail.y", chosen.box.y - top, 20) + top;
            drawRailIndicator(new Box(x, (int)Math.round(y), width, chosen.box.h));
        }
        fill(x + 4, categoriesTop + 7, width - 8, 1, HAIRLINE);
        drawTracked("CATEGORIES", x + 8, categoriesTop + 20, 9, MUTED, 2);
        for (Rail rail : rails) sideRail(rail.box, rail.label, rail.icon, rail.selected, rail.count, rail.action);

        int footer = Math.max(cursor + 12, top + side.h - 104 - (editing ? 40 : 0));
        fill(x + 4, footer, width - 8, 1, HAIRLINE);
        sideRail(new Box(x, footer + 8, width, 30), "Quick switch", 7, false, "Ctrl " + settings.preferences.quickKey, this::openSwitch);
        int cardY = footer + 48;
        if (editing) {
            drawProfileEditor(new Box(x, cardY, width, 32));
            cardY += 40;
        }
        drawProfileCard(new Box(x, cardY, width, 46));
        if (maxScroll > 0) {
            int track = side.h - 14;
            int thumb = Math.max(16, track * side.h / contentHeight);
            int thumbY = side.y + 7 + (track - thumb) * railOffset / maxScroll;
            // Quiet until the rail is under the pointer, so it does not read as a stray line.
            int thumbColor = side.has(mouseX, mouseY) ? 0x55FFFFFF : 0x1AFFFFFF;
            plate(new Box(side.right() - 7, thumbY, 4, thumb), 2, thumbColor, thumbColor, 0);
        }
        unclip();
        hitClip = outer;
    }

    /**
     * Shooting stars crossing the window diagonally behind the content, plus a meteor shower: every few
     * seconds a burst of brighter, faster meteors. Each tail is ONE rotated gradient quad (it used to be
     * dozens of 1 px quads), so the whole sky costs about 3 quads per star.
     */
    protected void drawShootingStars(Box window) {
        if (!settings.preferences.motion) return;
        double t = (frameTime - opened) / 1_000_000_000.0;
        int unit = Math.max(1, Math.round(screenWidth / 900f));
        double angle = Math.toRadians(24);
        double dx = Math.cos(angle), dy = Math.sin(angle);
        double path = window.w / dx * .62 + 220 * unit;
        int tint = mix(0xFFFFFFFF, accent, .22f);
        for (int i = 0; i < 18; i++) {
            double r1 = fract(Math.sin(i * 12.9898) * 43758.5453), r2 = fract(Math.sin(i * 78.233) * 12345.678);
            double r3 = fract(Math.sin(i * 39.425) * 24634.6345), r4 = fract(Math.sin(i * 93.989) * 56789.123);
            double speed = (55 + 75 * r1) * unit;
            double travel = (t * speed + r2 * path) % path;
            double startX = window.x - 160 * unit + r3 * (window.w * .85);
            double startY = window.y - 50 * unit + r4 * (window.h * .55);
            double edge = Math.min(travel / (70.0 * unit), (path - travel) / (70.0 * unit));
            double twinkle = .8 + .2 * Math.sin(t * (2 + 3 * r1) + i);
            float strength = (float)(Math.clamp(edge, 0, 1) * twinkle * (.55 + .45 * r2));
            drawMeteor(startX + travel * dx, startY + travel * dy, angle, (r1 > .6 ? 3 : 2) * unit,
                (int)((24 + r3 * 36) * unit), tint, strength, unit);
        }
        // Meteor shower: a burst of five every 7 seconds, each lane seeded by the burst number.
        double period = 7.0, since = (t + 2.5) % period;
        long burst = (long)((t + 2.5) / period);
        int bright = mix(0xFFFFFFFF, accent, .45f);
        for (int i = 0; i < 5; i++) {
            double life = since - i * .22;
            if (life < 0 || life > 1.25) continue;
            double seed = burst * 7.31 + i * 3.17;
            double r1 = fract(Math.sin(seed * 12.9898) * 43758.5453), r2 = fract(Math.sin(seed * 78.233) * 12345.678);
            double distance = life * 380 * unit;
            double startX = window.x + window.w * (.08 + .6 * r1), startY = window.y - 30 * unit + window.h * .35 * r2;
            float strength = (float)Math.min(1, Math.min(life / .15, (1.25 - life) / .4));
            drawMeteor(startX + distance * dx, startY + distance * dy, angle, 3 * unit, (int)((70 + 40 * r2) * unit), bright, strength, unit);
        }
    }

    /** A meteor head with a soft halo and a single rotated gradient quad for its tail. */
    private void drawMeteor(double headX, double headY, double angle, int head, int tail, int tint, float strength, int unit) {
        if (strength <= .02f) return;
        int thickness = Math.max(1, head / 2);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        pose.translate((float)headX, (float)headY);
        // Rotate so +y points back along the trail.
        pose.rotate((float)(angle + Math.PI / 2));
        int left = -(thickness + 1) / 2;
        graphics.fillGradient(left, 0, left + thickness + 1, tail, alpha(tint, .45f * strength), alpha(tint, 0));
        pose.popMatrix();
        int hx = (int)Math.round(headX), hy = (int)Math.round(headY);
        fill(hx - head / 2 - unit, hy - head / 2 - unit, head + 2 * unit, head + 2 * unit, alpha(tint, .16f * strength));
        fill(hx - head / 2, hy - head / 2, head, head, alpha(tint, .95f * strength));
    }

    /**
     * Left-side ambience behind the rails: two slow aurora glows drifting up and down and a field of
     * star dust that twinkles and rises. Cached tiles and flat quads only.
     */
    protected void drawSidebarAmbience(Box side) {
        // One still wash of the accent from the top of the rail. The drifting glow discs and 1 px rising dust
        // that used to live here read as a stain and dead pixels over the menu, so they are gone.
        if (!settings.preferences.ambient) return;
        gradient(side.x, side.y, side.w - 1, Math.min(side.h, 220), alpha(accent, .07f), alpha(accent, 0));
    }

    private static double fract(double value) { return value - Math.floor(value); }

    /** KOTH set letter by letter: a slow accent shimmer runs through it over a drifting glow. */
    protected void drawWordmark(int x, int top, int width) {
        double t = (frameTime - opened) / 1_000_000_000.0;
        boolean motion = settings.preferences.motion;
        // The mark and the word, still and crisp: no glow discs, shimmer, drop shadow or sweeping underline.
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x + 4, top + 20, 0, 0, 34, 34, 128, 128, 128, 128);
        dev.koth.ui.KothFestiveLogo.hat(graphics, x + 4, top + 20, 34, 1);
        int cursor = x + 47;
        String word = "KOTH";
        for (int i = 0; i < word.length(); i++) {
            int advance = typography.heading(graphics, word.substring(i, i + 1), cursor, top + 17, 24, INK);
            cursor += advance + 3;
        }
        drawTracked("CLIENT", x + 48, top + 46, 9, MUTED, 4);
    }

    /** Text with extra letter spacing, drawn one character at a time. */
    protected void drawTracked(String value, int x, int y, int size, int color, int tracking) {
        int cursor = x;
        for (int i = 0; i < value.length(); i++) {
            String letter = value.substring(i, i + 1);
            text(letter, cursor, y, size, color, true);
            cursor += textWidth(letter, size, true) + tracking;
        }
    }

    /** The selected rail: an accent glass pill with an edge bar and a light that sweeps across it. */
    protected void drawRailIndicator(Box box) {
        plate(box, 8, alpha(accent, .20f), alpha(accent, .20f), alpha(accent, .50f));
        plate(new Box(box.x + 1, box.y + 7, 3, box.h - 14), 1, accent, accent, 0);
        if (!settings.preferences.motion) return;
        double t = ((frameTime - opened) / 1_000_000_000.0) % 3.2;
        if (t > 1.1) return;
        int center = box.x - 30 + (int)Math.round(t / 1.1 * (box.w + 60));
        graphics.enableScissor(box.x + 2, box.y + 1, box.right() - 2, box.bottom() - 1);
        for (int i = -16; i <= 16; i++) {
            float strength = 1 - Math.abs(i) / 16f;
            fill(center + i, box.y + 1, 1, box.h - 2, alpha(0xFFFFFFFF, .10f * strength * strength));
        }
        graphics.disableScissor();
    }

    protected void sideRail(Box box, String label, int icon, boolean selected, String count, Runnable action) {
        boolean hover = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float)ease(rowHover, "rail:" + label, hover && !selected ? 1 : 0, 18);
        if (lift > .01f) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 8, 0x14FFFFFF, 0x10FFFFFF, Math.round(255 * lift));
        int shift = Math.round(2 * lift);
        int iconColor = selected ? accent : mix(MUTED, INK, lift);
        if (icon == 8) drawModuleIcon(categoryIcon(label), box.x + 8 + shift, box.y + (box.h - 15) / 2, 15);
        else {
            String glyph = switch (icon) {
                case 0 -> "▦"; case 1 -> "▱"; case 2 -> "♧"; case 3 -> "⌨"; case 4 -> "◫";
                case 5 -> "◉"; case 6 -> "⚙"; case 7 -> "⌕"; default -> "◫";
            };
            text(glyph, box.x + 10 + shift, box.y + (box.h - 14) / 2, 12, iconColor, true);
        }
        int labelColor = selected ? INK : mix(MUTED, INK, .35f + .65f * lift);
        text(fit(label, box.w - 42 - textWidth(count, 10, false), 12, selected), box.x + 30 + shift, box.y + (box.h - 14) / 2, 12, labelColor, selected);
        if (!count.isEmpty()) right(count, box.right() - 9, box.y + (box.h - 12) / 2, 10, selected ? alpha(INK, .8f) : MUTED);
        tap(box, action, null);
    }

    /** Your Minecraft head and name, or your Discord avatar and name; click to choose which. */
    protected void drawProfileCard(Box card) {
        var prefs = settings.preferences;
        boolean discord = "discord".equals(prefs.profileSource);
        if (discord) KothDiscordProfile.request(prefs.discordAppId);
        boolean hover = card.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float)ease(rowHover, "profile", hover ? 1 : 0, 16);
        plate(card, 10, 0xFF16151B, 0xFF16151B, 0x22FFFFFF);
        if (lift > .01f) paint.fadingPanel(graphics, card.x, card.y, card.w, card.h, 10, 0x12FFFFFF, alpha(accent, .40f), Math.round(255 * lift));
        Box avatar = new Box(card.x + 8, card.y + 8, 30, 30);
        double t = (frameTime - opened) / 1_000_000_000.0;
        float pulse = settings.preferences.motion ? .35f + .25f * (float)(.5 + .5 * Math.sin(t * 2.4)) : .45f;
        paint.fadingPanel(graphics, avatar.x - 2, avatar.y - 2, avatar.w + 4, avatar.h + 4, 8, 0, accent, Math.round(255 * pulse));
        String name, detail;
        boolean online;
        if (discord) {
            var user = KothDiscordProfile.user();
            var state = KothDiscordProfile.state();
            var image = KothDiscordProfile.avatar();
            if (image != null) {
                graphics.drawTexture(RenderPipelines.GUI_TEXTURED, image, avatar.x, avatar.y, 0, 0, avatar.w, avatar.h, 128, 128, 128, 128);
            } else {
                plate(avatar, 7, alpha(0xFF5865F2, .35f), alpha(0xFF5865F2, .35f), 0);
            }
            if (user != null) {
                name = user.display();
                detail = "@" + user.username();
            } else {
                name = prefs.discordName.isBlank() ? "Discord" : prefs.discordName;
                String problem = KothDiscordProfile.problem();
                detail = switch (state) {
                    case NEEDS_APP_ID -> "Click to add your app ID";
                    case NOT_RUNNING -> "Open the Discord app";
                    case CONNECTING -> "Connecting to Discord…";
                    case FAILED -> problem == null || problem.isBlank() ? "Discord refused the app ID" : problem;
                    default -> "Discord";
                };
            }
            if (image == null) text(name.substring(0, 1).toUpperCase(), avatar.x + 10, avatar.y + 7, 13, INK, true);
            online = user != null;
        } else {
            name = KothMinecraftProfile.name(prefs.minecraftName);
            detail = KothMinecraftProfile.detail(prefs.minecraftName);
            try {
                net.minecraft.client.gui.PlayerSkinDrawer.draw(graphics, KothMinecraftProfile.skin(prefs.minecraftName), avatar.x, avatar.y, avatar.w);
            } catch (RuntimeException unavailable) {
                plate(avatar, 7, alpha(accent, .25f), alpha(accent, .25f), 0);
            }
            online = !KothMinecraftProfile.offline() || !prefs.minecraftName.isBlank();
        }
        Box dot = new Box(avatar.right() - 5, avatar.bottom() - 5, 9, 9);
        plate(dot, 4, online ? 0xFF4CD08A : 0xFF6B6872, online ? 0xFF4CD08A : 0xFF6B6872, 0xFF0F0E13);
        int textX = avatar.right() + 10, textRight = card.right() - 22;
        text(fit(name, textRight - textX, 12, true), textX, card.y + 9, 12, INK, true);
        text(fit(detail, textRight - textX, 9, false), textX, card.y + 26, 9, discord ? 0xFF8C96F4 : MUTED, false);
        text("⌃", card.right() - 17, card.y + 15, 11, mix(MUTED, INK, lift), false);
        // When something is missing, the click goes straight to fixing it; right click opens the menu.
        boolean needsId = discord && KothDiscordProfile.state() == KothDiscordProfile.State.NEEDS_APP_ID;
        boolean needsName = !discord && KothMinecraftProfile.offline() && prefs.minecraftName.isBlank();
        tap(card, () -> {
            if (needsId) profileEditing = "appId";
            else if (needsName) profileEditing = "minecraft";
            else openProfileMenu(card);
        }, () -> openProfileMenu(card));
    }

    protected void openProfileMenu(Box card) {
        var prefs = settings.preferences;
        String minecraft = "Minecraft  ·  " + KothMinecraftProfile.name(prefs.minecraftName);
        var user = KothDiscordProfile.user();
        String discord = "Discord  ·  " + (user != null ? user.display() : prefs.discordName.isBlank() ? "not linked" : prefs.discordName);
        String presence = "Rich Presence: " + (prefs.discordPresence ? "on" : "off");
        String server = "Show server in presence: " + (prefs.discordShowServer ? "on" : "off");
        List<String> options = new ArrayList<>(List.of(minecraft, discord, presence, server,
            "Set Minecraft name", "Set Discord app ID", "Set Discord name"));
        showPopup(card, options, choice -> {
            if (choice.equals(presence)) prefs.discordPresence = !prefs.discordPresence;
            else if (choice.equals(server)) prefs.discordShowServer = !prefs.discordShowServer;
            else if (choice.equals(minecraft)) prefs.profileSource = "minecraft";
            else if (choice.equals(discord)) {
                prefs.profileSource = "discord";
                KothDiscordProfile.reset();
            } else if (choice.equals("Set Minecraft name")) profileEditing = "minecraft";
            else if (choice.equals("Set Discord app ID")) profileEditing = "appId";
            else profileEditing = "name";
            settings.save();
        });
    }

    protected void drawProfileEditor(Box box) {
        var prefs = settings.preferences;
        boolean appId = "appId".equals(profileEditing), minecraft = "minecraft".equals(profileEditing);
        String value = appId ? prefs.discordAppId : minecraft ? prefs.minecraftName : prefs.discordName;
        String hint = appId ? "Discord application ID" : minecraft ? "Your Minecraft name" : "Your Discord name";
        field("profile." + profileEditing, box, value, hint, changed -> {
            if (appId) prefs.discordAppId = changed.replaceAll("[^0-9]", "");
            else if (minecraft) prefs.minecraftName = changed.replaceAll("[^A-Za-z0-9_]", "");
            else prefs.discordName = changed.strip();
        }, () -> {
            profileEditing = null;
            prefs.profileSource = minecraft ? "minecraft" : "discord";
            if (!minecraft) KothDiscordProfile.reset();
            settings.save();
        }, true);
    }

    protected void drawTopbar(Box bar) {
        paint.panel(graphics, bar.x, bar.y, bar.w, bar.h, 12, CHROME, CHROME, 0, 130);
        fill(bar.x, bar.bottom() - 1, bar.w, 1, line);
        int quickW = Math.min(128, bar.w / 3);
        int quickX = bar.right() - 16 - quickW;
        // Switch to the Dropdown or Orbit GUI (the one chosen becomes your main GUI until you switch back).
        int dropW = Math.min(104, bar.w / 6);
        int dropX = quickX - dropW - 8;
        Box switchGui = new Box(dropX, bar.y + 10, dropW, 32);
        // In game the Dashboard can also live in the world (World GUI); the menu switches between the two.
        String place = dev.koth.KothEdition.PVP ? null : hologram ? "On screen" : client.world != null ? "In the world" : null;
        List<String> styles = place == null ? List.of("PvP", "Dropdown", "Orbit") : List.of("PvP", "Dropdown", "Orbit", place);
        button(switchGui, "Switch GUI  ▾", false, () -> showPopup(switchGui, styles, chosen -> {
            if (chosen.equals("On screen")) dev.koth.ui.world.DashboardHologram.switchToScreen(settings);
            else if (chosen.equals("In the world")) dev.koth.ui.world.DashboardHologram.switchToWorld(settings);
            else if (chosen.equals("Orbit")) dev.koth.client.KothClient.openOrbit(parentScreen);
            else if (chosen.equals("PvP")) dev.koth.client.KothClient.openPvp(parentScreen);
            else dev.koth.client.KothClient.openDropdown(parentScreen);
        }));
        quickX = dropX;
        int available = Math.max(72, quickX - bar.x - 25);
        int searchWidth = screenWidth <= 680 ? available : Math.min(available, Math.clamp((int)(screenWidth * .24), 150, 300));
        int gripEnd = view.equals("Modules") ? quickX - searchWidth - 14 : quickX - 6;
        dragHandle(new Box(bar.x + 1, bar.y + 1, gripEnd - bar.x - 1, bar.h - 2));
        // No grip dots or breadcrumb: the page title below already says where you are.
        Box quick = new Box(dropX + dropW + 8, bar.y + 10, quickW, 32);
        button(quick, "Quick configs  ▾", false, () -> {
            var names = new ArrayList<>(settings.preferences.profiles.keySet());
            showPopup(quick, names.isEmpty() ? List.of("No saved configs") : names, value -> { if (settings.preferences.profiles.containsKey(value)) loadConfigFromSwitch(value); });
        });
        if (view.equals("Modules")) {
            Box input = new Box(quickX - searchWidth - 10, bar.y + 10, searchWidth, 32);
            panel(input, 0xB518101C, line);
            text("⌕", input.x + 9, input.y + 5, 14, MUTED, false);
            field(new Box(input.x + 23, input.y, input.w - 24, input.h), search, "Search modules or settings…", changed -> {
                search = changed;
                restartCatalog();
            }, () -> {}, false);
        }
    }

    protected void restartCatalog() {
        page = scroll = 0;
        catalogScrollPosition = 0;
        catalogScrollFrame = System.nanoTime();
        catalogChanged = catalogScrollFrame;
    }

    protected void openView(String next) {
        if (!next.equals(view)) contentChanged = System.nanoTime();
        closeModuleDetail();
        view = next;
        hudFullscreen = false;
        selectedHud = null;
        hudDrag = null;
        restartCatalog();
        edit = null;
        popup = null;
        formText = "";
    }

    protected void selectCategory(String next) {
        if (!category.equals(next) || !view.equals("Modules")) KothUiSounds.category();
        openView("Modules");
        if (!category.equals(next)) { contentChanged = System.nanoTime(); subgroup = ""; }
        category = next;
    }

    protected void openSwitch() {
        if (quickSwitch) return;
        if (colorPicker != null) closeColorPicker();
        quickSwitch = true;
        switchScroll = 0;
        switchOpened = System.nanoTime();
        switchScale = 1;
        switchShift = 0;
        popup = null;
        switchQuery = "";
        focusSwitch();
    }

    protected void focusSwitch() {
        switchFocus = 0;
        edit = new Edit("quick-switch", null, switchQuery, next -> {
            switchQuery = next;
            switchScroll = 0;
            switchFocus = 0;
        }, () -> {
            var results = switchResults();
            if (!results.isEmpty()) results.get(Math.clamp(switchFocus, 0, results.size() - 1)).action().run();
        });
    }

    /** One quick switch result: a section, a module (Enter toggles it), a setting or a config. */
    protected record SwitchItem(String label, String detail, String kind, boolean on, Runnable action, Runnable settings) {}

    /**
     * How well {@code query} matches {@code text}, or -1. Whole substrings win (earlier and at a word start is better),
     * then word initials ("ac" → Auto Crystal), then the letters in order with gaps ("atot" → Auto Totem).
     */
    protected static int fuzzyScore(String query, String text) {
        if (query.isEmpty()) return 0;
        String lower = text.toLowerCase(Locale.ROOT);
        int at = lower.indexOf(query);
        if (at >= 0) return 1000 - at * 4 + (at == 0 || lower.charAt(at - 1) == ' ' ? 200 : 0) - (lower.length() - query.length());
        var initials = new StringBuilder();
        for (String word : lower.split("[ _-]+")) if (!word.isEmpty()) initials.append(word.charAt(0));
        if (initials.indexOf(query) == 0) return 700 - initials.length();
        int score = 400, position = 0, gaps = 0;
        for (int i = 0; i < query.length(); i++) {
            char wanted = query.charAt(i);
            if (wanted == ' ') continue;
            int found = lower.indexOf(wanted, position);
            if (found < 0) return -1;
            gaps += found - position;
            if (found > 0 && lower.charAt(found - 1) == ' ') score += 6; // matched a word start
            position = found + 1;
        }
        return Math.max(1, score - gaps * 6);
    }

    /** Palette tags: #on/#enabled, #off/#disabled, #bound, #unbound, #fav, or a category such as #combat. */
    protected boolean matchesTags(KothCatalog.Entry item, List<String> tags) {
        String name = item.name();
        for (String tag : tags) {
            boolean match = switch (tag) {
                case "on", "enabled", "active" -> enabled(name);
                case "off", "disabled" -> KothRuntimeModules.implemented(name) && !enabled(name);
                case "bound", "bind", "key" -> KothRuntimeModules.moduleKeyCode(name) >= 0;
                case "unbound" -> KothRuntimeModules.hasModuleKey(name) && KothRuntimeModules.moduleKeyCode(name) < 0;
                case "fav", "favorite", "favourite", "star" -> {
                    var state = settings.preferences.modules.get(name);
                    yield state != null && state.favorite;
                }
                default -> item.category().toLowerCase(Locale.ROOT).replace(" ", "").startsWith(tag);
            };
            if (!match) return false;
        }
        return true;
    }

    protected List<SwitchItem> switchResults() {
        if (switchQuery.startsWith(">")) {
            List<SwitchItem> commands = new ArrayList<>();
            for (var command : paletteCommands(switchQuery.substring(1))) {
                Runnable run = command.fill() != null
                    ? () -> { if (edit != null && "quick-switch".equals(edit.id)) edit.set(">" + command.fill()); }
                    : () -> { closeSwitch(); command.run().run(); };
                commands.add(new SwitchItem(">" + command.label(), command.detail(), "Command", false, run, null));
            }
            return commands;
        }
        var tags = new ArrayList<String>();
        var words = new ArrayList<String>();
        for (String token : switchQuery.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (token.startsWith("#") && token.length() > 1) tags.add(token.substring(1));
            else if (!token.isEmpty() && !token.equals("#")) words.add(token);
        }
        String query = String.join(" ", words);
        List<SwitchItem> items = new ArrayList<>();
        if (tags.isEmpty()) for (String destination : switchDestinations) {
            if (query.isEmpty() || fuzzyScore(query, destination) >= 700) {
                items.add(new SwitchItem(destination, "", VIEWS.contains(destination) ? "Page" : "Category", false,
                    () -> selectSwitchDestination(destination), null));
            }
        }
        if (query.isEmpty() && tags.isEmpty()) {
            items.add(new SwitchItem(">  Commands", "panic, theme, cfg, hud, export prefs…", "Tip", false, () -> {
                if (edit != null && "quick-switch".equals(edit.id)) edit.set(">");
            }, null));
        }
        List<KothCatalog.Entry> modules = new ArrayList<>();
        if (query.isEmpty() && tags.isEmpty()) {
            for (String recent : settings.preferences.recentModules)
                catalog.modules().stream().filter(item -> item.name().equals(recent)).findFirst().ifPresent(modules::add);
        } else {
            var scored = new ArrayList<Map.Entry<KothCatalog.Entry, Integer>>();
            for (var item : catalog.modules()) {
                if (!matchesTags(item, tags)) continue;
                int score = fuzzyScore(query, KothCatalog.displayName(item.name()));
                if (score >= 0) scored.add(Map.entry(item, score));
            }
            scored.sort((a, b) -> b.getValue() != a.getValue().intValue() ? Integer.compare(b.getValue(), a.getValue())
                : KothCatalog.displayName(a.getKey().name()).compareToIgnoreCase(KothCatalog.displayName(b.getKey().name())));
            for (var entry : scored) modules.add(entry.getKey());
        }
        for (var item : modules.subList(0, Math.min(modules.size(), tags.isEmpty() ? 14 : 40))) {
            String name = item.name();
            boolean on = enabled(name);
            items.add(new SwitchItem(KothCatalog.displayName(name), item.category(), "Module", on,
                () -> { if (KothRuntimeModules.implemented(name)) toggleModule(name, enabled(name)); },
                () -> openModuleSettings(name)));
        }
        if (!query.isEmpty() && tags.isEmpty()) {
            int found = 0;
            for (var item : catalog.modules()) {
                for (var option : item.settings()) {
                    String key = label(option);
                    if (found >= 8 || fuzzyScore(query, key) < 700) continue;
                    String name = item.name();
                    items.add(new SwitchItem(key, "in " + KothCatalog.displayName(name), "Setting", false,
                        () -> openModuleSettings(name), null));
                    found++;
                }
            }
            for (String config : settings.preferences.profiles.keySet()) {
                if (fuzzyScore(query, config) < 0) continue;
                items.add(new SwitchItem(config, config.equals(settings.preferences.loadedConfig) ? "loaded" : "", "Config", false,
                    () -> loadConfigFromSwitch(config), null));
            }
        }
        return items;
    }

    protected void openModuleSettings(String name) {
        closeSwitch();
        openView("Modules");
        filter = 0;
        pvp = "";
        search = "";
        selectCategory("All modules");
        catalog.modules().stream().filter(item -> item.name().equals(name)).findFirst().ifPresent(item -> {
            if (!name.equals(selectedModule)) selectModule(item);
        });
    }

    protected void loadConfigFromSwitch(String config) {
        closeSwitch();
        try {
            boolean ok = settings.loadConfig(config);
            int issues = settings.lastApplyProblems.size();
            settings.notices.add("config", !ok ? "Could not load " + config
                : issues == 0 ? "Config " + config + " loaded"
                : "Config " + config + " loaded, " + issues + (issues == 1 ? " module" : " modules") + " would not change", ok && issues == 0);
            KothUiSounds.panelOpen();
        } catch (java.io.IOException missing) {
            KothUiSounds.reject();
        }
    }

    protected void closeSwitch() {
        quickSwitch = false;
        edit = null;
    }


    protected void selectSwitchDestination(String destination) {
        closeSwitch();
        if (VIEWS.contains(destination)) {
            openView(destination);
        } else {
            filter = 0;
            pvp = "";
            selectCategory(destination);
        }
    }

    protected void showPopup(Box origin, List<String> options, Consumer<String> select) {
        showPopup(origin, null, options, select);
    }

    protected void showPopup(Box origin, String current, List<String> options, Consumer<String> select) {
        if (!options.isEmpty()) popup = new Popup(origin, current, options, select);
    }

    protected void drawSwitch() {
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        float curtain = (float)progress(switchOpened, 260);
        Box frame = dashboardFrame == null ? new Box(0, 0, screenWidth, screenHeight) : dashboardFrame;
        int tint = alpha(0xFF1D1128, curtain * (166 / 255f));
        plate(frame, dashboardFrame == null ? 0 : 13, tint, tint, 0);

        int padding = 23;
        int rowHeight = 34;
        int header = 107;
        List<SwitchItem> results = switchResults();
        switchFocus = results.isEmpty() ? 0 : Math.clamp(switchFocus, 0, results.size() - 1);
        int total = results.isEmpty() ? 22 : results.size() * rowHeight - 3;
        int listHeight = Math.min(total, Math.min(260, Math.max(28, frame.h - header - padding - 24)));
        int width = Math.min(460, frame.w * 9 / 10);
        // Keep the keyboard selection in view.
        if (!results.isEmpty()) {
            int focusTop = switchFocus * rowHeight;
            if (focusTop < switchScroll) switchScroll = focusTop;
            if (focusTop + rowHeight > switchScroll + listHeight) switchScroll = focusTop + rowHeight - listHeight;
        }
        int height = header + listHeight + padding;
        Box dialog = new Box(frame.x + (frame.w - width) / 2, frame.y + (frame.h - height) / 2, width, height);
        Box list = new Box(dialog.x + padding, dialog.y + header, width - padding * 2, listHeight);
        int max = Math.max(0, total - list.h);
        switchScroll = Math.clamp(switchScroll, 0, max);
        if (max > 0) scrollers.add(new Scroll(list, amount -> switchScroll = Math.clamp(switchScroll + amount, 0, max)));

        int switchOffset = switchMotion.offset(switchScroll, max, frameTime, settings.preferences.motion);
        float entry = (float)progress(switchOpened, 310);
        switchScale = .97f + entry * .03f;
        switchShift = 12 * (1 - entry);
        switchCenterX = frame.x + frame.w / 2f;
        switchCenterY = frame.y + frame.h / 2f;
        int rawMouseX = mouseX, rawMouseY = mouseY;
        mouseX = (int)switchX(mouseX);
        mouseY = (int)switchY(mouseY);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(switchCenterX, switchCenterY + switchShift);
            pose.scale(switchScale, switchScale);
            pose.translate(-switchCenterX, -switchCenterY);
            graphics.enableScissor(frame.x, frame.y, frame.right(), frame.bottom());
            paint.dialogShadow(graphics, dialog.x, dialog.y, dialog.w, dialog.h);
            graphics.disableScissor();
            int hue = mix(surface, settings.preferences.dashboardAccent, .23f);
            paint.panel(graphics, dialog.x, dialog.y, dialog.w, dialog.h, 12,
                alpha(hue, glassOpacity()), alpha(base, glassOpacity()), line, 148);
            typography.heading(graphics, "Quick switch", dialog.x + padding, dialog.y + padding - 2, 21, INK);
            Box close = new Box(dialog.right() - padding - 28, dialog.y + padding, 28, 23);
            paint.glass(graphics, close.x, close.y, close.w, close.h, 7, 0x2DEDB1D1, 0x8C2C1833, 0x2EF6B8D6, 145, close.has(mouseX, mouseY));
            text("✕", close.x + 9, close.y + 4, 11, INK, false);
            tap(close, this::closeSwitch, null);
            Box input = new Box(list.x, list.y - 46, list.w, 36);
            plate(input, 7, 0xFF231827, 0xFF231827, accent);
            String shown = switchQuery.isEmpty() ? "Search modules, settings, configs…  #on #fav  ·  > commands" : switchQuery;
            text(fit(shown, input.w - 22, 14, false), input.x + 10, input.y + 8, 14, switchQuery.isEmpty() ? MUTED : INK, false);
            tap(input, this::focusSwitch, null);
            clip(list);
            if (results.isEmpty()) text("No results.", list.x, list.y + 2, 14, INK, false);
            for (int i = switchOffset / rowHeight; i < results.size(); i++) {
                SwitchItem item = results.get(i);
                Box row = new Box(list.x, list.y + i * rowHeight - switchOffset, list.w - (max > 0 ? 8 : 0), rowHeight - 3);
                if (row.y >= list.bottom()) break;
                boolean hover = row.has(mouseX, mouseY);
                if (hover) switchFocus = i;
                boolean focused = i == switchFocus;
                float glow = (float)ease(rowHover, "switch/" + i, focused ? 1 : 0, 26);
                if (glow > .01f) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 7, alpha(accent, .16f), alpha(accent, .45f), Math.round(255 * glow));
                int tx = row.x + 10;
                if (item.kind().equals("Module")) {
                    paint.fadingPanel(graphics, row.x + 9, row.y + 12, 7, 7, 4, item.on() ? accent : 0x33FFFFFF, 0, 255);
                    tx += 14;
                }
                int badgeW = textWidth(item.kind(), 9, true) + 12;
                int gearW = item.settings() != null ? 26 : 0;
                int labelW = textWidth(item.label(), 12, true);
                int room = row.w - (tx - row.x) - badgeW - gearW - 18;
                text(fit(item.label(), room, 12, true), tx, row.y + 8, 12, focused || item.on() ? INK : mix(MUTED, INK, .5f), true);
                if (!item.detail().isEmpty() && labelW + 10 < room)
                    text(fit(item.detail(), room - labelW - 10, 10, false), tx + labelW + 10, row.y + 10, 10, MUTED, false);
                Box badge = new Box(row.right() - badgeW - gearW - 6, row.y + 7, badgeW, 16);
                plate(badge, 5, 0x12FFFFFF, 0x12FFFFFF, item.kind().equals("Module") && item.on() ? alpha(accent, .6f) : 0x1FFFFFFF);
                text(item.kind(), badge.x + 6, badge.y + 3, 9, MUTED, true);
                tap(row, item.action(), null);
                if (item.settings() != null) {
                    Box gear = new Box(row.right() - 26, row.y + 4, 22, 22);
                    boolean overGear = gear.has(mouseX, mouseY);
                    if (overGear) plate(gear, 6, alpha(accent, .25f), alpha(accent, .25f), 0);
                    text("⚙", gear.x + 5, gear.y + 4, 12, overGear ? INK : MUTED, false);
                    tap(gear, item.settings(), null);
                }
            }
            unclip();
            scrollBar(list, switchOffset, max, total);
        } finally {
            pose.popMatrix();
            mouseX = rawMouseX;
            mouseY = rawMouseY;
        }
    }

    protected double switchX(double x) { return switchCenterX + (x - switchCenterX) / switchScale; }

    protected double switchY(double y) { return switchCenterY + (y - switchCenterY - switchShift) / switchScale; }

    protected void drawPopup() {
        if (shortcutSheet) {
            drawShortcutSheet(new Box(0, 0, screenWidth, screenHeight));
            return;
        }
        if (quickSwitch) {
            drawSwitch();
            return;
        }
        if (colorPicker != null) {
            drawColorPicker(colorPicker);
            return;
        }
        if (popup == null) return;
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        Popup shown = popup;
        int margin = 8, gap = 5, rowHeight = 29, inset = 4;
        int w = Math.max(100, shown.anchor.w);
        int x = Math.clamp(shown.anchor.x, margin, screenWidth - w - margin);
        int below = screenHeight - shown.anchor.bottom() - margin - gap;
        int above = shown.anchor.y - margin - gap;
        int wanted = Math.min(9, shown.values.size()) * rowHeight + inset * 2;
        boolean down = below >= wanted || below >= above;
        int available = down ? below : above;
        shown.visible = Math.min(shown.values.size(), Math.clamp((available - inset * 2) / rowHeight, 1, 9));
        int h = shown.visible * rowHeight + inset * 2;
        int y = Math.clamp(down ? shown.anchor.bottom() + gap : shown.anchor.y - gap - h, margin, screenHeight - h - margin);
        var list = new Box(x, y, w, h);
        shown.offset = Math.clamp(shown.offset, 0, shown.values.size() - shown.visible);
        if (shown.focused < shown.offset) shown.focused = shown.offset;
        if (shown.focused >= shown.offset + shown.visible) shown.focused = shown.offset + shown.visible - 1;
        // Opening: the list slides a few pixels out of its anchor while its rows fade in (size never changes).
        float open = (float)progress(shown.opened, 190);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1) pose.translate(0, (float)((down ? -7 : 7) * (1 - open)));
            plate(new Box(x, y + 3, w, h), 8, 0x5508070D, 0x5508070D, 0);
            int background = mix(base, surface, .12f);
            plate(list, 8, background, background, alpha(accent, .39f));
            scrollers.add(new Scroll(list, delta -> shown.offset = Math.clamp(shown.offset + Integer.signum(delta), 0, shown.values.size() - shown.visible)));
            for (int i = 0; i < shown.visible; i++) {
                int index = i + shown.offset;
                String value = shown.values.get(index);
                Box row = new Box(x + inset, y + inset + i * rowHeight, w - inset * 2, rowHeight);
                boolean selected = value.equals(shown.current);
                boolean highlighted = row.has(mouseX, mouseY) || shown.keyboard && index == shown.focused;
                float glow = (float)ease(rowHover, "popup:" + i, highlighted ? 1 : 0, 22);
                if (glow > .01f) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 5, alpha(accent, .16f), 0, Math.round(255 * glow));
                int shift = Math.round(2 * glow);
                text(fit(value, row.w - 28, 12, selected), row.x + 8 + shift, row.y + 8, 12, selected ? accent : mix(MUTED, INK, .55f + .45f * glow), selected);
                if (selected) right("✓", row.right() - 8, row.y + 8, 12, accent);
                tap(row, () -> choosePopup(shown, index), null);
            }
            if (open < 1) paint.fadingPanel(graphics, list.x + 1, list.y + 1, list.w - 2, list.h - 2, 7, background, 0, Math.round(255 * (1 - open)));
        } finally {
            pose.popMatrix();
        }
    }

    /** Short highlight over whatever was just clicked, so every press gets visible feedback. */
    private Box pressBox;
    private long pressTime;

    protected void drawPress() {
        if (pressBox == null || !settings.preferences.motion) return;
        double t = (frameTime - pressTime) / 1_000_000.0;
        if (t >= 260 || contentChanged > pressTime) { pressBox = null; return; }
        float flash = (float)(t < 50 ? t / 50 : 1 - (t - 50) / 210);
        Box b = pressBox;
        paint.fadingPanel(graphics, b.x, b.y, b.w, b.h, 7, 0x1FFFFFFF, alpha(accent, .45f), Math.round(255 * flash));
    }

    protected void choosePopup(Popup shown, int index) {
        popup = null;
        shown.select.accept(shown.values.get(index));
    }

    @Override
    public boolean mouseClicked(Click event, boolean twice) {
        if (keyCapture != null && keyCapture.setting.isEmpty() && !quickSwitch) {
            // Clicking a key on the drawn keyboard binds that key, not the mouse button.
            int code = keyboardCodeAt(event.x() / unitX, event.y() / unitY);
            if (code > 0) { bindCapturedKey(code); return true; }
        }
        if (keyCapture != null) {
            var capture = keyCapture;
            keyCapture = null;
            int modifiers = capture.setting.isEmpty() ? 0 : event.buttonInfo().modifiers();
            capture.update.accept(new JsonPrimitive(KothKeyChord.encode(1000 + event.button(), modifiers)));
            settings.save();
            KothUiSounds.keyLatch();
            return true;
        }
        mouseX = (int)(event.x() / unitX);
        mouseY = (int)(event.y() / unitY);
        themeChannel.pointer(mouseX, mouseY);
        if (quickSwitch) {
            mouseX = (int)switchX(mouseX);
            mouseY = (int)switchY(mouseY);
        } else {
            if (edit != null && edit.commitOnBlur) edit.accept.run();
            edit = null;
        }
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
                boolean overlay = popup != null || quickSwitch || colorPicker != null;
                if (!overlay && hit.area.w * hit.area.h < screenWidth * screenHeight / 6) { pressBox = hit.area; pressTime = System.nanoTime(); }
                action.run();
                if (KothUiSounds.playedCount() == sounds) KothUiSounds.click();
                if (drag == null && colorDrag == null && hudDrag == null && panelDrag == null) settings.save();
                return true;
            }
        }
        if (popup != null) popup = null;
        if (colorPicker != null) closeColorPicker();
        return true;
    }

    @Override
    public boolean mouseDragged(Click event, double dx, double dy) {
        if (colorDrag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            colorDrag.set(colorPicker, event.x() / unitX, event.y() / unitY);
            return true;
        }
        if (panelDrag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            movePanel(event.x() / unitX, event.y() / unitY);
            return true;
        }
        if (hudDrag != null) {
            moveHud(hudDrag.stage, hudDrag.widget, event.x() / unitX - hudDrag.offsetX, event.y() / unitY - hudDrag.offsetY);
            return true;
        }
        if (drag == null) return false;
        drag.set(event.x() / unitX);
        return true;
    }

    @Override
    public boolean mouseReleased(Click event) {
        if (colorDrag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            colorDrag.set(colorPicker, event.x() / unitX, event.y() / unitY);
            colorPicker.commit();
            colorDrag = null;
            return true;
        }
        if (panelDrag != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            panelDrag = null;
            settings.save();
            return true;
        }
        if (drag == null && hudDrag == null) return false;
        finishHudDrag();
        drag = null;
        settings.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (hudStage != null && popup == null && !quickSwitch && vertical != 0 && hudWheelArea.has(x / unitX, y / unitY)) {
            for (var widget : KothHud.Widget.values()) {
                var placement = settings.preferences.hud.get(widget);
                if (!placement.hidden && widget != KothHud.Widget.LYRICS && widgetBox(hudStage, widget, placement).has(x / unitX, y / unitY)) {
                    resizeHud(hudStage, widget, placement.scale + (float)Math.copySign(.05, vertical));
                    settings.save();
                    return true;
                }
            }
        }
        double logicalX = x / unitX, logicalY = y / unitY;
        if (quickSwitch) {
            logicalX = switchX(logicalX);
            logicalY = switchY(logicalY);
        }
        double wheelPixels = -vertical * 33;
        if (wheelPixels != 0 && Math.signum(wheelPixels) != Math.signum(wheelRemainder)) wheelRemainder = 0;
        wheelRemainder += wheelPixels;
        int delta = (int)wheelRemainder;
        if (delta == 0) return vertical != 0;
        wheelRemainder -= delta;
        for (int i = scrollers.size() - 1; i >= 0; i--) {
            Scroll item = scrollers.get(i);
            if (item.area.has(logicalX, logicalY) && item.canMove.test(delta)) {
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
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> choosePopup(shown, shown.focused);
                case GLFW.GLFW_KEY_UP -> shown.move(Math.floorMod(shown.focused - 1, shown.values.size()));
                case GLFW.GLFW_KEY_DOWN -> shown.move((shown.focused + 1) % shown.values.size());
                case GLFW.GLFW_KEY_HOME -> shown.move(0);
                case GLFW.GLFW_KEY_END -> shown.move(shown.values.size() - 1);
                default -> {}
            }
            return true;
        }
        if (quickSwitch && (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP)) {
            int size = switchResults().size();
            if (size > 0) switchFocus = Math.floorMod(switchFocus + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1), size);
            KothUiSounds.hover();
            return true;
        }
        boolean control = (event.modifiers() & dev.koth.render.KothPlatform.SHORTCUT) != 0;
        boolean shift = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
        if (!control && !quickSwitch && colorPicker == null && nudgeHud(key, shift)) return true;
        if (control && edit == null && !quickSwitch && colorPicker == null
                && (key == GLFW.GLFW_KEY_Y || key == GLFW.GLFW_KEY_Z && shift)) {
            redoLast();
            return true;
        }
        if (control && key == GLFW.GLFW_KEY_Z && edit == null && !quickSwitch && colorPicker == null) {
            undoLast();
            return true;
        }
        if ((event.modifiers() & dev.koth.render.KothPlatform.SHORTCUT) != 0 && key == settings.preferences.quickKey.charAt(0)) {
            openSwitch();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (panelDrag != null) {
                settings.preferences.dashboardX = panelDrag.startX;
                settings.preferences.dashboardY = panelDrag.startY;
                panelDrag = null;
                return true;
            }
            if (quickSwitch) {
                closeSwitch();
                return true;
            }
            if (colorPicker != null) {
                closeColorPicker();
                return true;
            }
            if (popup != null || edit != null) {
                popup = null;
                edit = null;
                return true;
            }
            if (!multiSelected.isEmpty()) {
                multiSelected.clear();
                return true;
            }
            if (hudDrag != null) {
                var placement = settings.preferences.hud.get(hudDrag.widget);
                placement.x = hudDrag.startX;
                placement.y = hudDrag.startY;
                hudDrag = null;
                selectedHud = null;
                return true;
            }
            if (hudFullscreen) {
                hudFullscreen = false;
                return true;
            }
            if (hudStage != null && selectedHud != null) {
                selectedHud = null;
                return true;
            }
            if (detailModule != null) {
                closeModuleDetail();
                return true;
            }
            if (!expanded.isEmpty() && view.equals("Modules")) {
                expanded.clear();
                settingsOpened.clear();
                return true;
            }
            return super.keyPressed(event);
        }
        if (hudStage != null && selectedHud != null && popup == null && !quickSwitch && edit == null) {
            int dx = key == GLFW.GLFW_KEY_LEFT ? -1 : key == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
            int dy = key == GLFW.GLFW_KEY_UP ? -1 : key == GLFW.GLFW_KEY_DOWN ? 1 : 0;
            if (dx != 0 || dy != 0) {
                int step = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? 12 : 3;
                var placement = settings.preferences.hud.get(selectedHud);
                Box widget = widgetBox(hudStage, selectedHud, placement);
                moveHud(hudStage, selectedHud, widget.x + dx * step, widget.y + dy * step);
                settings.save();
                return true;
            }
        }
        if (edit == null) return false;
        if (key == GLFW.GLFW_KEY_BACKSPACE && !edit.text.isEmpty()) {
            edit.set(edit.text.substring(0, edit.text.offsetByCodePoints(edit.text.length(), -1)));
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            edit.accept.run();
        } else if ((event.modifiers() & dev.koth.render.KothPlatform.SHORTCUT) != 0 && key == GLFW.GLFW_KEY_A) {
            edit.set("");
        } else if ((event.modifiers() & dev.koth.render.KothPlatform.SHORTCUT) != 0 && key == GLFW.GLFW_KEY_V) {
            String pasted = client.keyboard.getClipboard().replace('\r', ' ').replace('\n', ' ');
            int available = Math.max(0, edit.limit - edit.text.length());
            edit.set(edit.text + pasted.substring(0, Math.min(available, pasted.length())));
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput event) {
        if (shortcutSheet) return true;
        if (edit == null && !quickSwitch && keyCapture == null && event.isValidChar() && "?".equals(event.asString())) {
            openShortcutSheet();
            return true;
        }
        if (edit == null || !event.isValidChar() || edit.text.length() >= edit.limit) return false;
        edit.set(edit.text + event.asString());
        return true;
    }

    // ---- shared hooks: Ctrl+K ">" commands and the "?" sheet ----

    @Override protected void paletteTheme(String key) {
        var colors = catalog.themes().get(key);
        if (colors == null) return;
        chooseDashboardTheme(key, palette(colors, 1, accent));
        settings.notices.add("theme", "Theme: " + colors.getFirst().getAsString(), true);
    }

    @Override protected void paletteConfig(String name) { loadConfigFromSwitch(name); }

    @Override protected void paletteCategory(String category) { selectSwitchDestination(category); }

    @Override protected void paletteHud() { openView("HUD editor"); }

    @Override protected void paletteSwitchGui(boolean dropdown) {
        if (dropdown) dev.koth.client.KothClient.openDropdown(parentScreen);
        else settings.notices.add("gui", "This is the Dashboard already", true);
    }

    @Override protected void paletteResetLayout() {
        settings.preferences.dashboardX = .5f;
        settings.preferences.dashboardY = .5f;
        settings.save();
        settings.notices.add("layout", "Window back in the middle", true);
    }

    @Override protected List<String[]> shortcutRows() {
        String quick = "Ctrl + " + settings.preferences.quickKey.toUpperCase(Locale.ROOT);
        return List.of(
            new String[] {null, "General"},
            new String[] {quick, "Quick switch: pages, modules, settings, configs"},
            new String[] {">", "In quick switch: commands"},
            new String[] {"#on", "In quick switch: filters (#off #bound #fav #combat)"},
            new String[] {"Ctrl + Z", "Undo"},
            new String[] {"Ctrl + Y", "Redo"},
            new String[] {"?", "This sheet"},
            new String[] {"Esc", "Back, then close"},
            new String[] {null, "Modules"},
            new String[] {"Click", "Open a module's settings"},
            new String[] {"Right-click", "Turn a card's module on or off"},
            new String[] {"Shift + Click", "Select several; the bar at the bottom acts on all"},
            new String[] {"Click risk", "Why the module has that risk level"},
            new String[] {null, "Sliders"},
            new String[] {"Drag", "Change the value"},
            new String[] {"Right-click", "Type an exact value"},
            new String[] {"Middle-click", "Back to the default"},
            new String[] {null, "HUD editor"},
            new String[] {"Arrows", "Move the selected widget 1 px"},
            new String[] {"Shift + Arrows", "Move it one grid cell"},
            new String[] {"Shift + Drag", "Drag without snapping"},
            new String[] {null, "Commands (Ctrl + K, then >)"},
            new String[] {">theme", "Switch theme, e.g. >theme ocean"},
            new String[] {">cfg", "Load a config"},
            new String[] {">cat", "Show a category, e.g. >cat combat"},
            new String[] {">panic", "Blatant modules off, run again to restore"},
            new String[] {">hud", "Open the HUD editor"},
            new String[] {">dropdown", "Switch to the Dropdown"},
            new String[] {">export prefs", "Copy every GUI preference"});
    }

    @Override public void removed() {
        if (colorPicker != null) closeColorPicker();
        settings.save();
        // typography and paint are shared caches (see DashboardBase) and stay alive.
        if (previewPaint != null) previewPaint.close();
        if (referencePreview != null) referencePreview.closePreview();
        if (previewTypography != null) previewTypography.close();
        if (skyPreview != null) skyPreview.close();
        closeShowcase();
        super.removed();
    }
}
