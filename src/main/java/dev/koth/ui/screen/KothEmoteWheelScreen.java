package dev.koth.ui.screen;

import dev.koth.config.KothSettings;
import dev.koth.hud.KothHudCards;
import dev.koth.module.KothModuleBackend;
import dev.koth.module.emote.EmoteCatalog;
import dev.koth.module.emote.KothEmotes;
import dev.koth.render.KothLiquidGlass;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import dev.koth.ui.KothUiSounds;
import dev.koth.ui.preview.PreviewAvatar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Fortnite-style multi-page Liquid Glass Radial Emote Wheel for KOTH Client.
 *
 * <p>Features:
 * <ul>
 *   <li>8 radial slices per page across 12 pages covering all 90 procedural 3D dances</li>
 *   <li>Live 3D animated avatar preview inside the center hub matching whichever slice you hover</li>
 *   <li>Smooth mouse-direction selection with pentatonic chimes and flowing theme waves</li>
 *   <li>Page swapping via &lt;/&gt; arrows, Mouse Wheel, Q/E, A/D, Left/Right arrows, or clickable page dots</li>
 *   <li>Category filter pills (All, Favorites, Acrobatics, Fortnite, Breakdance, Combat, Fitness, Music, Social, Chill) &amp; live search</li>
 *   <li>Right-click to star to Favorites, Middle-click or press K on any hovered dance to bind a direct hotkey</li>
 *   <li>Number keys 1–8 for instant slot selection, plus optional Hold-to-Release Fortnite mode</li>
 * </ul>
 */
public final class KothEmoteWheelScreen extends Screen {
    private static final int SLOTS_PER_PAGE = 8;
    private static final int INK = 0xFFF5F6FA;
    private static final int MUTED = 0xFF9699A8;

    private static String rememberedCategory = EmoteCatalog.CAT_ALL;
    private static int rememberedPage = 0;

    private final KothSettings settings;
    private final Screen parentScreen;
    private final KothTypography typography;
    private final KothPaint paint;
    private final long opened = System.nanoTime();

    private String activeCategory = rememberedCategory;
    private String searchQuery = "";
    private boolean searchFocused;
    private int page = rememberedPage;
    private long pageChangedAt = System.nanoTime();
    private int pageSlideDir = 0;

    private int hoveredSlot = -1;
    private EmoteCatalog.Emote previewEmote;
    private long previewStartedAt = System.nanoTime();
    private final float[] slotExpand = new float[SLOTS_PER_PAGE];
    private long lastFrameNs = System.nanoTime();

    // Direct hotkey capture for a specific dance right inside the wheel
    private EmoteCatalog.Emote bindingEmote;

    // Closing animation
    private long closingStarted;

    // Interactive bounds collected per frame
    private record HitBox(int x, int y, int w, int h, Runnable left, Runnable right, Runnable middle) {
        boolean has(int mx, int my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }
    private final List<HitBox> hits = new ArrayList<>();
    private final HitBox[] sliceBoxes = new HitBox[SLOTS_PER_PAGE];

    // Coordinate conversion (physical framebuffer space matching Dashboard & Dropdown)
    private int screenWidth = 1280, screenHeight = 720;
    private float unitX = 1f, unitY = 1f;
    private int mouseX, mouseY;
    private int wheelCx, wheelCy, wheelOuterR, wheelInnerR;
    private boolean liquid;

    public KothEmoteWheelScreen(KothSettings settings, Screen parentScreen) {
        super(Text.literal("KOTH Emote Wheel"));
        this.settings = settings;
        this.parentScreen = parentScreen;
        this.typography = DashboardBase.sharedTypography();
        this.paint = DashboardBase.sharedPaint();
        this.previewEmote = KothEmotes.activeEmote();
        KothUiSounds.whoosh();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        KothEmotes.clearPreviews();
        if (!KothEmotes.isPlaying()) {
            var st = settings.preferences.modules.get(KothEmotes.MODULE);
            if (st != null) st.enabled = false;
        }
        rememberedCategory = activeCategory;
        rememberedPage = page;
        super.removed();
    }

    @Override
    public void close() {
        KothEmotes.clearPreviews();
        rememberedCategory = activeCategory;
        rememberedPage = page;
        if (settings.preferences.motion && closingStarted == 0) {
            closingStarted = System.nanoTime();
            KothUiSounds.panelClose();
            return;
        }
        client.setScreen(parentScreen);
    }

    @Override
    public void renderBackground(DrawContext g, int x, int y, float delta) {
        // Keep the live game world crisp behind the wheel!
    }

    @Override
    public void render(DrawContext g, int x, int y, float delta) {
        long now = System.nanoTime();
        double dt = Math.clamp((now - lastFrameNs) / 1_000_000_000.0, 0.001, 0.05);
        lastFrameNs = now;

        if (closingStarted != 0 && (now - closingStarted) >= 150_000_000L) {
            client.setScreen(parentScreen);
            return;
        }

        var prefs = settings.preferences;
        typography.beginFrame();
        paint.beginFrame();

        liquid = prefs.translucent && prefs.frosted && client.world != null;
        if (liquid) {
            KothLiquidGlass.begin();
            liquid = KothLiquidGlass.active();
        }

        hits.clear();

        float ui = dev.koth.ui.KothUiScale.resolution();
        screenWidth = Math.max(320, Math.round(client.getWindow().getFramebufferWidth() / ui));
        screenHeight = Math.max(220, Math.round(client.getWindow().getFramebufferHeight() / ui));
        unitX = (float) width / screenWidth;
        unitY = (float) height / screenHeight;
        mouseX = Math.round(x / unitX);
        mouseY = Math.round(y / unitY);

        double t = (now - opened) / 1_000_000_000.0;
        float openVis = prefs.motion ? (float) easeOutBack(Math.clamp((now - opened) / 230_000_000.0, 0.0, 1.0)) : 1f;
        float vis = openVis;
        if (closingStarted != 0) {
            float out = (float) Math.clamp((now - closingStarted) / 150_000_000.0, 0.0, 1.0);
            vis *= (1f - out * out);
        }

        int accent = settings.dropdownAccent();
        int liveA = KothPanelWaves.liveAccent(prefs, accent, t);
        int secondary = KothPanelWaves.secondaryColor(prefs, liveA, t);
        int tertiary = KothPanelWaves.tertiaryColor(prefs, liveA, secondary, t);

        List<EmoteCatalog.Emote> filtered = EmoteCatalog.filter(activeCategory, searchQuery, prefs.favoriteEmotes);
        int totalPages = Math.max(1, (filtered.size() + SLOTS_PER_PAGE - 1) / SLOTS_PER_PAGE);
        page = Math.clamp(page, 0, totalPages - 1);
        int pageStart = page * SLOTS_PER_PAGE;
        List<EmoteCatalog.Emote> pageItems = filtered.subList(pageStart, Math.min(filtered.size(), pageStart + SLOTS_PER_PAGE));

        // Hold-to-Release Fortnite mode check
        if (KothEmotes.wheelHoldMode() && bindingEmote == null && !searchFocused && closingStarted == 0
            && (now - opened) > 220_000_000L && KothEmotes.wheelKeyBinding() != null) {
            if (!KothEmotes.wheelKeyBinding().isPressed()) {
                if (hoveredSlot >= 0 && hoveredSlot < pageItems.size()) {
                    KothEmotes.play(pageItems.get(hoveredSlot));
                }
                close();
                if (liquid) KothLiquidGlass.end();
                return;
            }
        }

        // Compute wheel geometry sized cleanly for any resolution (1080p, 1440p, 720p)
        int minDim = Math.min(screenWidth, screenHeight);
        wheelCx = screenWidth / 2;
        wheelCy = screenHeight / 2 + 12;
        wheelOuterR = Math.clamp((int) Math.round(minDim * 0.275), 148, 252);
        wheelInnerR = Math.clamp((int) Math.round(wheelOuterR * 0.45), 72, 114);

        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.scale(unitX, unitY);

            // Subtle atmospheric vignette keeping the live world visible
            g.fill(0, 0, screenWidth, screenHeight, KothPanelWaves.alpha(0xFF06070D, 0.44f * Math.min(1f, vis)));

            // Soft flowing aurora halo behind the wheel
            paint.softGlow(g, wheelCx + (int) Math.round(60 * Math.sin(t * .7)), wheelCy - 20, wheelOuterR * 3,
                liveA, Math.round(58 * Math.min(1f, vis)));
            paint.softGlow(g, wheelCx - (int) Math.round(60 * Math.cos(t * .6)), wheelCy + 30, wheelOuterR * 5 / 2,
                secondary, Math.round(48 * Math.min(1f, vis)));

            // 1. Top Category & Search Bar
            drawTopBar(g, prefs, accent, liveA, secondary, tertiary, t, filtered.size(), Math.min(1f, vis));

            // 2. Compute mouse-direction Fortnite slice selection (before resetting sliceBoxes)!
            int nextHover = resolveHoveredSlot(pageItems.size());
            for (int i = 0; i < SLOTS_PER_PAGE; i++) sliceBoxes[i] = null;
            if (nextHover != hoveredSlot) {
                hoveredSlot = nextHover;
                if (hoveredSlot >= 0 && hoveredSlot < pageItems.size()) {
                    KothUiSounds.radialSweep(hoveredSlot);
                    EmoteCatalog.Emote next = pageItems.get(hoveredSlot);
                    if (previewEmote == null || !previewEmote.id().equals(next.id())) {
                        previewEmote = next;
                        previewStartedAt = now;
                    }
                }
            } else if (previewEmote == null && !pageItems.isEmpty()) {
                previewEmote = KothEmotes.activeEmote() != null ? KothEmotes.activeEmote() : pageItems.getFirst();
                previewStartedAt = now;
            }

            // Animate wheel pop-in & page-swap subtle tilt
            double pageAnim = prefs.motion ? Math.clamp((now - pageChangedAt) / 210_000_000.0, 0.0, 1.0) : 1.0;
            float wheelScale = 0.84f + 0.16f * vis;

            pose.pushMatrix();
            try {
                pose.translate(wheelCx, wheelCy);
                pose.scale(wheelScale, wheelScale);
                if (pageAnim < 1.0 && pageSlideDir != 0) {
                    pose.rotate((float) Math.toRadians(pageSlideDir * 9.0 * (1.0 - easeOutCubic(pageAnim))));
                }
                pose.translate(-wheelCx, -wheelCy);

                // Outer decorative translucent compass ring
                drawCompassRings(g, liveA, secondary, t, Math.min(1f, vis));

                // 3. Draw the 8 radial Fortnite slice cards!
                for (int i = 0; i < SLOTS_PER_PAGE; i++) {
                    EmoteCatalog.Emote emote = i < pageItems.size() ? pageItems.get(i) : null;
                    boolean hov = i == hoveredSlot && emote != null;
                    float targetExp = hov ? 1f : 0f;
                    slotExpand[i] += (float) ((targetExp - slotExpand[i]) * (prefs.motion ? (1.0 - Math.exp(-18.0 * dt)) : 1.0));
                    drawRadialSlice(g, prefs, i, emote, hov, slotExpand[i], accent, liveA, secondary, tertiary, t, Math.min(1f, vis));
                }

                // 4. Center Hub with LIVE 3D Animated Avatar Preview!
                drawCenterHub(g, prefs, accent, liveA, secondary, tertiary, t, Math.min(1f, vis), pageItems);
            } finally {
                pose.popMatrix();
            }

            // 5. Left & Right Floating Page Swap Arrows (< / >)
            if (totalPages > 1) {
                drawPageArrows(g, prefs, accent, liveA, secondary, totalPages, Math.min(1f, vis));
            }

            // 6. Bottom Page Dots, Active Dance Controls & Keybind Legend
            drawBottomDock(g, prefs, accent, liveA, secondary, tertiary, t, totalPages, filtered.size(), Math.min(1f, vis));

            // 7. Keybind Capture Modal Overlay (if middle-clicked / pressed K on a dance)
            if (bindingEmote != null) {
                drawKeyCaptureOverlay(g, accent, liveA, secondary);
            }
        } finally {
            pose.popMatrix();
        }

        settings.notices.draw(g);
        if (liquid) KothLiquidGlass.end();
    }

    private int resolveHoveredSlot(int itemCount) {
        if (bindingEmote != null || itemCount <= 0) return -1;
        // Direct hit on any slice card takes priority
        for (int i = 0; i < Math.min(SLOTS_PER_PAGE, itemCount); i++) {
            if (sliceBoxes[i] != null && sliceBoxes[i].has(mouseX, mouseY)) return i;
        }
        // Fortnite polar-direction selection anywhere in the outer ring!
        double dx = mouseX - wheelCx;
        double dy = mouseY - wheelCy;
        double dist = Math.hypot(dx, dy);
        if (dist < wheelInnerR - 8 || dist > wheelOuterR + 135) return -1;
        // Angle 0 at TOP (-PI/2), increasing clockwise
        double angle = Math.atan2(dy, dx) + Math.PI / 2.0;
        if (angle < 0) angle += Math.PI * 2.0;
        int idx = (int) Math.floor(((angle + Math.PI / SLOTS_PER_PAGE) % (Math.PI * 2.0)) / (Math.PI * 2.0 / SLOTS_PER_PAGE));
        return idx >= 0 && idx < itemCount ? idx : -1;
    }

    private void drawTopBar(DrawContext g, KothSettings.Preferences prefs,
                            int accent, int liveA, int secondary, int tertiary, double t, int matchCount, float vis) {
        int barW = Math.min(screenWidth - 36, 980);
        int barH = 72;
        int bx = (screenWidth - barW) / 2;
        int by = Math.max(12, wheelCy - wheelOuterR - 122);
        int rad = Math.clamp(prefs.panelCornerRadius, 8, 20);

        if (liquid) KothLiquidGlass.draw(g, bx, by, barW, barH, rad, liveA | 0xFF000000, 0xFFFFFFFF, Math.round(240 * vis));
        paint.panel(g, bx, by, barW, barH, rad, KothPanelWaves.alpha(0xFF121420, .86f * vis),
            KothPanelWaves.alpha(0xFF0A0B13, .92f * vis), KothPanelWaves.alpha(accent, .35f * vis));
        KothPanelWaves.drawPanelWaves(g, paint, prefs, bx, by, barW, barH, rad, liveA, secondary, tertiary, t, vis, screenWidth, screenHeight);
        KothPanelWaves.drawEdgeWaveGlint(g, prefs, bx, by, barW, barH, rad, liveA, secondary, t, vis, screenWidth);

        // Header row: Title + Count + Search Field + Close button
        int px = bx + 14, py = by + 10;
        typography.draw(g, "✦  KOTH EMOTES", px, py, 14, INK, true);
        int titleW = typography.width("✦  KOTH EMOTES", 14, true);
        String countTag = matchCount + " / " + EmoteCatalog.all().size() + " dances";
        typography.draw(g, countTag, px + titleW + 12, py + 3, 10, KothPanelWaves.mix(liveA, INK, .35f), true);

        // Search box
        int searchW = Math.min(230, barW / 3);
        int sx = bx + barW - searchW - 44;
        int sy = by + 7;
        boolean sHov = mouseX >= sx && mouseX < sx + searchW && mouseY >= sy && mouseY < sy + 24;
        paint.panel(g, sx, sy, searchW, 24, 8,
            searchFocused ? 0xDD171928 : sHov ? 0xCC161826 : 0xB811131E,
            0xCC0C0D16, searchFocused ? accent : 0x2AFFFFFF);
        String sLabel = searchQuery.isEmpty() ? (searchFocused ? "Type a dance name..." : "⌕ Search 90 dances...") : searchQuery + (searchFocused ? "|" : "");
        typography.draw(g, fitText(sLabel, searchW - 24, 10, false), sx + 9, sy + 6, 10,
            searchQuery.isEmpty() ? MUTED : INK, false);
        if (!searchQuery.isEmpty()) {
            int cx = sx + searchW - 18;
            typography.draw(g, "×", cx, sy + 4, 13, MUTED, false);
            hits.add(new HitBox(cx - 4, sy, 22, 24, () -> { searchQuery = ""; page = 0; KothUiSounds.click(); }, null, null));
        }
        hits.add(new HitBox(sx, sy, searchW - (searchQuery.isEmpty() ? 0 : 20), 24, () -> { searchFocused = true; KothUiSounds.click(); }, null, null));

        // Close button
        int closeX = bx + barW - 34;
        boolean overClose = mouseX >= closeX && mouseX < closeX + 24 && mouseY >= sy && mouseY < sy + 24;
        paint.panel(g, closeX, sy, 24, 24, 7, overClose ? KothPanelWaves.alpha(accent, .32f) : 0x1AFFFFFF, 0x10FFFFFF, overClose ? accent : 0x24FFFFFF);
        typography.draw(g, "×", closeX + 7, sy + 3, 14, overClose ? INK : MUTED, false);
        hits.add(new HitBox(closeX, sy, 24, 24, this::close, null, null));

        // Row 2: Category filter chips
        int secStatic = KothPanelWaves.staticSecondaryColor(prefs, accent);
        int cy = by + 39;
        int cx = bx + 12;
        int availRight = bx + barW - 12;
        for (String cat : EmoteCatalog.CATEGORIES) {
            boolean sel = cat.equals(activeCategory);
            String label = EmoteCatalog.CAT_FAVORITES.equals(cat)
                ? "★ Fav (" + prefs.favoriteEmotes.size() + ")"
                : cat;
            int cw = typography.width(label, 10, sel) + 18;
            if (cx + cw > availRight) break;
            boolean hov = mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + 23;
            paint.panel(g, cx, cy, cw, 23, 7,
                sel ? KothPanelWaves.alpha(accent, .34f) : hov ? 0x24FFFFFF : 0x12FFFFFF,
                sel ? KothPanelWaves.alpha(secStatic, .20f) : 0x0AFFFFFF,
                sel ? accent : hov ? KothPanelWaves.alpha(accent, .55f) : 0x1CFFFFFF);
            typography.draw(g, label, cx + 9, cy + 6, 10, sel || hov ? INK : MUTED, sel);
            String chosen = cat;
            hits.add(new HitBox(cx, cy, cw, 23, () -> {
                if (!activeCategory.equals(chosen)) {
                    activeCategory = chosen;
                    page = 0;
                    pageChangedAt = System.nanoTime();
                    pageSlideDir = 1;
                    KothUiSounds.category();
                }
            }, null, null));
            cx += cw + 5;
        }
    }

    private void drawCompassRings(DrawContext g, int liveA, int secondary, double t, float vis) {
        // Subtle radial spoke dots marking the 8 Fortnite slice directions
        int ringR = wheelOuterR - 4;
        for (int s = 0; s < 48; s++) {
            double ang = (s / 48.0) * Math.PI * 2.0 + t * 0.14;
            int px = wheelCx + (int) Math.round(Math.cos(ang) * ringR);
            int py = wheelCy + (int) Math.round(Math.sin(ang) * ringR);
            int col = KothPanelWaves.mix(liveA, secondary, (float) (.5 + .5 * Math.sin(ang * 2.0 - t * 1.4)));
            g.fill(px - 1, py - 1, px + 1, py + 1, KothPanelWaves.alpha(col, (s % 6 == 0 ? .55f : .20f) * vis));
        }
        int innerTickR = wheelInnerR + 12;
        for (int s = 0; s < 32; s++) {
            double ang = (s / 32.0) * Math.PI * 2.0 - t * 0.22;
            int px = wheelCx + (int) Math.round(Math.cos(ang) * innerTickR);
            int py = wheelCy + (int) Math.round(Math.sin(ang) * innerTickR);
            int col = KothPanelWaves.mix(secondary, 0xFFFFFFFF, .35f);
            g.fill(px, py, px + 2, py + 2, KothPanelWaves.alpha(col, .30f * vis));
        }
    }

    private void drawRadialSlice(DrawContext g, KothSettings.Preferences prefs, int slotIndex,
                                 EmoteCatalog.Emote emote, boolean hovered, float expand,
                                 int accent, int liveA, int secondary, int tertiary, double t, float vis) {
        double angle = -Math.PI / 2.0 + slotIndex * (Math.PI * 2.0 / SLOTS_PER_PAGE);
        double radius = wheelOuterR + expand * 14.0;
        int cardW = Math.clamp((int) Math.round(wheelOuterR * 0.64), 116, 158);
        int cardH = Math.clamp((int) Math.round(wheelOuterR * 0.29), 52, 68);
        int cx = wheelCx + (int) Math.round(Math.cos(angle) * radius);
        int cy = wheelCy + (int) Math.round(Math.sin(angle) * radius);
        int bx = cx - cardW / 2;
        int by = cy - cardH / 2;
        int rad = Math.clamp(prefs.panelCornerRadius - 2, 8, 16);

        if (emote == null) {
            // Subtle empty glass placeholder on final partial page
            paint.panel(g, bx, by, cardW, cardH, rad, KothPanelWaves.alpha(0xFF0E101A, .42f * vis),
                KothPanelWaves.alpha(0xFF090A10, .42f * vis), 0x16FFFFFF);
            String emptyLbl = "—";
            typography.draw(g, emptyLbl, cx - typography.width(emptyLbl, 11, false) / 2, cy - 6, 11, 0x44FFFFFF, false);
            return;
        }

        boolean active = KothEmotes.activeEmote() != null && KothEmotes.activeEmote().id().equals(emote.id());
        boolean fav = KothEmotes.isFavorite(emote.id());
        int boundKey = KothEmotes.keybindFor(emote.id());

        // Glowing aura behind hovered or active slice
        if (expand > .04f || active) {
            paint.softGlow(g, cx, cy, Math.max(cardW, cardH) + 34, hovered ? liveA : secondary,
                Math.round((active ? 68 : 88 * expand) * vis));
        }

        // Liquid glass slice card
        if (liquid) {
            KothLiquidGlass.draw(g, bx, by, cardW, cardH, rad, (hovered ? liveA : accent) | 0xFF000000, 0xFFFFFFFF, Math.round(245 * vis));
        }
        int bgTop = hovered ? KothPanelWaves.mix(0xFF151726, accent, .26f)
            : active ? KothPanelWaves.mix(0xFF141624, accent, .18f) : 0xFF111320;
        int bgBot = hovered ? KothPanelWaves.mix(0xFF0B0C16, KothPanelWaves.staticSecondaryColor(prefs, accent), .20f)
            : 0xFF090A12;
        int border = hovered ? (accent | 0xFF000000) : active ? KothPanelWaves.alpha(accent, .82f) : 0x2CFFFFFF;
        paint.panel(g, bx, by, cardW, cardH, rad,
            KothPanelWaves.alpha(bgTop, .90f * vis), KothPanelWaves.alpha(bgBot, .94f * vis), border);

        // Flowing waves smoothly passing through every slice card!
        KothPanelWaves.drawPanelWaves(g, paint, prefs, bx, by, cardW, cardH, rad, liveA, secondary, tertiary, t, vis * (hovered ? 1f : .72f), screenWidth, screenHeight);
        if (hovered || active) {
            KothPanelWaves.drawEdgeWaveGlint(g, prefs, bx, by, cardW, cardH, rad, liveA, secondary, t, vis, screenWidth);
        }

        // Top micro-row: Slot number [1..8] + Favorite Star + Direct Keybind chip
        String slotNum = Integer.toString(slotIndex + 1);
        paint.panel(g, bx + 7, by + 6, 15, 14, 4,
            hovered ? KothPanelWaves.alpha(accent, .45f) : 0x1AFFFFFF, 0x0CFFFFFF, hovered ? accent : 0x22FFFFFF);
        typography.draw(g, slotNum, bx + 11, by + 8, 9, hovered ? INK : MUTED, true);

        int rx = bx + cardW - 8;
        if (fav) {
            rx -= 12;
            typography.draw(g, "★", rx, by + 6, 10, liveA, true);
        }
        if (boundKey > 0) {
            String kLbl = KothHudCards.shortKey(KothModuleBackend.keyLabel(boundKey));
            int kw = Math.max(18, typography.width(kLbl, 8, true) + 8);
            rx -= kw + 3;
            paint.panel(g, rx, by + 6, kw, 14, 4, KothPanelWaves.alpha(accent, .28f), 0x10FFFFFF, KothPanelWaves.alpha(accent, .75f));
            typography.draw(g, kLbl, rx + (kw - typography.width(kLbl, 8, true)) / 2, by + 8, 8, INK, true);
        } else if (emote.epic()) {
            rx -= 11;
            typography.draw(g, "✦", rx, by + 6, 9, secondary, true);
        }

        // Main row: Big BMP Icon + Emote Name + Category tag
        int iconSize = cardH >= 60 ? 18 : 15;
        typography.draw(g, emote.icon(), bx + 10, by + cardH / 2 - 4, iconSize, hovered || active ? liveA : KothPanelWaves.mix(liveA, INK, .35f), true);

        int textX = bx + 32;
        int availW = cardW - 38;
        typography.draw(g, fitText(emote.name(), availW, 11, true), textX, by + cardH / 2 - 6, 11, hovered || active ? INK : 0xFFE2E4EE, true);

        String sub = emote.traversal() ? emote.category() + " · Move" : emote.category();
        typography.draw(g, fitText(sub, availW, 8, false), textX, by + cardH / 2 + 9, 8,
            hovered ? KothPanelWaves.mix(secondary, INK, .35f) : MUTED, false);

        // Register clickable slice hit
        EmoteCatalog.Emote chosen = emote;
        HitBox sliceHit = new HitBox(bx, by, cardW, cardH,
            () -> {
                KothEmotes.play(chosen);
                close();
            },
            () -> {
                boolean starred = KothEmotes.toggleFavorite(chosen.id());
                if (starred) KothUiSounds.starCaught(2);
                else KothUiSounds.click();
                settings.notices.add("emote-fav", (starred ? "★ Added " : "Removed ") + chosen.name() + (starred ? " to Favorites" : " from Favorites"), starred);
            },
            () -> {
                bindingEmote = chosen;
                searchFocused = false;
                KothUiSounds.keyLatch();
            }
        );
        sliceBoxes[slotIndex] = sliceHit;
        hits.add(sliceHit);
    }

    private void drawCenterHub(DrawContext g, KothSettings.Preferences prefs,
                               int accent, int liveA, int secondary, int tertiary, double t, float vis,
                               List<EmoteCatalog.Emote> pageItems) {
        int hubSize = wheelInnerR * 2;
        int hx = wheelCx - wheelInnerR;
        int hy = wheelCy - wheelInnerR;

        if (liquid) {
            KothLiquidGlass.draw(g, hx, hy, hubSize, hubSize, wheelInnerR, liveA | 0xFF000000, 0xFFFFFFFF, Math.round(248 * vis));
        }
        paint.panel(g, hx, hy, hubSize, hubSize, wheelInnerR,
            KothPanelWaves.alpha(0xFF10121F, .92f * vis), KothPanelWaves.alpha(0xFF07080F, .96f * vis),
            KothPanelWaves.alpha(accent, .68f * vis));
        KothPanelWaves.drawPanelWaves(g, paint, prefs, hx + 8, hy + 8, hubSize - 16, hubSize - 16, Math.max(10, wheelInnerR - 8),
            liveA, secondary, tertiary, t, vis * .85f, screenWidth, screenHeight);

        // LIVE 3D Animated Avatar Preview right inside the center hub!
        EmoteCatalog.Emote shown = previewEmote != null ? previewEmote : KothEmotes.activeEmote();
        try {
            PlayerEntityRenderState state = PreviewAvatar.state(PreviewAvatar.YOU, true);
            if (shown != null) {
                KothEmotes.tagPreview(state, shown, previewStartedAt);
            }
            // Convert hub physical pixels -> Minecraft scaled GUI pixels for graphics.addEntity(...)
            int x1 = Math.round((hx + 10) * unitX);
            int y1 = Math.round((hy + 6) * unitY);
            int x2 = Math.round((hx + hubSize - 10) * unitX);
            int y2 = Math.round((hy + hubSize - 38) * unitY);
            float avatarScale = Math.max(16f, (y2 - y1) * 0.40f);
            float spinYaw = prefs.motion ? (float) (18.0 * Math.sin(t * 0.75)) : 0f;
            var pose = g.getMatrices();
            pose.pushMatrix();
            try {
                pose.identity();
                PreviewAvatar.draw(g, state, x1, y1, x2, y2, avatarScale, spinYaw, 0f, 0f, 6f);
            } finally {
                pose.popMatrix();
            }
        } catch (RuntimeException ignored) {
            // Safe fallback if entity preview unavailable
        }

        // Center hub bottom info caption (Name + Badge)
        if (shown != null) {
            String title = fitText(shown.name(), hubSize - 24, 12, true);
            typography.draw(g, title, wheelCx - typography.width(title, 12, true) / 2, hy + hubSize - 38, 12, INK, true);
            String badge = (shown.epic() ? "✦ " : "") + shown.category() + (shown.traversal() ? " · Move" : "");
            badge = fitText(badge, hubSize - 28, 9, false);
            typography.draw(g, badge, wheelCx - typography.width(badge, 9, false) / 2, hy + hubSize - 23, 9, KothPanelWaves.mix(liveA, INK, .30f), false);
        } else {
            String empty = "No emotes";
            typography.draw(g, empty, wheelCx - typography.width(empty, 11, true) / 2, wheelCy - 6, 11, MUTED, true);
        }
    }

    private void drawPageArrows(DrawContext g, KothSettings.Preferences prefs,
                                int accent, int liveA, int secondary, int totalPages, float vis) {
        int arrowW = 42, arrowH = 68;
        int dist = wheelOuterR + Math.clamp((int) Math.round(wheelOuterR * 0.64), 116, 158) / 2 + 24;
        int lx = Math.max(16, wheelCx - dist - arrowW);
        int rx = Math.min(screenWidth - 16 - arrowW, wheelCx + dist);
        int ay = wheelCy - arrowH / 2;

        // Left Arrow (<)
        boolean lHov = mouseX >= lx && mouseX < lx + arrowW && mouseY >= ay && mouseY < ay + arrowH;
        paint.panel(g, lx, ay, arrowW, arrowH, 12,
            lHov ? KothPanelWaves.alpha(accent, .36f * vis) : KothPanelWaves.alpha(0xFF121422, .85f * vis),
            KothPanelWaves.alpha(0xFF0A0B14, .90f * vis), lHov ? accent : 0x2CFFFFFF);
        typography.draw(g, "‹", lx + 14, ay + 16, 26, lHov ? INK : KothPanelWaves.mix(liveA, INK, .4f), true);
        typography.draw(g, "Q", lx + 16, ay + 48, 9, MUTED, true);
        hits.add(new HitBox(lx, ay, arrowW, arrowH, () -> turnPage(-1, totalPages), null, null));

        // Right Arrow (>)
        boolean rHov = mouseX >= rx && mouseX < rx + arrowW && mouseY >= ay && mouseY < ay + arrowH;
        paint.panel(g, rx, ay, arrowW, arrowH, 12,
            rHov ? KothPanelWaves.alpha(accent, .36f * vis) : KothPanelWaves.alpha(0xFF121422, .85f * vis),
            KothPanelWaves.alpha(0xFF0A0B14, .90f * vis), rHov ? accent : 0x2CFFFFFF);
        typography.draw(g, "›", rx + 15, ay + 16, 26, rHov ? INK : KothPanelWaves.mix(liveA, INK, .4f), true);
        typography.draw(g, "E", rx + 16, ay + 48, 9, MUTED, true);
        hits.add(new HitBox(rx, ay, arrowW, arrowH, () -> turnPage(1, totalPages), null, null));
    }

    private void drawBottomDock(DrawContext g, KothSettings.Preferences prefs,
                                int accent, int liveA, int secondary, int tertiary, double t,
                                int totalPages, int matchCount, float vis) {
        int dockW = Math.min(screenWidth - 36, 760);
        int dockH = 62;
        int dx = (screenWidth - dockW) / 2;
        int dy = Math.min(screenHeight - dockH - 14, wheelCy + wheelOuterR + 48);
        int rad = Math.clamp(prefs.panelCornerRadius, 8, 18);

        if (liquid) KothLiquidGlass.draw(g, dx, dy, dockW, dockH, rad, liveA | 0xFF000000, 0xFFFFFFFF, Math.round(240 * vis));
        paint.panel(g, dx, dy, dockW, dockH, rad,
            KothPanelWaves.alpha(0xFF121420, .86f * vis), KothPanelWaves.alpha(0xFF0A0B13, .92f * vis),
            KothPanelWaves.alpha(accent, .36f * vis));
        KothPanelWaves.drawPanelWaves(g, paint, prefs, dx, dy, dockW, dockH, rad, liveA, secondary, tertiary, t, vis, screenWidth, screenHeight);
        KothPanelWaves.drawEdgeWaveGlint(g, prefs, dx, dy, dockW, dockH, rad, liveA, secondary, t, vis, screenWidth);

        // Row 1: Page indicator + Clickable Page Dots + Stop Emote button (when playing) + Bind Key button
        int y1 = dy + 9;
        String pageLbl = "Page " + (page + 1) + " / " + totalPages;
        typography.draw(g, pageLbl, dx + 14, y1 + 3, 11, INK, true);

        // Clickable Page Dots centered
        int maxDots = Math.min(totalPages, 15);
        int dotStep = 16;
        int dotsW = maxDots * dotStep - 6;
        int dotStartX = dx + (dockW - dotsW) / 2;
        for (int i = 0; i < maxDots; i++) {
            int dotX = dotStartX + i * dotStep;
            boolean cur = i == page;
            boolean hov = mouseX >= dotX - 3 && mouseX <= dotX + 12 && mouseY >= y1 && mouseY <= y1 + 20;
            int w = cur ? 14 : 7;
            int xOff = cur ? -3 : 0;
            g.fill(dotX + xOff, y1 + 7, dotX + xOff + w, y1 + 12,
                cur ? (liveA | 0xFF000000) : hov ? KothPanelWaves.alpha(liveA, .75f) : 0x38FFFFFF);
            int targetP = i;
            hits.add(new HitBox(dotX - 3, y1, 14, 20, () -> {
                if (page != targetP) {
                    pageSlideDir = targetP > page ? 1 : -1;
                    page = targetP;
                    pageChangedAt = System.nanoTime();
                    KothUiSounds.category();
                }
            }, null, null));
        }

        // Right-aligned action buttons: Bind hovered emote + Stop current emote
        int rx = dx + dockW - 12;
        if (KothEmotes.isPlaying()) {
            String stopLbl = "■ Stop: " + fitText(KothEmotes.activeEmote().name(), 96, 9, true);
            int sw = typography.width(stopLbl, 9, true) + 16;
            rx -= sw;
            boolean hov = mouseX >= rx && mouseX < rx + sw && mouseY >= y1 && mouseY < y1 + 20;
            paint.panel(g, rx, y1, sw, 20, 6, hov ? KothPanelWaves.alpha(accent, .38f) : KothPanelWaves.alpha(accent, .22f),
                0x14FFFFFF, accent);
            typography.draw(g, stopLbl, rx + 8, y1 + 5, 9, INK, true);
            hits.add(new HitBox(rx, y1, sw, 20, () -> { KothEmotes.stop(false); }, null, null));
            rx -= 6;
        }
        if (previewEmote != null) {
            int curKey = KothEmotes.keybindFor(previewEmote.id());
            String bindLbl = curKey > 0 ? "⌨ " + KothHudCards.shortKey(KothModuleBackend.keyLabel(curKey)) : "⌨ Bind";
            int bw = typography.width(bindLbl, 9, true) + 14;
            rx -= bw;
            boolean hov = mouseX >= rx && mouseX < rx + bw && mouseY >= y1 && mouseY < y1 + 20;
            paint.panel(g, rx, y1, bw, 20, 6, hov ? 0x2CFFFFFF : 0x16FFFFFF, 0x0CFFFFFF, hov ? accent : 0x28FFFFFF);
            typography.draw(g, bindLbl, rx + 7, y1 + 5, 9, hov || curKey > 0 ? INK : MUTED, true);
            EmoteCatalog.Emote target = previewEmote;
            hits.add(new HitBox(rx, y1, bw, 20, () -> { bindingEmote = target; KothUiSounds.keyLatch(); },
                () -> { KothEmotes.setKeybind(target.id(), -1); KothUiSounds.click(); }, null));
        }

        // Row 2: Live hovered dance description OR crisp control legend
        int y2 = dy + 37;
        String footerText = previewEmote != null
            ? previewEmote.description() + "  ·  LMB Play · RMB ★ Fav · MMB/K Bind · Scroll/Q-E Pages · 1–8 Instant"
            : "Move mouse over a slice · Scroll or Q/E to swap pages · LMB Play · RMB ★ Favorite · MMB Bind Key";
        footerText = fitText(footerText, dockW - 28, 9, false);
        typography.draw(g, footerText, dx + (dockW - typography.width(footerText, 9, false)) / 2, y2, 9, MUTED, false);
    }

    private void drawKeyCaptureOverlay(DrawContext g, int accent, int liveA, int secondary) {
        g.fill(0, 0, screenWidth, screenHeight, 0x9906070D);
        int w = 360, h = 122;
        int x = (screenWidth - w) / 2, y = (screenHeight - h) / 2;
        paint.dialogShadow(g, x, y, w, h);
        paint.panel(g, x, y, w, h, 14, 0xF5151725, 0xF50B0C15, accent);
        String title = "Bind Hotkey: " + bindingEmote.name();
        typography.draw(g, title, x + (w - typography.width(title, 14, true)) / 2, y + 22, 14, INK, true);
        String body = "Press any keyboard key or mouse button to trigger this dance instantly.";
        typography.draw(g, fitText(body, w - 32, 10, false), x + 16, y + 50, 10, MUTED, false);
        String hint = "Backspace / Delete clears bind  ·  Esc cancels";
        typography.draw(g, hint, x + (w - typography.width(hint, 9, true)) / 2, y + 84, 9, KothPanelWaves.mix(secondary, INK, .35f), true);
    }

    private void turnPage(int delta, int totalPages) {
        if (totalPages <= 1) return;
        page = Math.floorMod(page + delta, totalPages);
        pageSlideDir = delta;
        pageChangedAt = System.nanoTime();
        KothUiSounds.whoosh();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int btn = click.button();
        if (bindingEmote != null) {
            if (btn >= 2) {
                KothEmotes.setKeybind(bindingEmote.id(), 1000 + btn);
                settings.notices.add("emote-bind", bindingEmote.name() + " bound to " + KothModuleBackend.keyLabel(1000 + btn), true);
                KothUiSounds.keyLatch();
            }
            bindingEmote = null;
            return true;
        }

        // Check registered interactive hitboxes (top bar, arrows, dots, slice cards, dock buttons)
        for (int i = hits.size() - 1; i >= 0; i--) {
            HitBox hb = hits.get(i);
            if (!hb.has(mouseX, mouseY)) continue;
            if (btn == 0 && hb.left() != null) { hb.left().run(); return true; }
            if (btn == 1 && hb.right() != null) { hb.right().run(); return true; }
            if (btn == 2 && hb.middle() != null) { hb.middle().run(); return true; }
        }

        // Fortnite behavior: clicking anywhere in a hovered polar sector plays/stars/binds that slice!
        searchFocused = false;
        List<EmoteCatalog.Emote> filtered = EmoteCatalog.filter(activeCategory, searchQuery, settings.preferences.favoriteEmotes);
        int totalPages = Math.max(1, (filtered.size() + SLOTS_PER_PAGE - 1) / SLOTS_PER_PAGE);
        page = Math.clamp(page, 0, totalPages - 1);
        int start = page * SLOTS_PER_PAGE;
        List<EmoteCatalog.Emote> pageItems = filtered.subList(start, Math.min(filtered.size(), start + SLOTS_PER_PAGE));

        if (hoveredSlot >= 0 && hoveredSlot < pageItems.size()) {
            EmoteCatalog.Emote chosen = pageItems.get(hoveredSlot);
            if (btn == 0) {
                KothEmotes.play(chosen);
                close();
                return true;
            }
            if (btn == 1) {
                boolean starred = KothEmotes.toggleFavorite(chosen.id());
                if (starred) KothUiSounds.starCaught(2); else KothUiSounds.click();
                return true;
            }
            if (btn == 2) {
                bindingEmote = chosen;
                KothUiSounds.keyLatch();
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontalAmount, double verticalAmount) {
        if (bindingEmote != null) return true;
        if (Math.abs(verticalAmount) > 0.01) {
            List<EmoteCatalog.Emote> filtered = EmoteCatalog.filter(activeCategory, searchQuery, settings.preferences.favoriteEmotes);
            int totalPages = Math.max(1, (filtered.size() + SLOTS_PER_PAGE - 1) / SLOTS_PER_PAGE);
            turnPage(verticalAmount < 0 ? 1 : -1, totalPages);
            return true;
        }
        return super.mouseScrolled(mx, my, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int code = input.key();
        if (bindingEmote != null) {
            if (code == GLFW.GLFW_KEY_ESCAPE) {
                bindingEmote = null;
                KothUiSounds.click();
                return true;
            }
            if (code == GLFW.GLFW_KEY_BACKSPACE || code == GLFW.GLFW_KEY_DELETE) {
                KothEmotes.setKeybind(bindingEmote.id(), -1);
                settings.notices.add("emote-bind", "Cleared hotkey for " + bindingEmote.name(), false);
                bindingEmote = null;
                KothUiSounds.click();
                return true;
            }
            if (code > 0) {
                KothEmotes.setKeybind(bindingEmote.id(), code);
                settings.notices.add("emote-bind", bindingEmote.name() + " bound to " + KothModuleBackend.keyLabel(code), true);
                bindingEmote = null;
                KothUiSounds.keyLatch();
                return true;
            }
            return true;
        }

        if (code == GLFW.GLFW_KEY_ESCAPE) {
            if (searchFocused && !searchQuery.isEmpty()) {
                searchQuery = "";
                page = 0;
                return true;
            }
            close();
            return true;
        }

        if (searchFocused) {
            if (code == GLFW.GLFW_KEY_BACKSPACE && !searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                page = 0;
                return true;
            }
            if (code == GLFW.GLFW_KEY_ENTER || code == GLFW.GLFW_KEY_KP_ENTER) {
                searchFocused = false;
                return true;
            }
            return true;
        }

        // Pressing the wheel key again toggles the wheel closed cleanly
        if (KothEmotes.wheelKeyBinding() != null && KothEmotes.wheelKeyBinding().matchesKey(input)) {
            close();
            return true;
        }

        List<EmoteCatalog.Emote> filtered = EmoteCatalog.filter(activeCategory, searchQuery, settings.preferences.favoriteEmotes);
        int totalPages = Math.max(1, (filtered.size() + SLOTS_PER_PAGE - 1) / SLOTS_PER_PAGE);
        page = Math.clamp(page, 0, totalPages - 1);
        int start = page * SLOTS_PER_PAGE;
        List<EmoteCatalog.Emote> pageItems = filtered.subList(start, Math.min(filtered.size(), start + SLOTS_PER_PAGE));

        // Page swap hotkeys: Q/E, A/D, Left/Right
        if (code == GLFW.GLFW_KEY_Q || code == GLFW.GLFW_KEY_A || code == GLFW.GLFW_KEY_LEFT) {
            turnPage(-1, totalPages);
            return true;
        }
        if (code == GLFW.GLFW_KEY_E || code == GLFW.GLFW_KEY_D || code == GLFW.GLFW_KEY_RIGHT) {
            turnPage(1, totalPages);
            return true;
        }
        // Instant 1-8 slot hotkeys!
        if (code >= GLFW.GLFW_KEY_1 && code <= GLFW.GLFW_KEY_8) {
            int slot = code - GLFW.GLFW_KEY_1;
            if (slot < pageItems.size()) {
                KothEmotes.play(pageItems.get(slot));
                close();
                return true;
            }
        }
        // Press K to bind currently hovered/previewed dance!
        if (code == GLFW.GLFW_KEY_K && previewEmote != null) {
            bindingEmote = previewEmote;
            KothUiSounds.keyLatch();
            return true;
        }
        // Press F to star/unstar currently hovered/previewed dance!
        if (code == GLFW.GLFW_KEY_F && previewEmote != null) {
            boolean starred = KothEmotes.toggleFavorite(previewEmote.id());
            if (starred) KothUiSounds.starCaught(2); else KothUiSounds.click();
            return true;
        }
        // Press / or Ctrl+F to focus search
        if (code == GLFW.GLFW_KEY_SLASH) {
            searchFocused = true;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (bindingEmote != null) return true;
        int cp = input.codepoint();
        if (searchFocused && cp >= 32 && cp != 127 && searchQuery.length() < 28) {
            searchQuery += new String(Character.toChars(cp));
            page = 0;
            return true;
        }
        return super.charTyped(input);
    }

    private String fitText(String value, int maxWidth, int size, boolean bold) {
        if (value == null || value.isEmpty() || typography.width(value, size, bold) <= maxWidth) return value == null ? "" : value;
        String dots = "…";
        int limit = Math.max(0, maxWidth - typography.width(dots, size, bold));
        int end = value.length();
        while (end > 1 && typography.width(value.substring(0, end), size, bold) > limit) end--;
        return value.substring(0, Math.max(1, end)) + dots;
    }

    private static double easeOutCubic(double t) {
        double inv = 1.0 - Math.clamp(t, 0.0, 1.0);
        return 1.0 - inv * inv * inv;
    }

    private static double easeOutBack(double t) {
        double x = Math.clamp(t, 0.0, 1.0) - 1.0;
        double c1 = 1.45, c3 = c1 + 1.0;
        return 1.0 + c3 * x * x * x + c1 * x * x;
    }
}
