package dev.koth.ui.screen;

import dev.koth.config.KothCatalog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The module pages of the KOTH PvP GUI.
 *
 * <p>Header: the page title (with a module count on its baseline) on the left and the search field on the right,
 * both centred on one row. Below it a grid of module cards (two columns, one when a column would be narrower than
 * {@link #MIN_COLUMN}) that reflows every frame from the content width. Each card has an optional key badge, the
 * module name (search matches highlighted in the accent), a description wrapped to two lines and an animated
 * switch. Left click toggles, right click opens the settings panel, middle click listens for a key.
 *
 * <p>The grid scrolls with an eased glide and a small rubber band at both ends, under a clip with faded edges and a
 * thin scrollbar that only shows while the list overflows. Cards stagger in when the page or the search changes.
 */
final class PvpModuleGrid {
    // ---- layout system of the frame (logical pixels, 4 px grid) ----
    private static final int PAD = KothPvpGui.PAD, GAP = KothPvpGui.GAP;
    private static final int RADIUS_CARD = KothPvpGui.RADIUS_CARD, RADIUS_PILL = KothPvpGui.RADIUS_PILL,
        RADIUS_CHIP = KothPvpGui.RADIUS_CHIP;
    private static final int TYPE_TITLE = KothPvpGui.TYPE_TITLE, TYPE_HEADING = KothPvpGui.TYPE_HEADING,
        TYPE_BODY = KothPvpGui.TYPE_BODY, TYPE_LABEL = KothPvpGui.TYPE_LABEL, TYPE_MICRO = KothPvpGui.TYPE_MICRO;

    // ---- header ----
    private static final int SEARCH_W = 240, SEARCH_MIN_W = 144, SEARCH_H = 32;
    /** Space between the header row and the first row of cards. */
    private static final int HEADER_GAP = 16;

    // ---- list viewport ----
    /** The clip reaches this far beyond the cards so outlines and the selection glow are never cut. */
    private static final int BLEED = 8;
    /** Space between the bottom of the viewport and the bottom of the window. */
    private static final int BOTTOM = 12;
    private static final int FADE = 16;
    /** Narrowest column that still gets a second column beside it. */
    private static final int MIN_COLUMN = 260;

    // ---- cards ----
    private static final int CARD_PAD = 16;
    /** Card height with a one-line description; every extra description line adds LINE_STEP. */
    private static final int CARD_H = 68, LINE_STEP = 16;
    /** Centre lines of the name row and the first description line, from the top of a card. */
    private static final int NAME_CY = 22, DESC_CY = 46;
    private static final int SWITCH_W = 36, SWITCH_H = 20, KNOB_INSET = 3;
    private static final int BADGE_H = 20;

    // ---- motion ----
    /** Stagger-in: card n starts n * STAGGER_STEP ms after the first and takes STAGGER_MS. */
    private static final double STAGGER_MS = 220, STAGGER_STEP = 18;
    private static final int STAGGER_MAX = 12, RISE = 10;
    /** Rubber band at the ends of the list (pixels at most). */
    private static final double STRETCH_MAX = 28;
    private static final String STRETCH = "pvpGrid.stretch";

    private final KothPvpGui gui;
    /** Eased hover / selection values of this part (keys prefixed "pvpGrid."). */
    private final Map<String, Double> hover = new HashMap<>();
    private final Map<String, Float> capMiddle = new HashMap<>();
    /** Wrapped descriptions by font, width and text. */
    private final Map<String, String[]> wrapCache = new HashMap<>();
    private String shownKey;
    private long staggerStart;
    private long lastScroll;

    PvpModuleGrid(KothPvpGui gui) {
        this.gui = gui;
    }

    void draw(DashboardBase.Box content) {
        String query = gui.search == null ? "" : gui.search.strip();
        boolean searching = !query.isEmpty();
        String needle = query.toLowerCase(Locale.ROOT);
        String key = searching ? "search" : gui.page;
        if (!key.equals(shownKey)) {
            shownKey = key;
            staggerStart = gui.frameTime;
            hover.remove(STRETCH);
        }
        List<KothCatalog.Entry> modules = gui.modules(gui.page);
        boolean pointerFree = pointerFree();

        // ---- header: title left, search right, one centre line ----
        int headerCy = content.y + PAD + SEARCH_H / 2;
        String title = searching ? "Search" : gui.page;
        int titleW = gui.textWidth(title, TYPE_TITLE, true);
        int searchW = Math.clamp(content.w - PAD * 2 - titleW - 24, SEARCH_MIN_W, SEARCH_W);
        searchW = Math.max(0, Math.min(searchW, content.w - PAD * 2));
        var field = new DashboardBase.Box(content.right() - PAD - searchW, headerCy - SEARCH_H / 2, searchW, SEARCH_H);
        drawSearch(field, pointerFree);
        drawTitle(content.x + PAD, headerCy, field.x - 16, title, searching, modules);

        // ---- list viewport ----
        int listTop = content.y + PAD + SEARCH_H + HEADER_GAP;
        var viewport = new DashboardBase.Box(content.x + PAD - BLEED, listTop - BLEED,
            Math.max(0, content.w - (PAD - BLEED) * 2), Math.max(0, content.bottom() - BOTTOM - (listTop - BLEED)));
        if (viewport.w <= 0 || viewport.h <= 0) return;

        // ---- reflow: columns and card size from this frame's width ----
        int gridX = content.x + PAD, gridW = Math.max(0, content.w - PAD * 2);
        int columns = (gridW - GAP) / 2 >= MIN_COLUMN ? 2 : 1;
        int leftW = columns == 2 ? (gridW - GAP) / 2 : gridW;
        int rightX = gridX + leftW + GAP, rightW = gridW - leftW - GAP;
        int descW = Math.max(0, leftW - CARD_PAD * 2);
        int lines = 1;
        for (var entry : modules) {
            if (descLines(entry, descW).length > 1) {
                lines = 2;
                break;
            }
        }
        double cardHeight = gui.glide("pvpGrid.cardHeight", CARD_H + (lines - 1) * LINE_STEP, 16);
        int cardH = (int) Math.round(cardHeight);
        float secondLine = (float) Math.clamp((cardHeight - CARD_H) / LINE_STEP, 0, 1);

        int rows = (modules.size() + columns - 1) / columns;
        int listH = rows == 0 ? 0 : rows * (cardH + GAP) - GAP;
        int max = Math.max(0, listH + BLEED * 2 - viewport.h);

        // ---- scroll: eased glide toward the target, rubber band at the ends ----
        int target = Math.clamp(gui.gridScroll.getOrDefault(key, 0), 0, max);
        gui.gridScroll.put(key, target);
        double shown = Math.clamp(gui.glide("pvpGrid.scroll/" + key, target, 14), 0, max);
        double stretch = gui.ease(hover, STRETCH, 0, 9);
        final String scrollKey = key;
        final int scrollMax = max;
        var wheelArea = new DashboardBase.Box(content.x, viewport.y, content.w, viewport.h);
        gui.scrollers.add(new DashboardBase.Scroll(wheelArea, delta -> scroll(scrollKey, scrollMax, delta), delta -> scrollMax > 0));

        if (modules.isEmpty()) {
            drawEmpty(viewport, searching, query, pointerFree);
            return;
        }

        boolean overGrid = pointerFree && viewport.has(gui.mouseX, gui.mouseY);
        int offset = (int) Math.round(shown + stretch);
        int firstRow = Math.max(0, (offset - BLEED) / (cardH + GAP));
        gui.clip(viewport);
        try {
            for (int i = 0; i < modules.size(); i++) {
                int row = i / columns, column = i % columns;
                int y = viewport.y + BLEED + row * (cardH + GAP) - offset;
                if (y + cardH + BLEED < viewport.y || y - BLEED > viewport.bottom()) continue;
                int order = Math.clamp((long) (row - firstRow) * columns + column, 0, STAGGER_MAX);
                double reveal = reveal(order);
                if (reveal <= 0.001) continue;
                int rise = (int) Math.round(RISE * (1 - reveal));
                var card = new DashboardBase.Box(column == 0 ? gridX : rightX, y + rise, column == 0 ? leftW : rightW, cardH);
                if (card.w < 48) continue;
                double phase = (columns == 2 ? column : 0) * .5 + row * .08;
                drawCard(card, modules.get(i), (float) reveal, overGrid, phase, needle, searching, secondLine);
            }
        } finally {
            gui.unclip();
        }

        // ---- edge fades into the window colour ----
        float topFade = (float) Math.clamp(shown / 24.0, 0, 1);
        float bottomFade = (float) Math.clamp((max - shown) / 24.0, 0, 1);
        int window = gui.windowFill;
        float windowAlpha = (window >>> 24) / 255f;
        if (topFade > .01f) {
            gui.gradient(viewport.x, viewport.y, viewport.w, FADE,
                DashboardBase.alpha(window, windowAlpha * topFade), window & 0xFFFFFF);
        }
        if (bottomFade > .01f) {
            gui.gradient(viewport.x, viewport.bottom() - FADE, viewport.w, FADE,
                window & 0xFFFFFF, DashboardBase.alpha(window, windowAlpha * bottomFade));
        }

        drawScrollbar(content, viewport, key, shown, max, listH + BLEED * 2, pointerFree);
    }

    // =====================================================================
    // Header
    // =====================================================================

    private void drawSearch(DashboardBase.Box field, boolean pointerFree) {
        if (field.w <= 0) return;
        boolean focused = gui.edit != null && "pvp-search".equals(gui.edit.id);
        if (focused) gui.edit.box = field;
        boolean over = pointerFree && field.has(gui.mouseX, gui.mouseY);
        float lit = (float) gui.ease(hover, "pvpGrid.search", over ? 1 : 0, 16);
        float focus = (float) gui.ease(hover, "pvpGrid.searchFocus", focused ? 1 : 0, 18);

        // Focus ring: a soft accent halo outside a crisp accent border.
        if (focus > .01f) {
            var ring = new DashboardBase.Box(field.x - 3, field.y - 3, field.w + 6, field.h + 6);
            gui.plate(ring, RADIUS_PILL + 3, 0, 0, DashboardBase.alpha(gui.accent, .28f * focus));
        }
        int fill = lerp(gui.cardFill, gui.cardHover, Math.max(lit, focus));
        int border = lerp(gui.cardBorder, DashboardBase.alpha(gui.ink, .14f), lit);
        border = lerp(border, DashboardBase.alpha(gui.accent, .85f), focus);
        gui.plate(field, RADIUS_PILL, fill, fill, border);

        // Magnifier: a 2 px ring and a short diagonal handle.
        int cy = field.y + field.h / 2;
        int iconColor = lerp(gui.muted, gui.ink, Math.max(lit * .5f, focus * .6f));
        iconColor = lerp(iconColor, gui.accent, focus * .5f);
        drawMagnifier(field.x + 12, cy - 6, 10, iconColor);

        String typed = focused ? gui.edit.text : gui.search == null ? "" : gui.search;
        int textX = field.x + 32;
        boolean clearable = !typed.isEmpty();
        boolean hint = !clearable && !focused && field.w >= 184;
        String shortcut = "Ctrl F";
        int shortcutW = gui.textWidth(shortcut, TYPE_MICRO, true) + 12;
        int available = field.right() - textX - (clearable ? 32 : hint ? shortcutW + 16 : 12);
        int textY = textTop(cy, TYPE_BODY, false);
        if (typed.isEmpty()) {
            String placeholder = gui.fit("Search modules...", Math.max(0, available), TYPE_BODY, false);
            gui.text(placeholder, textX, textY, TYPE_BODY, lerp(gui.faint, gui.muted, Math.max(lit, focus)), false);
        } else {
            String visible = focused ? tail(typed, available, TYPE_BODY) : gui.fit(typed, available, TYPE_BODY, false);
            gui.text(visible, textX, textY, TYPE_BODY, gui.ink, false);
            if (focused) textX += gui.textWidth(visible, TYPE_BODY, false);
        }
        if (focused && ((gui.frameTime / 530_000_000L) & 1L) == 0) {
            gui.fill(textX + 1, cy - 7, 1, 14, gui.accent);
        }

        // Keyboard hint while idle.
        if (hint) {
            float a = 1 - lit * .4f;
            var chip = new DashboardBase.Box(field.right() - 8 - shortcutW, cy - 9, shortcutW, 18);
            gui.plate(chip, RADIUS_CHIP - 1, DashboardBase.alpha(gui.ink, .05f * a), DashboardBase.alpha(gui.ink, .05f * a),
                DashboardBase.alpha(gui.ink, .08f * a));
            gui.text(shortcut, chip.x + 6, textTop(cy, TYPE_MICRO, true), TYPE_MICRO, fade(gui.faint, a), true);
        }

        gui.tap(field, gui::focusSearch, null);
        if (clearable) {
            var clear = new DashboardBase.Box(field.right() - 28, field.y + 6, 20, 20);
            boolean overClear = pointerFree && clear.has(gui.mouseX, gui.mouseY);
            float clearLit = (float) gui.ease(hover, "pvpGrid.searchClear", overClear ? 1 : 0, 18);
            if (clearLit > .01f) {
                int chip = DashboardBase.alpha(gui.ink, .08f * clearLit);
                gui.plate(clear, RADIUS_CHIP, chip, chip, 0);
            }
            String cross = "×";
            gui.text(cross, clear.x + (clear.w - gui.textWidth(cross, 14, false)) / 2, textTop(cy, 14, false), 14,
                lerp(gui.muted, gui.ink, clearLit), false);
            gui.tap(clear, () -> {
                clearSearch();
                gui.focusSearch();
            }, null);
        }
    }

    /** Page title with a count on its baseline ("24 modules · 3 on", or "5 results" while searching). */
    private void drawTitle(int x, int centre, int maxRight, String title, boolean searching, List<KothCatalog.Entry> modules) {
        int room = Math.max(0, maxRight - x);
        String shownTitle = gui.fit(title, room, TYPE_TITLE, true);
        gui.text(shownTitle, x, textTop(centre, TYPE_TITLE, true), TYPE_TITLE, gui.ink, true);

        int count = modules.size();
        String label;
        if (searching) {
            label = count == 1 ? "1 result" : count + " results";
        } else {
            int on = 0;
            for (var entry : modules) if (gui.moduleEnabled(entry.name())) on++;
            label = count == 1 ? "1 module" : count + " modules";
            if (on > 0) label += " · " + on + " on";
        }
        int after = x + gui.textWidth(shownTitle, TYPE_TITLE, true) + 12;
        if (after + gui.textWidth(label, TYPE_LABEL, false) > maxRight) return;
        // Sit on the title's baseline: align the bottoms of the capitals.
        int baseline = centre + Math.round(capHeight(TYPE_TITLE, true) / 2f);
        int labelCentre = baseline - Math.round(capHeight(TYPE_LABEL, false) / 2f);
        gui.text(label, after, textTop(labelCentre, TYPE_LABEL, false), TYPE_LABEL, searching ? gui.muted : gui.faint, false);
    }

    // =====================================================================
    // Cards
    // =====================================================================

    /** Height of a card with a two-line description, for pages that place their own module cards. */
    static final int TALL_CARD_H = CARD_H + LINE_STEP;

    /** One module card on another page, with the same look and clicks as in the grid. */
    void card(DashboardBase.Box card, KothCatalog.Entry entry, boolean hoverable) {
        drawCard(card, entry, 1f, hoverable && pointerFree(), 0, "", false, 1f);
    }

    private void drawCard(DashboardBase.Box card, KothCatalog.Entry entry, float reveal, boolean overGrid, double phase,
                          String needle, boolean searching, float secondLine) {
        String name = entry.name();
        boolean implemented = gui.moduleImplemented(name);
        boolean on = implemented && gui.moduleEnabled(name);
        boolean selected = name.equals(gui.settingsModule);
        float dim = implemented ? 1f : .5f;

        boolean over = overGrid && card.has(gui.mouseX, gui.mouseY);
        float lit = (float) gui.ease(hover, "pvpGrid.card/" + name, over ? 1 : 0, 16);
        float pick = (float) gui.ease(hover, "pvpGrid.pick/" + name, selected ? 1 : 0, 14);
        float active = (float) gui.glide("pvpGrid.on/" + name, on ? 1 : 0, 14);

        // ---- surface: lift shadow, selection glow, fill (hover + enabled tint), border ----
        if (lit > .01f) {
            int shadow = DashboardBase.alpha(0xFF000000, (gui.light ? .07f : .30f) * lit * reveal);
            gui.plate(new DashboardBase.Box(card.x, card.y + 2, card.w, card.h), RADIUS_CARD, shadow, shadow, 0);
        }
        if (pick > .01f) gui.glow(card, RADIUS_CARD, gui.accent, .22f * pick * reveal);
        int fill = lerp(gui.cardFill, gui.cardHover, lit * (implemented ? 1f : .5f));
        fill = tint(fill, gui.accent, (gui.light ? .045f : .06f) * active);
        if (!implemented) fill = fade(fill, .6f);
        int border = lerp(gui.cardBorder, DashboardBase.alpha(gui.ink, gui.light ? .16f : .13f), lit);
        border = lerp(border, DashboardBase.alpha(gui.accent, .32f + .10f * lit), active * (1 - pick));
        border = lerp(border, DashboardBase.alpha(gui.accent, .90f), pick);
        gui.plate(card, RADIUS_CARD, fade(fill, reveal), fade(fill, reveal), fade(border, reveal));

        float textAlpha = reveal * dim;
        int nameCy = card.y + NAME_CY;

        // ---- switch, on the name row ----
        var track = new DashboardBase.Box(card.right() - CARD_PAD - SWITCH_W, nameCy - SWITCH_H / 2, SWITCH_W, SWITCH_H);
        drawSwitch(track, active, lit, reveal * (implemented ? 1f : .45f), phase);

        int nameX = card.x + CARD_PAD;
        int nameRight = track.x - 12;

        // ---- tag before the switch: the page while searching, "Unavailable" on hover when not implemented ----
        String tag = !implemented && lit > .05f ? "Unavailable" : searching ? KothPvpGui.pageOf(entry.category()) : null;
        if (tag != null) {
            int tagW = gui.textWidth(tag, TYPE_MICRO, false);
            if (nameRight - tagW - 8 - nameX >= 96) {
                float tagAlpha = reveal * (!implemented && !searching ? lit : 1f);
                gui.text(tag, nameRight - tagW, textTop(nameCy, TYPE_MICRO, false), TYPE_MICRO, fade(gui.faint, tagAlpha), false);
                nameRight -= tagW + 8;
            }
        }

        // ---- key badge before the name ----
        boolean listening = gui.listeningForBind(name);
        String bind = listening ? "PRESS A KEY" : gui.bindLabel(name);
        if (!bind.isEmpty()) {
            int badgeW = Math.max(BADGE_H, gui.textWidth(bind, TYPE_MICRO, true) + 12);
            if (nameX + badgeW + 48 <= nameRight) {
                var badge = new DashboardBase.Box(nameX, nameCy - BADGE_H / 2, badgeW, BADGE_H);
                int chipFill, chipBorder, chipText;
                if (listening) {
                    float pulse = gui.settings.preferences.motion
                        ? (float) (.5 + .5 * Math.sin(gui.frameTime / 1_000_000_000.0 * 6.0)) : 1f;
                    chipFill = DashboardBase.alpha(gui.accent, .12f + .10f * pulse);
                    chipBorder = DashboardBase.alpha(gui.accent, .45f + .40f * pulse);
                    chipText = gui.accent;
                } else {
                    chipFill = DashboardBase.alpha(gui.ink, .06f + .03f * lit);
                    chipBorder = DashboardBase.alpha(gui.ink, .08f);
                    chipText = gui.muted;
                }
                gui.plate(badge, RADIUS_CHIP, fade(chipFill, textAlpha), fade(chipFill, textAlpha), fade(chipBorder, textAlpha));
                gui.text(bind, badge.x + (badge.w - gui.textWidth(bind, TYPE_MICRO, true)) / 2,
                    textTop(nameCy, TYPE_MICRO, true), TYPE_MICRO, fade(chipText, textAlpha), true);
                nameX = badge.right() + 8;
            }
        }

        // ---- name (search match in the accent) ----
        String shownName = gui.fit(KothCatalog.displayName(name), Math.max(0, nameRight - nameX - gui.betaRoom(name)), TYPE_HEADING, true);
        drawMarked(shownName, nameX, nameCy, TYPE_HEADING, true, fade(gui.ink, textAlpha), needle, textAlpha, true);
        gui.drawBeta(name, nameX + gui.textWidth(shownName, TYPE_HEADING, true), nameCy, textAlpha);

        // ---- description, at most two lines ----
        String[] description = descLines(entry, Math.max(0, card.w - CARD_PAD * 2));
        int descX = card.x + CARD_PAD;
        drawMarked(description[0], descX, card.y + DESC_CY, TYPE_BODY, false, fade(gui.muted, textAlpha), needle, textAlpha, false);
        if (description.length > 1 && secondLine > .01f) {
            float a = textAlpha * secondLine;
            drawMarked(description[1], descX, card.y + DESC_CY + LINE_STEP, TYPE_BODY, false, fade(gui.muted, a), needle, a, false);
        }

        gui.tap(card, () -> gui.toggle(name), () -> gui.openSettings(name), () -> gui.listenForBind(name));
    }

    /**
     * Pill switch: a neutral track and knob when off; the accent track (gradient phase) and a white knob when on.
     * The knob stretches a little while it travels.
     */
    private void drawSwitch(DashboardBase.Box track, float t, float lit, float opacity, double phase) {
        int radius = SWITCH_H / 2;
        int offTrack = DashboardBase.alpha(gui.ink, .11f + .04f * lit);
        gui.plate(track, radius, fade(offTrack, opacity * (1 - t)), fade(offTrack, opacity * (1 - t)), 0);
        if (t > .01f) {
            int accent = gui.accentAt(phase % 1.0);
            gui.fadingPanel(track.x, track.y, track.w, track.h, radius, accent, 0, Math.round(255 * t * opacity));
        }
        int knob = SWITCH_H - KNOB_INSET * 2;
        int squish = Math.round(16 * t * (1 - t));
        int knobW = knob + squish;
        int kx = track.x + KNOB_INSET + Math.round((track.w - KNOB_INSET * 2 - knobW) * t);
        int offKnob = gui.light ? 0xFFFFFFFF : lerp(gui.muted, gui.ink, .6f);
        int knobColor = fade(lerp(offKnob, 0xFFFFFFFF, t), opacity);
        int knobBorder = gui.light ? fade(DashboardBase.alpha(0xFF000000, .14f * (1 - t)), opacity) : 0;
        gui.plate(new DashboardBase.Box(kx, track.y + KNOB_INSET, knobW, knob), knob / 2, knobColor, knobColor, knobBorder);
    }

    // =====================================================================
    // Empty state and scrollbar
    // =====================================================================

    private void drawEmpty(DashboardBase.Box viewport, boolean searching, String query, boolean pointerFree) {
        float a = (float) reveal(0);
        int cx = viewport.x + viewport.w / 2;
        int cy = viewport.y + Math.clamp(viewport.h / 2 - 40, 24, 160);
        int rise = Math.round(RISE * (1 - a));
        cy += rise;

        // Icon: a soft disc with a magnifier.
        var disc = new DashboardBase.Box(cx - 24, cy - 24, 48, 48);
        gui.plate(disc, 24, DashboardBase.alpha(gui.ink, .05f * a), DashboardBase.alpha(gui.ink, .05f * a),
            DashboardBase.alpha(gui.ink, .08f * a));
        drawMagnifier(cx - 9, cy - 9, 16, fade(gui.muted, a));

        int width = Math.max(0, viewport.w - 48);
        String headline = gui.fit("No modules found", width, TYPE_HEADING, true);
        String hint = searching
            ? "Nothing matches “" + query + "”. Try another name or a word from a description."
            : "This category has no modules yet.";
        hint = gui.fit(hint, width, TYPE_BODY, false);
        gui.text(headline, cx - gui.textWidth(headline, TYPE_HEADING, true) / 2, textTop(cy + 44, TYPE_HEADING, true),
            TYPE_HEADING, fade(gui.ink, a), true);
        gui.text(hint, cx - gui.textWidth(hint, TYPE_BODY, false) / 2, textTop(cy + 68, TYPE_BODY, false),
            TYPE_BODY, fade(gui.muted, a), false);

        if (!searching) return;
        String label = "Clear search";
        int bw = gui.textWidth(label, TYPE_BODY, true) + 32;
        var button = new DashboardBase.Box(cx - bw / 2, cy + 88, bw, 32);
        boolean over = pointerFree && button.has(gui.mouseX, gui.mouseY);
        float lit = (float) gui.ease(hover, "pvpGrid.emptyClear", over ? 1 : 0, 16);
        int fill = lerp(DashboardBase.alpha(gui.accent, .14f), DashboardBase.alpha(gui.accent, .24f), lit);
        int border = DashboardBase.alpha(gui.accent, .40f + .30f * lit);
        gui.plate(button, RADIUS_PILL, fade(fill, a), fade(fill, a), fade(border, a));
        gui.text(label, button.x + 16, textTop(button.y + button.h / 2, TYPE_BODY, true), TYPE_BODY, fade(gui.accent, a), true);
        gui.tap(button, this::clearSearch, null);
    }

    /** Thin thumb in the right padding; fades in only while the list overflows, wider on hover or while scrolling. */
    private void drawScrollbar(DashboardBase.Box content, DashboardBase.Box viewport, String key, double shown, int max,
                               int total, boolean pointerFree) {
        float need = (float) gui.ease(hover, "pvpGrid.bar", max > 0 ? 1 : 0, 10);
        if (need <= .01f || max <= 0) return;
        var track = new DashboardBase.Box(content.right() - 15, viewport.y + BLEED, 6, Math.max(0, viewport.h - BLEED * 2));
        if (track.h < 32) return;
        var reach = new DashboardBase.Box(track.x - 4, track.y, track.w + 8, track.h);
        boolean over = pointerFree && reach.has(gui.mouseX, gui.mouseY);
        boolean scrolling = gui.frameTime - lastScroll < 700_000_000L;
        float lit = (float) gui.ease(hover, "pvpGrid.barLit", over ? 1 : scrolling ? .6 : 0, 12);

        int length = Math.clamp((long) track.h * viewport.h / Math.max(1, total), 32, track.h);
        int thumbY = track.y + (int) Math.round((track.h - length) * Math.clamp(shown / max, 0, 1));
        int w = 3 + Math.round(2 * lit);
        int x = track.x + (track.w - w) / 2;
        if (lit > .01f) {
            int groove = DashboardBase.alpha(gui.ink, .05f * lit * need);
            gui.plate(new DashboardBase.Box(x, track.y, w, track.h), w / 2, groove, groove, 0);
        }
        int color = DashboardBase.alpha(gui.ink, (.16f + .22f * lit) * need);
        gui.plate(new DashboardBase.Box(x, thumbY, w, length), w / 2, color, color, 0);

        final int travel = track.h - length;
        gui.tap(reach, () -> {
            double at = travel <= 0 ? 0 : (gui.mouseY - track.y - length / 2.0) / travel;
            gui.gridScroll.put(key, (int) Math.round(Math.clamp(at, 0, 1) * max));
            lastScroll = System.nanoTime();
        }, null);
    }

    // =====================================================================
    // Behaviour
    // =====================================================================

    /** Moves the scroll target; pushing past an end stretches the list a little and springs back. */
    private void scroll(String key, int max, int delta) {
        long next = (long) gui.gridScroll.getOrDefault(key, 0) + delta;
        if ((next < 0 || next > max) && gui.settings.preferences.motion) {
            double over = next < 0 ? next : next - max;
            double current = hover.getOrDefault(STRETCH, 0d);
            current += over * .35 * (1 - Math.min(1, Math.abs(current) / STRETCH_MAX));
            hover.put(STRETCH, Math.clamp(current, -STRETCH_MAX, STRETCH_MAX));
        }
        gui.gridScroll.put(key, Math.clamp(next, 0, max));
        lastScroll = System.nanoTime();
    }

    private void clearSearch() {
        if (gui.edit != null && "pvp-search".equals(gui.edit.id)) gui.edit.set("");
        gui.search = "";
        gui.gridScroll.clear();
    }

    /** Whether the mouse may hover this part (not over a popup, the colour picker, the sidebar or the settings panel). */
    private boolean pointerFree() {
        return gui.popup == null && gui.colorPicker == null
            && !(gui.settingsBox != null && gui.settingsBox.has(gui.mouseX, gui.mouseY))
            && !(gui.sidebarBox != null && gui.sidebarBox.has(gui.mouseX, gui.mouseY));
    }

    /** Stagger-in progress (eased 0..1) of the card at a position in reading order. */
    private double reveal(int order) {
        if (!gui.settings.preferences.motion) return 1;
        double elapsed = (gui.frameTime - staggerStart) / 1_000_000.0 - order * STAGGER_STEP;
        double t = Math.clamp(elapsed / STAGGER_MS, 0, 1);
        return 1 - Math.pow(1 - t, 3);
    }

    // =====================================================================
    // Text
    // =====================================================================

    /** A module description wrapped to at most two lines at TYPE_BODY; the second line ends with … when cut. */
    private String[] descLines(KothCatalog.Entry entry, int width) {
        String value = gui.moduleDescription(entry);
        String cacheKey = gui.typography.family() + "|" + width + "|" + value;
        String[] cached = wrapCache.get(cacheKey);
        if (cached != null) return cached;
        if (wrapCache.size() > 768) wrapCache.clear();
        String[] lines = wrapTwo(value == null ? "" : value.strip(), width);
        wrapCache.put(cacheKey, lines);
        return lines;
    }

    private String[] wrapTwo(String value, int width) {
        if (width <= 0 || value.isEmpty()) return new String[] {""};
        if (gui.textWidth(value, TYPE_BODY, false) <= width) return new String[] {value};
        String[] words = value.split(" +");
        StringBuilder first = new StringBuilder();
        int used = 0;
        for (; used < words.length; used++) {
            String candidate = first.isEmpty() ? words[used] : first + " " + words[used];
            if (gui.textWidth(candidate, TYPE_BODY, false) > width) break;
            first.setLength(0);
            first.append(candidate);
        }
        if (first.isEmpty()) return new String[] {gui.fit(value, width, TYPE_BODY, false)};
        if (used >= words.length) return new String[] {first.toString()};
        List<String> rest = new ArrayList<>();
        for (int i = used; i < words.length; i++) rest.add(words[i]);
        return new String[] {first.toString(), gui.fit(String.join(" ", rest), width, TYPE_BODY, false)};
    }

    /**
     * Draws a label whose capitals are centred on {@code centre}, with the first match of {@code needle} in the
     * accent colour (and, when {@code chip}, on a faint accent highlight).
     */
    private void drawMarked(String value, int x, int centre, int size, boolean bold, int color, String needle, float alpha,
                            boolean chip) {
        if (value.isEmpty()) return;
        int top = textTop(centre, size, bold);
        String lower = value.toLowerCase(Locale.ROOT);
        int at = needle.isEmpty() || lower.length() != value.length() ? -1 : lower.indexOf(needle);
        if (at < 0) {
            gui.text(value, x, top, size, color, bold);
            return;
        }
        int end = at + needle.length();
        String before = value.substring(0, at), match = value.substring(at, end), after = value.substring(end);
        int mx = x + gui.textWidth(before, size, bold);
        int mw = gui.textWidth(match, size, bold);
        if (chip) {
            int h = Math.round(capHeight(size, bold)) + 8;
            int mark = DashboardBase.alpha(gui.accent, .16f * alpha);
            gui.plate(new DashboardBase.Box(mx - 2, centre - h / 2, mw + 4, h), 4, mark, mark, 0);
        }
        if (!before.isEmpty()) gui.text(before, x, top, size, color, bold);
        gui.text(match, mx, top, size, fade(gui.accent, alpha), bold);
        if (!after.isEmpty()) gui.text(after, mx + mw, top, size, color, bold);
    }

    /** A magnifier glyph: a 2 px ring of {@code size} at (x, y) and a short diagonal handle. */
    private void drawMagnifier(int x, int y, int size, int color) {
        gui.plate(new DashboardBase.Box(x, y, size, size), size / 2, 0, 0, color);
        gui.plate(new DashboardBase.Box(x + 1, y + 1, size - 2, size - 2), size / 2 - 1, 0, 0, color);
        int handle = Math.max(3, size / 3);
        for (int i = 0; i < handle; i++) gui.fill(x + size - 2 + i, y + size - 2 + i, 2, 2, color);
    }

    /** Top of a label whose capitals are centred on {@code centre}. */
    private int textTop(int centre, int size, boolean bold) {
        String key = gui.typography.family() + "/" + size + (bold ? "b" : "r");
        Float middle = capMiddle.get(key);
        if (middle == null) {
            middle = gui.typography.capMiddle(size, bold);
            capMiddle.put(key, middle);
        }
        return Math.round(centre - middle);
    }

    /** Approximate height of the capitals of a font size (about 0.72 em for the UI fonts). */
    private static float capHeight(int size, boolean bold) {
        return size * (bold ? .73f : .72f);
    }

    /** The end of a text that fits a width (for the field being typed in), with a leading ellipsis. */
    private String tail(String value, int width, int size) {
        if (width <= 0) return "";
        if (gui.textWidth(value, size, false) <= width) return value;
        String shortened = value;
        while (!shortened.isEmpty() && gui.textWidth("…" + shortened, size, false) > width) {
            shortened = shortened.substring(shortened.offsetByCodePoints(0, 1));
        }
        return "…" + shortened;
    }

    // =====================================================================
    // Colour
    // =====================================================================

    /** Multiplies a colour's alpha. */
    private static int fade(int color, float amount) {
        float a = (color >>> 24) / 255f * Math.clamp(amount, 0f, 1f);
        return (color & 0xFFFFFF) | Math.round(255 * a) << 24;
    }

    /** Moves a colour's RGB toward another colour, keeping its alpha. */
    private static int tint(int color, int toward, float amount) {
        int mixed = lerp(color | 0xFF000000, toward | 0xFF000000, amount);
        return (mixed & 0xFFFFFF) | (color & 0xFF000000);
    }

    /** ARGB interpolation (alpha included, unlike DashboardBase.mix). */
    private static int lerp(int a, int b, float t) {
        float k = Math.clamp(t, 0f, 1f);
        int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return Math.round(aa + (ba - aa) * k) << 24 | Math.round(ar + (br - ar) * k) << 16
            | Math.round(ag + (bg - ag) * k) << 8 | Math.round(ab + (bb - ab) * k);
    }
}
