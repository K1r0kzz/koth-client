package dev.koth.ui.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.config.KothCatalog;
import dev.koth.module.KothRuntimeModules;
import dev.koth.ui.KothUiSounds;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The floating settings panel beside the KOTH PvP GUI window ("Aura" panel of the reference).
 *
 * <p>Header: module name, its description (or the bind prompt while listening), the module switch, a key badge and
 * three round buttons (bind, reset, close). Body: one row per visible setting on a 4 px rhythm, in its own clipped,
 * eased scroll. The shell fades and slides in with {@code gui.panelSlide}; the header and then each row fade in a
 * little later, from {@code gui.settingsOpenedAt}.
 */
final class PvpSettingsPanel {
    // ---- layout (logical pixels; every size is a multiple of KothPvpGui.GRID) ----
    private static final int RADIUS = KothPvpGui.RADIUS_CARD + 4;
    private static final int PAD = KothPvpGui.PAD;
    private static final int GAP = KothPvpGui.GAP;
    private static final int HEAD_TOP = 20, TITLE_H = 24, DESC_GAP = 4, DESC_LINE = 16, DESC_MAX = 2, HEAD_BOTTOM = 12;
    private static final int BODY_TOP = 16, BODY_BOTTOM = 24, BODY_INSET = 8;
    /** Label line of a setting and the space between it and its control. */
    private static final int LABEL_H = 16, LABEL_GAP = 8;
    private static final int CHECK_H = 24, SLIDER_H = 16, SEG_H = 28, FIELD_H = 32, TAG_H = 24, TAG_GAP = 8, LOCKED_H = 20;
    private static final int SWITCH_W = 28, SWITCH_H = 16, HEAD_SWITCH_W = 36, HEAD_SWITCH_H = 20;
    private static final int LIGHT = 12, LIGHT_GAP = 8, BADGE_H = 20;
    private static final int KNOB = 12;

    // ---- type ----
    private static final int TITLE_SIZE = KothPvpGui.TYPE_HEADING + 3;
    private static final int LABEL_SIZE = KothPvpGui.TYPE_BODY + 1;
    private static final int BODY_SIZE = KothPvpGui.TYPE_BODY;
    private static final int SMALL = KothPvpGui.TYPE_LABEL;
    private static final int MICRO = KothPvpGui.TYPE_MICRO;

    // ---- fixed colours: the traffic-light buttons and the text that sits on an accent fill ----
    private static final int GREEN = 0xFF2EC95C;
    private static final int YELLOW = 0xFFF6B52E;
    private static final int RED = 0xFFF05252;
    private static final int SHADE = 0xFF000000;
    private static final int ON_DARK = 0xFFFFFFFF;
    private static final int ON_LIGHT = 0xFF111114;

    private final KothPvpGui gui;
    /** Hover progress per element (keys prefixed "pvpset/h/"). */
    private final Map<String, Double> hover = new HashMap<>();
    /** Wrapped header descriptions by text and width. */
    private final Map<String, List<String>> wrapped = new HashMap<>();
    private long shownOpenedAt = Long.MIN_VALUE;

    // ---- per frame ----
    /** Opacity every colour this panel paints is multiplied by (shell slide x content / row reveal). */
    private float fade = 1;
    private boolean live;
    private int acc;
    private int panelFill;
    private String tipTitle, tipText;
    private boolean tipChanged;
    private DashboardBase.Box tipRow;
    private String headerTip;
    private DashboardBase.Box headerTipAnchor;
    /** Hover keys of the tooltips shown last frame, so a tooltip fades in again each time it appears. */
    private String lastDescKey, lastHeaderKey;

    PvpSettingsPanel(KothPvpGui gui) {
        this.gui = gui;
    }

    // =====================================================================
    // Panel
    // =====================================================================

    void draw(DashboardBase.Box panel, KothCatalog.Entry entry) {
        if (panel == null || entry == null) return;
        String name = entry.name();
        long opened = gui.settingsOpenedAt;
        if (shownOpenedAt != opened) {
            // A freshly opened panel starts at the top instead of gliding from the last module's scroll.
            shownOpenedAt = opened;
            gui.glideValues.remove(scrollKey(name));
        }

        // Shell: follows the frame's slide (so switching modules keeps it in place); from behind the window's edge
        // when it sits beside it, from the right when it overlaps the window.
        double slide = Math.clamp(gui.panelSlide, 0, 1);
        float shell = (float) (slide * slide * (3 - 2 * slide));
        int dx = (int) Math.round((gui.panelBesideWindow ? -20 : 20) * (1 - slide));
        DashboardBase.Box box = new DashboardBase.Box(panel.x + dx, panel.y, panel.w, panel.h);
        live = gui.popup == null && gui.colorPicker == null;
        acc = gui.accentAt(0);
        panelFill = gui.cardFill | 0xFF000000;
        tipTitle = null;
        tipText = null;
        tipChanged = false;
        tipRow = null;
        headerTip = null;
        headerTipAnchor = null;
        fade = shell;
        if (fade <= .01f) return;

        if (shell > .5f && gui.fade > .5f) gui.paint.dialogShadow(gui.graphics, box.x, box.y, box.w, box.h);
        round(box, RADIUS, panelFill, gui.cardBorder);
        // Over the window (narrow screens) the panel swallows clicks and the wheel, so nothing below reacts.
        if (!gui.panelBesideWindow) gui.tap(box, () -> { }, () -> { });
        gui.scrollers.add(new DashboardBase.Scroll(box, delta -> { }, delta -> true));

        float content = (float) gui.progress(opened + 60_000_000L, 260);
        fade = shell * content;
        int header = drawHeader(box, entry, content);
        drawBody(box, entry, header, shell);

        fade = shell;
        String descKey = tipText == null ? null : "desc/" + tipTitle;
        String headerKey = headerTip == null ? null : "htip/" + headerTip;
        if (lastDescKey != null && !lastDescKey.equals(descKey)) hover.remove("pvpset/h/" + lastDescKey);
        if (lastHeaderKey != null && !lastHeaderKey.equals(headerKey)) hover.remove("pvpset/h/" + lastHeaderKey);
        lastDescKey = descKey;
        lastHeaderKey = headerKey;
        drawDescription(box, header);
        drawHeaderTip(box);
    }

    // =====================================================================
    // Header: name, description, switch, key badge, bind / reset / close
    // =====================================================================

    private int drawHeader(DashboardBase.Box box, KothCatalog.Entry entry, float reveal) {
        String name = entry.name();
        int innerW = box.w - PAD * 2;
        List<String> lines = wrapLines(gui.moduleDescription(entry), innerW, BODY_SIZE, DESC_MAX);
        int lineCount = Math.max(1, lines.size());
        int header = HEAD_TOP + TITLE_H + DESC_GAP + lineCount * DESC_LINE + HEAD_BOTTOM;

        int shift = Math.round(8 * (1 - reveal));
        int left = box.x + PAD + shift;
        int top = box.y + HEAD_TOP;
        int cy = top + TITLE_H / 2;
        int right = box.right() - PAD;

        DashboardBase.Box close = new DashboardBase.Box(right - LIGHT, cy - LIGHT / 2, LIGHT, LIGHT);
        DashboardBase.Box reset = new DashboardBase.Box(close.x - LIGHT_GAP - LIGHT, close.y, LIGHT, LIGHT);
        DashboardBase.Box bind = new DashboardBase.Box(reset.x - LIGHT_GAP - LIGHT, close.y, LIGHT, LIGHT);

        boolean listening = gui.listeningForBind(name);
        String bound = gui.bindLabel(name);
        boolean bindable = KothRuntimeModules.hasModuleKey(name);
        String bindTip = !bindable ? "This module has no keybind"
            : listening ? "Listening: press a key or mouse button"
            : bound.isEmpty() ? "Bind a key" : "Bound to " + bound + " · right-click clears";
        Runnable unbind = bound.isEmpty() ? null : () -> {
            KothRuntimeModules.setModuleKey(name, -1);
            gui.settings.save();
            KothUiSounds.keyLatch();
        };
        float pulse = pulse();
        light(close, RED, "✕", "Close", "close", gui::closeSettings, null, 0);
        light(reset, YELLOW, "↺", "Reset all settings", "reset", () -> gui.resetModule(entry), null, 0);
        light(bind, GREEN, "⌨", bindTip, "bind", () -> gui.listenForBind(name), unbind, listening ? pulse : 0);

        // Module switch.
        DashboardBase.Box toggle = new DashboardBase.Box(bind.x - 12 - HEAD_SWITCH_W, cy - HEAD_SWITCH_H / 2, HEAD_SWITCH_W, HEAD_SWITCH_H);
        boolean implemented = gui.moduleImplemented(name);
        drawSwitch("hdr/" + name, toggle, gui.moduleEnabled(name), implemented, () -> gui.toggle(name), null);
        if (over(toggle)) {
            headerTip = implemented ? (gui.moduleEnabled(name) ? "Disable" : "Enable") : "Not available in this version";
            headerTipAnchor = toggle;
        }
        int nameRight = toggle.x - 12;

        // Key badge: the bound key, or a pulsing prompt while listening.
        if (listening || !bound.isEmpty()) {
            String badgeText = listening ? "Press a key…" : bound;
            int bw = gui.textWidth(badgeText, MICRO, true) + 16;
            DashboardBase.Box badge = new DashboardBase.Box(nameRight - bw, cy - BADGE_H / 2, bw, BADGE_H);
            boolean overBadge = over(badge);
            float h = hov("badge", overBadge);
            int fill = listening ? DashboardBase.alpha(acc, .16f + .10f * pulse)
                : DashboardBase.alpha(gui.ink, .06f + .05f * h);
            int border = listening ? DashboardBase.alpha(acc, .55f + .40f * pulse) : DashboardBase.alpha(gui.ink, .08f * h);
            round(badge, KothPvpGui.RADIUS_CHIP, fill, border);
            int color = listening ? DashboardBase.mix(gui.ink, acc, .35f) : DashboardBase.mix(gui.muted, gui.ink, h);
            gui.text(badgeText, badge.x + 8, badge.y + (BADGE_H - MICRO) / 2, MICRO, c(color), true);
            gui.tap(badge, () -> gui.listenForBind(name), unbind);
            if (overBadge) { headerTip = bindTip; headerTipAnchor = badge; }
            nameRight = badge.x - 8;
        }

        String title = gui.fit(KothCatalog.displayName(name), Math.max(24, nameRight - left - gui.betaRoom(name)), TITLE_SIZE, true);
        gui.text(title, left, cy - TITLE_SIZE / 2, TITLE_SIZE, c(gui.ink), true);
        gui.drawBeta(name, left + gui.textWidth(title, TITLE_SIZE, true), cy + 1, fade);

        // Description, or what to do while listening for a key.
        int dy = top + TITLE_H + DESC_GAP;
        int textW = innerW - shift;
        if (listening) {
            String first = "Press any key or mouse button to bind";
            String second = "Esc cancels · Backspace clears";
            if (lineCount >= 2) {
                gui.text(gui.fit(first, textW, BODY_SIZE, true), left, dy + 2, BODY_SIZE, c(acc), true);
                gui.text(gui.fit(second, textW, BODY_SIZE, false), left, dy + DESC_LINE + 2, BODY_SIZE, c(gui.muted), false);
            } else {
                gui.text(gui.fit(first + " · Esc cancels", textW, BODY_SIZE, true), left, dy + 2, BODY_SIZE, c(acc), true);
            }
        } else {
            for (int i = 0; i < lines.size(); i++) {
                gui.text(lines.get(i), left, dy + 2 + i * DESC_LINE, BODY_SIZE, c(gui.muted), false);
            }
        }

        // Hairline under the header.
        fillC(box.x + PAD, box.y + header - 1, innerW, 1, DashboardBase.alpha(gui.ink, gui.light ? .08f : .07f));
        return header;
    }

    /** One round "traffic light" button: brightens, rings and shows its glyph stronger on hover. */
    private void light(DashboardBase.Box b, int color, String glyph, String tip, String id, Runnable left, Runnable right, float active) {
        DashboardBase.Box hit = new DashboardBase.Box(b.x - 4, b.y - 4, b.w + 8, b.h + 8);
        boolean overHit = over(hit);
        float h = Math.max(hov("light/" + id, overHit), active);
        int cx = b.x + b.w / 2, cy = b.y + b.h / 2;
        if (h > .01f) {
            gui.softGlow(cx, cy, 32, color, Math.round(90 * h * fade));
            roundAlpha(new DashboardBase.Box(b.x - 3, b.y - 3, b.w + 6, b.h + 6), (b.w + 6) / 2, 0, DashboardBase.alpha(color, .55f), h);
        }
        int fill = DashboardBase.mix(color, ON_DARK, .18f * h);
        round(b, b.w / 2, fill, DashboardBase.mix(color, SHADE, .22f));
        int gw = gui.textWidth(glyph, 8, true);
        gui.text(glyph, cx - gw / 2, cy - 4, 8, c(DashboardBase.alpha(SHADE, .30f + .40f * h)), true);
        if (overHit) { headerTip = tip; headerTipAnchor = b; }
        gui.tap(hit, left, right);
    }

    /** Pill switch: accent when on, knob slides and stretches a little while it travels. */
    private void drawSwitch(String id, DashboardBase.Box b, boolean on, boolean enabled, Runnable flip, Runnable right) {
        float t = (float) gui.glide("pvpset/sw/" + id, on ? 1 : 0, 18);
        float h = hov("sw/" + id, over(b));
        float dim = enabled ? 1f : .45f;
        int off = DashboardBase.mix(panelFill, gui.ink, (gui.light ? .14f : .16f) + .06f * h);
        int on1 = DashboardBase.mix(acc, ON_DARK, .08f * h);
        roundAlpha(b, b.h / 2, DashboardBase.mix(off, on1, t), 0, dim);
        int inset = b.h >= 20 ? 3 : 2;
        int knob = b.h - inset * 2;
        float travel = 4f * t * (1 - t) * 4;
        int kw = knob + Math.round(travel);
        int kx = b.x + inset + Math.round((b.w - inset * 2 - kw) * t);
        int offKnob = gui.light ? panelFill : DashboardBase.mix(gui.muted, gui.ink, .35f);
        int knobColor = DashboardBase.mix(offKnob, onColor(acc), t);
        int ring = gui.light ? DashboardBase.alpha(SHADE, .10f * (1 - t)) : 0;
        roundAlpha(new DashboardBase.Box(kx, b.y + inset, kw, knob), knob / 2, knobColor, ring, dim);
        gui.tap(b, flip, right);
    }

    private void drawHeaderTip(DashboardBase.Box box) {
        if (headerTip == null || headerTipAnchor == null) return;
        float h = hov("htip/" + headerTip, true);
        if (h <= .01f) return;
        int tw = Math.min(box.w - 24, gui.textWidth(headerTip, MICRO, false) + 16);
        int x = Math.clamp(headerTipAnchor.x + headerTipAnchor.w / 2 - tw / 2, box.x + 12, box.right() - 12 - tw);
        DashboardBase.Box tip = new DashboardBase.Box(x, headerTipAnchor.bottom() + 8 - Math.round(3 * (1 - h)), tw, 20);
        roundAlpha(tip, KothPvpGui.RADIUS_CHIP, tooltipFill(), DashboardBase.alpha(gui.ink, .10f), h);
        gui.text(gui.fit(headerTip, tw - 16, MICRO, false), tip.x + 8, tip.y + (20 - MICRO) / 2, MICRO,
            c(DashboardBase.alpha(gui.ink, h)), false);
    }

    // =====================================================================
    // Body: settings list in its own clipped scroll
    // =====================================================================

    private static String scrollKey(String name) { return "pvpset/scroll/" + name; }

    private void drawBody(DashboardBase.Box box, KothCatalog.Entry entry, int header, float shell) {
        String name = entry.name();
        int bodyY = box.y + header;
        DashboardBase.Box body = new DashboardBase.Box(box.x + 1, bodyY, box.w - 2, Math.max(0, box.bottom() - BODY_INSET - bodyY));
        int innerX = box.x + PAD, innerW = box.w - PAD * 2;

        List<List<JsonElement>> shown = new ArrayList<>();
        for (var option : entry.settings()) if (gui.showsSetting(name, option)) shown.add(option);
        int[] heights = new int[shown.size()];
        int content = BODY_TOP + BODY_BOTTOM;
        for (int i = 0; i < shown.size(); i++) {
            heights[i] = measure(name, shown.get(i), innerW);
            content += heights[i] + (i > 0 ? GAP : 0);
        }

        final int max = Math.max(0, content - body.h);
        gui.settingsScroll = Math.clamp(gui.settingsScroll, 0, max);
        double offset = Math.clamp(gui.glide(scrollKey(name), gui.settingsScroll, 18), 0, max);
        gui.scrollers.add(new DashboardBase.Scroll(body,
            delta -> gui.settingsScroll = Math.clamp((long) gui.settingsScroll + delta, 0, max),
            delta -> delta < 0 ? gui.settingsScroll > 0 : gui.settingsScroll < max));

        DashboardBase.Box outer = gui.hitClip;
        gui.clip(body);
        try {
            int y = body.y + BODY_TOP - (int) Math.round(offset);
            if (shown.isEmpty()) {
                String none = "This module has no settings";
                gui.text(none, box.x + (box.w - gui.textWidth(none, BODY_SIZE, false)) / 2, y + 8, BODY_SIZE, c(gui.faint), false);
            }
            for (int i = 0; i < shown.size(); i++) {
                int h = heights[i];
                float reveal = (float) gui.progress(gui.settingsOpenedAt + (90L + Math.min(i, 10) * 24L) * 1_000_000L, 280);
                fade = shell * reveal;
                DashboardBase.Box row = new DashboardBase.Box(innerX + Math.round(12 * (1 - reveal)), y, innerW, h);
                if (fade > .01f && row.bottom() + 8 >= body.y && row.y - 8 <= body.bottom()) drawSetting(entry, shown.get(i), row, body);
                y += h + GAP;
            }
            fade = shell;
            // Soft edges where the list continues above or below.
            int clear = panelFill & 0xFFFFFF;
            if (offset > .5) gui.gradient(body.x, body.y, body.w, 12, c(panelFill), clear);
            if (offset < max - .5) gui.gradient(body.x, body.bottom() - 16, body.w, 16, clear, c(panelFill));
        } finally {
            gui.unclip();
            gui.hitClip = outer;
        }

        // Thin scrollbar, only when the list overflows; a little stronger while the panel is hovered.
        if (max > 0 && body.h > 16) {
            float h = hov("scrollbar", live && box.has(gui.mouseX, gui.mouseY));
            int trackTop = body.y + 4, trackH = body.h - 8;
            int length = Math.max(24, trackH * trackH / Math.max(1, content));
            int ty = trackTop + (int) Math.round((trackH - length) * Math.clamp(offset / max, 0, 1));
            int w = 3;
            round(new DashboardBase.Box(box.right() - 8, ty, w, length), 1, DashboardBase.alpha(gui.ink, .12f + .14f * h), 0);
        }
    }

    // =====================================================================
    // Rows
    // =====================================================================

    private int measure(String name, List<JsonElement> option, int w) {
        String key = DashboardBase.label(option);
        String kind = option.get(1).getAsString();
        boolean editable = !kind.equals("readonly") && KothRuntimeModules.settingEditable(name, key);
        if (!editable) return LOCKED_H;
        int head = LABEL_H + LABEL_GAP;
        return switch (kind) {
            case "check" -> CHECK_H;
            case "number", "range" -> head + SLIDER_H;
            case "select" -> {
                List<String> choices = choices(option);
                yield head + (segmented(choices) ? SEG_H : FIELD_H);
            }
            case "multi" -> head + Math.max(TAG_H, flowHeight(flow(choices(option), 0, 0, w)));
            case "waypoints" -> head + Math.max(1, dev.koth.module.KothWaypoints.here().size()) * 30 - 4;
            case "color", "key", "text", "items", "blocks", "action", "station" -> head + FIELD_H;
            default -> LOCKED_H;
        };
    }

    private static boolean segmented(List<String> choices) {
        return !choices.isEmpty() && choices.size() <= 4;
    }

    private void drawSetting(KothCatalog.Entry entry, List<JsonElement> option, DashboardBase.Box row, DashboardBase.Box body) {
        String name = entry.name();
        String key = DashboardBase.label(option);
        String kind = option.get(1).getAsString();
        var existing = gui.settings.preferences.modules.get(name);
        JsonElement fallback = option.get(2);
        JsonElement saved = existing == null ? fallback : existing.options.getOrDefault(key, fallback);
        JsonElement value = DashboardBase.validOptionValue(kind, KothRuntimeModules.settingValue(name, key, saved), fallback);
        boolean editable = !kind.equals("readonly") && KothRuntimeModules.settingEditable(name, key);
        boolean changed = editable && !(kind.equals("color")
            ? fallback.getAsString().equalsIgnoreCase(value.getAsString()) : fallback.equals(value));
        String id = name + "/" + key;

        // Hovered row: soft highlight, and its description (tooltip here + the frame's hooks).
        DashboardBase.Box area = new DashboardBase.Box(row.x - 12, row.y - 6, row.w + 24, row.h + 12);
        boolean hovered = live && area.has(gui.mouseX, gui.mouseY) && body.has(gui.mouseX, gui.mouseY);
        float rowHover = hov("row/" + id, hovered);
        if (rowHover > .01f) roundAlpha(area, KothPvpGui.RADIUS_PILL, DashboardBase.alpha(gui.ink, gui.light ? .035f : .03f), 0, rowHover);
        if (hovered) {
            String description = option.size() > 3 && option.get(3).isJsonPrimitive() ? option.get(3).getAsString() : "";
            gui.hoveredSettingTitle = key;
            gui.hoveredSettingDescription = description;
            if (!description.isBlank() || changed) {
                tipTitle = key;
                tipText = description;
                tipChanged = changed;
                tipRow = row;
            }
        }

        if (!editable) {
            int lockW = gui.textWidth("Locked", MICRO, true) + 12;
            DashboardBase.Box lock = new DashboardBase.Box(row.right() - lockW, row.y + (LOCKED_H - 16) / 2, lockW, 16);
            gui.text(gui.fit(key, row.w - lockW - 12, LABEL_SIZE, true), row.x, row.y + (LOCKED_H - LABEL_SIZE) / 2, LABEL_SIZE,
                c(gui.faint), true);
            round(lock, KothPvpGui.RADIUS_CHIP, DashboardBase.alpha(gui.ink, .05f), 0);
            gui.text("Locked", lock.x + 6, lock.y + (16 - MICRO) / 2, MICRO, c(gui.faint), true);
            return;
        }

        // Changed from its default: a small accent dot in the left margin (right-click resets).
        float dot = (float) gui.glide("pvpset/dot/" + id, changed ? 1 : 0, 16);
        if (dot > .01f) {
            int size = 4;
            int dy = row.y + (kind.equals("check") ? CHECK_H : LABEL_H) / 2 - size / 2;
            roundAlpha(new DashboardBase.Box(row.x - 12, dy, size, size), 2, acc, 0, dot);
        }

        Consumer<JsonElement> save = next -> gui.saveOption(name, key, fallback, next);
        Runnable resetOne = changed ? () -> {
            gui.saveOption(name, key, fallback, fallback);
            KothUiSounds.click();
        } : null;
        int cy = row.y + LABEL_H + LABEL_GAP;

        switch (kind) {
            case "check" -> {
                boolean checked = value.getAsBoolean();
                DashboardBase.Box sw = new DashboardBase.Box(row.right() - SWITCH_W, row.y + (CHECK_H - SWITCH_H) / 2, SWITCH_W, SWITCH_H);
                Runnable flip = () -> {
                    save.accept(new JsonPrimitive(!checked));
                    KothUiSounds.pluck(checked ? .90f : 1.15f);
                };
                gui.text(gui.fit(key, row.w - SWITCH_W - 12, LABEL_SIZE, true), row.x, row.y + (CHECK_H - LABEL_SIZE) / 2,
                    LABEL_SIZE, c(gui.ink), true);
                drawSwitch("chk/" + id, sw, checked, true, flip, resetOne);
                gui.tap(new DashboardBase.Box(row.x, row.y, row.w - SWITCH_W - 4, row.h), flip, resetOne);
            }
            case "number" -> {
                double min = option.get(4).getAsDouble();
                double max = option.get(5).getAsDouble();
                double step = option.get(6).getAsDouble();
                Double def = DashboardModules.defaultNumber(fallback, -1);
                // Latency settings (Back Track, Knockback Delay, Fake Lag) take a typed custom value above the slider's end.
                double typedMax = dev.koth.module.KothLatencyLimits.typedMax(name, key, max);
                slider(id, key, row, value.getAsDouble(), min, max, typedMax, step, def, next -> save.accept(new JsonPrimitive(next)));
            }
            case "range" -> {
                double low = value.getAsJsonArray().get(0).getAsDouble();
                double high = value.getAsJsonArray().get(1).getAsDouble();
                double min = option.get(4).getAsDouble();
                double max = option.get(5).getAsDouble();
                double step = option.get(6).getAsDouble();
                Double defLow = DashboardModules.defaultNumber(fallback, 0);
                Double defHigh = DashboardModules.defaultNumber(fallback, 1);
                double typedMax = dev.koth.module.KothLatencyLimits.typedMax(name, key, max);
                rangeSlider(id, key, row, low, high, min, max, typedMax, step, defLow, defHigh,
                    (nextLow, nextHigh) -> save.accept(DashboardBase.pair(nextLow, nextHigh)));
            }
            case "select" -> {
                List<String> choices = choices(option);
                String current = value.getAsString();
                Consumer<String> choose = chosen -> {
                    save.accept(new JsonPrimitive(chosen));
                    KothUiSounds.pluck(1.10f);
                };
                label(key, row, row.w);
                if (segmented(choices)) {
                    segments("sel/" + id, new DashboardBase.Box(row.x, cy, row.w, SEG_H), choices, current, choose, resetOne);
                } else {
                    DashboardBase.Box field = new DashboardBase.Box(row.x, cy, row.w, FIELD_H);
                    boolean open = gui.popup != null && gui.popup.anchor.equals(field);
                    float h = hov("selfield/" + id, over(field) || open);
                    fieldShell(field, h, open);
                    gui.text(gui.fit(current, field.w - 44, BODY_SIZE, true), field.x + 12, field.y + (FIELD_H - BODY_SIZE) / 2,
                        BODY_SIZE, c(gui.ink), true);
                    String count = choices.isEmpty() ? "" : (Math.max(0, choices.indexOf(current)) + 1) + "/" + choices.size();
                    int countW = gui.textWidth(count, MICRO, false);
                    gui.text(count, field.right() - 32 - countW, field.y + (FIELD_H - MICRO) / 2, MICRO,
                        c(DashboardBase.alpha(gui.faint, h)), false);
                    chevron(field.right() - 18, field.y + FIELD_H / 2, open,
                        DashboardBase.mix(gui.muted, acc, open ? 1 : .5f * h));
                    gui.tap(field, () -> gui.showPopup(field, current, choices, choose), () -> {
                        if (choices.isEmpty()) return;
                        int index = choices.indexOf(current);
                        save.accept(new JsonPrimitive(choices.get((index + 1) % choices.size())));
                        KothUiSounds.pluck(1.06f);
                    }, resetOne);
                }
            }
            case "multi" -> {
                List<String> choices = choices(option);
                var selected = value.getAsJsonArray();
                label(key, row, row.w);
                var boxes = flow(choices, row.x, cy, row.w);
                for (int i = 0; i < choices.size(); i++) {
                    String choice = choices.get(i);
                    boolean chosen = selected.contains(new JsonPrimitive(choice));
                    chip(boxes.get(i), choice, chosen, "multi/" + id + "/" + choice, i / (double) Math.max(1, choices.size()), () -> {
                        var next = selected.deepCopy();
                        if (chosen) next.remove(new JsonPrimitive(choice));
                        else next.add(choice);
                        save.accept(next);
                        KothUiSounds.pluck(chosen ? .92f : 1.12f);
                    }, resetOne);
                }
            }
            case "color" -> {
                label(key, row, row.w);
                int argb = DashboardBase.color(value.getAsString(), DashboardBase.color(fallback.getAsString(), 0xFFFFFFFF));
                boolean alphaEnabled = dev.koth.module.combat.KothPvpCrystalEvents.owns(name);
                DashboardBase.Box field = control(row, cy);
                boolean picking = gui.colorPicker != null && gui.colorPicker.anchor.equals(field);
                float h = hov("color/" + id, over(field) || picking);
                fieldShell(field, h, picking);
                int sw = 16;
                round(new DashboardBase.Box(field.x + 8, field.y + (FIELD_H - sw) / 2, sw, sw), 4, argb | 0xFF000000,
                    DashboardBase.alpha(gui.ink, .20f));
                String hex = alphaEnabled ? String.format(Locale.ROOT, "#%08X", argb) : DashboardBase.hexColor(argb);
                gui.text(hex, field.x + 32, field.y + (FIELD_H - BODY_SIZE) / 2, BODY_SIZE, c(gui.ink), true);
                gui.tap(field, () -> {
                    gui.popup = null;
                    gui.edit = null;
                    gui.colorPicker = new DashboardBase.ColorPicker(field, key, argb, save, alphaEnabled);
                }, resetOne);
            }
            case "key" -> {
                label(key, row, row.w);
                var capture = gui.keyCapture;
                boolean listening = capture != null && capture.module.equals(name) && capture.setting.equals(key);
                DashboardBase.Box field = control(row, cy);
                float h = hov("key/" + id, over(field) || listening);
                if (listening) {
                    float p = pulse();
                    round(field, KothPvpGui.RADIUS_PILL, DashboardBase.mix(controlFill(), acc, .12f + .06f * p),
                        DashboardBase.alpha(acc, .55f + .40f * p));
                } else {
                    fieldShell(field, h, false);
                }
                String shownKey = listening ? "Press a key… (Esc cancels)" : DashboardBase.keyLabel(value);
                gui.text(gui.fit(shownKey, field.w - 24, BODY_SIZE, true), field.x + 12, field.y + (FIELD_H - BODY_SIZE) / 2,
                    BODY_SIZE, c(listening ? acc : gui.ink), true);
                gui.tap(field, () -> {
                    gui.edit = null;
                    gui.keyCapture = new DashboardBase.KeyCapture(name, key, save);
                }, resetOne);
            }
            case "text" -> {
                label(key, row, row.w);
                textField("pvpset/txt/" + id, control(row, cy), value.isJsonNull() ? "" : value.getAsString(), "Type a value…",
                    text -> save.accept(new JsonPrimitive(text)));
            }
            case "items" -> {
                label(key, row, row.w);
                gui.itemListField(control(row, cy), value.getAsString(), name, key, fallback);
            }
            case "blocks" -> {
                label(key, row, row.w);
                gui.blockListField(control(row, cy), value.getAsString(), name, key, fallback);
            }
            case "action" -> {
                label(key, row, row.w);
                gui.button(control(row, cy), option.size() > 4 ? option.get(4).getAsString() : key, false,
                    () -> KothRuntimeModules.invokeSetting(name, key));
            }
            case "station" -> {
                label(key, row, row.w);
                gui.stationField(control(row, cy), name, key, value.getAsString(), save);
            }
            case "waypoints" -> {
                label(key, row, row.w);
                gui.waypointList(new DashboardBase.Box(row.x, cy, row.w, row.h - LABEL_H - LABEL_GAP));
            }
            default -> label(key, row, row.w);
        }
    }

    private void label(String key, DashboardBase.Box row, int width) {
        gui.text(gui.fit(key, width, LABEL_SIZE, true), row.x, row.y + (LABEL_H - LABEL_SIZE) / 2, LABEL_SIZE, c(gui.ink), true);
    }

    private static DashboardBase.Box control(DashboardBase.Box row, int y) {
        return new DashboardBase.Box(row.x, y, row.w, FIELD_H);
    }

    /** Background of a field-like control: quiet fill, hairline that turns accent on hover / while open. */
    private void fieldShell(DashboardBase.Box field, float h, boolean active) {
        int fill = DashboardBase.mix(controlFill(), gui.ink, .03f * h);
        int border = active ? DashboardBase.alpha(acc, .80f)
            : PvpPages.blend(DashboardBase.alpha(gui.ink, gui.light ? .10f : .08f), DashboardBase.alpha(acc, .55f), h);
        round(field, KothPvpGui.RADIUS_PILL, fill, border);
    }

    /** Small two-stroke chevron (pointing down, or up when open), centred on (cx, cy). */
    private void chevron(int cx, int cy, boolean up, int color) {
        for (int i = 0; i < 4; i++) {
            int y = up ? cy + 1 - i : cy - 2 + i;
            fillC(cx - 4 + i, y, 2, 2, color);
            fillC(cx + 2 - i, y, 2, 2, color);
        }
    }

    private static List<String> choices(List<JsonElement> option) {
        if (option.size() <= 4 || !option.get(4).isJsonArray()) return List.of();
        List<String> values = new ArrayList<>();
        for (JsonElement element : option.get(4).getAsJsonArray()) values.add(element.getAsString());
        return values;
    }

    // =====================================================================
    // Segmented select (<= 4 choices) and multi chips
    // =====================================================================

    /** Segment widths that fill {@code inner}: equal when every label fits, else by label width, else equal and cut. */
    private int[] segmentWidths(List<String> choices, int inner) {
        int n = choices.size();
        int[] widths = new int[n];
        int sum = 0, widest = 0;
        for (int i = 0; i < n; i++) {
            widths[i] = gui.textWidth(choices.get(i), BODY_SIZE, true) + 20;
            sum += widths[i];
            widest = Math.max(widest, widths[i]);
        }
        if (widest * n <= inner || sum > inner) {
            for (int i = 0; i < n; i++) widths[i] = inner / n;
        } else {
            int extra = (inner - sum) / n;
            for (int i = 0; i < n; i++) widths[i] += extra;
        }
        int used = 0;
        for (int i = 0; i < n - 1; i++) used += widths[i];
        widths[n - 1] = inner - used;
        return widths;
    }

    /** Segmented control: a quiet track, one accent pill that glides to the chosen segment. */
    private void segments(String id, DashboardBase.Box bar, List<String> choices, String current, Consumer<String> choose, Runnable reset) {
        int inset = 2;
        int inner = bar.w - inset * 2;
        int[] widths = segmentWidths(choices, inner);
        round(bar, KothPvpGui.RADIUS_PILL, controlFill(), DashboardBase.alpha(gui.ink, gui.light ? .06f : .05f));

        int selected = choices.indexOf(current);
        int[] starts = new int[choices.size()];
        int x = 0;
        for (int i = 0; i < choices.size(); i++) { starts[i] = x; x += widths[i]; }
        double pillX = 0, pillW = 0;
        if (selected >= 0) {
            // Positions are kept relative to the bar, so scrolling or the row reveal does not make the pill lag.
            pillX = gui.glide("pvpset/seg/x/" + id, starts[selected], 22);
            pillW = gui.glide("pvpset/seg/w/" + id, widths[selected], 22);
            DashboardBase.Box pill = new DashboardBase.Box(bar.x + inset + (int) Math.round(pillX), bar.y + inset,
                (int) Math.round(pillW), bar.h - inset * 2);
            round(pill, KothPvpGui.RADIUS_CHIP, acc, 0);
        }
        int onAccent = onColor(acc);
        for (int i = 0; i < choices.size(); i++) {
            String choice = choices.get(i);
            DashboardBase.Box seg = new DashboardBase.Box(bar.x + inset + starts[i], bar.y + inset, widths[i], bar.h - inset * 2);
            boolean chosen = i == selected;
            float h = hov("seg/" + id + "/" + choice, over(seg) && !chosen);
            if (h > .01f) roundAlpha(seg, KothPvpGui.RADIUS_CHIP, DashboardBase.alpha(gui.ink, .06f), 0, h);
            // How much of the (moving) pill covers this segment, for the label colour.
            float covered = 0;
            if (selected >= 0) {
                double centre = starts[i] + widths[i] / 2.0, pillCentre = pillX + pillW / 2.0;
                covered = (float) Math.clamp(1 - Math.abs(centre - pillCentre) / Math.max(1, widths[i]), 0, 1);
            }
            int base = DashboardBase.mix(gui.muted, gui.ink, h);
            String shown = gui.fit(choice, seg.w - 8, BODY_SIZE, true);
            int tw = gui.textWidth(shown, BODY_SIZE, true);
            gui.text(shown, seg.x + (seg.w - tw) / 2, seg.y + (seg.h - BODY_SIZE) / 2, BODY_SIZE,
                c(DashboardBase.mix(base, onAccent, covered)), true);
            gui.tap(seg, () -> { if (!chosen) choose.accept(choice); }, reset);
        }
    }

    /** Lays chips out left to right, wrapping to a new line when the next one does not fit. */
    private List<DashboardBase.Box> flow(List<String> labels, int x, int y, int w) {
        List<DashboardBase.Box> boxes = new ArrayList<>(labels.size());
        int cx = x, cy = y;
        for (String value : labels) {
            int bw = Math.min(w, gui.textWidth(value, SMALL + 1, true) + 24);
            if (cx > x && cx + bw > x + w) {
                cx = x;
                cy += TAG_H + TAG_GAP;
            }
            boxes.add(new DashboardBase.Box(cx, cy, bw, TAG_H));
            cx += bw + TAG_GAP;
        }
        return boxes;
    }

    private static int flowHeight(List<DashboardBase.Box> boxes) {
        if (boxes.isEmpty()) return 0;
        int top = boxes.getFirst().y, bottom = top;
        for (var b : boxes) bottom = Math.max(bottom, b.bottom());
        return bottom - top;
    }

    /** Multi-select chip: accent when chosen, quiet with muted text otherwise. */
    private void chip(DashboardBase.Box b, String text, boolean selected, String id, double position, Runnable click, Runnable right) {
        float h = hov("chip/" + id, over(b));
        float s = (float) gui.glide("pvpset/chip/" + id, selected ? 1 : 0, 18);
        int on = DashboardBase.mix(gui.accentAt(position), ON_DARK, .08f * h);
        int off = DashboardBase.mix(controlFill(), gui.ink, .05f * h);
        int border = DashboardBase.alpha(gui.ink, (gui.light ? .07f : .05f) * (1 - s));
        round(b, KothPvpGui.RADIUS_CHIP, DashboardBase.mix(off, on, s), border);
        int color = DashboardBase.mix(DashboardBase.mix(gui.muted, gui.ink, h), onColor(on), s);
        int size = SMALL + 1;
        String shown = gui.fit(text, b.w - 12, size, true);
        int tw = gui.textWidth(shown, size, true);
        gui.text(shown, b.x + (b.w - tw) / 2, b.y + (b.h - size) / 2, size, c(color), true);
        gui.tap(b, click, right);
    }

    // =====================================================================
    // Sliders
    // =====================================================================

    /** Number slider: label left and the live value right on the label line; track, accent fill and knob below. */
    private void slider(String rowId, String key, DashboardBase.Box row, double value, double min, double max, double typedMax, double step,
                        Double def, Consumer<Double> input) {
        if (max <= min) { label(key, row, row.w); return; }
        String id = "pvpset/num/" + rowId;
        String formatted = format(value, step);
        Runnable reset = def == null ? null : () -> {
            double target = Math.clamp(def, min, max);
            if (target != value) { input.accept(target); gui.settings.save(); }
        };

        DashboardBase.Box track = new DashboardBase.Box(row.x + KNOB / 2, row.y + LABEL_H + LABEL_GAP, row.w - KNOB, SLIDER_H);
        DashboardBase.Box trackHit = new DashboardBase.Box(row.x, track.y - 4, row.w, SLIDER_H + 8);
        boolean dragging = gui.drag != null && gui.drag.box.equals(track);
        float h = hov("track/" + id, over(trackHit) || dragging);

        valueText(id, key, row, formatted, formatted, "Value", dragging, h,
            () -> gui.commitNumber(min, typedMax, input), reset);

        int cy = track.y + SLIDER_H / 2;
        double norm = Math.clamp((value - min) / (max - min), 0, 1);
        double shown = gui.glide(id, norm, dragging ? 30 : 20);
        int knobX = track.x + (int) Math.round(track.w * shown);
        rail(row, cy, step, min, max);
        round(new DashboardBase.Box(row.x, cy - 2, Math.max(4, knobX - row.x), 4), 2, acc, 0);
        knob(knobX, cy, h, dragging);

        double grabbed = norm;
        gui.tap(trackHit, () -> {
            final double[] lastHeard = {value};
            gui.drag = new DashboardBase.Slider(track, min, max, step, next -> {
                if (Math.abs(next - lastHeard[0]) > 1e-6) {
                    lastHeard[0] = next;
                    KothUiSounds.sliderDetent((float) ((next - min) / (max - min)));
                }
                input.accept(next);
            });
            gui.drag.start(gui.mouseX, grabbed);
        }, () -> startEdit(id, editBox(row, formatted), "", () -> gui.commitNumber(min, typedMax, input)), reset);
    }

    /** Two-knob slider for a min-max pair, on one track. */
    private void rangeSlider(String rowId, String key, DashboardBase.Box row, double low, double high, double min, double max, double typedMax,
                             double step, Double defLow, Double defHigh, BiConsumer<Double, Double> onChange) {
        if (max <= min) { label(key, row, row.w); return; }
        String id = "pvpset/rng/" + rowId;
        String formatted = format(low, step) + " – " + format(high, step);
        String typed = format(low, step) + "-" + format(high, step);
        Runnable reset = defLow == null || defHigh == null ? null : () -> {
            onChange.accept(Math.clamp(defLow, min, max), Math.clamp(defHigh, min, max));
            gui.settings.save();
        };

        DashboardBase.Box track = new DashboardBase.Box(row.x + KNOB / 2, row.y + LABEL_H + LABEL_GAP, row.w - KNOB, SLIDER_H);
        DashboardBase.Box trackHit = new DashboardBase.Box(row.x, track.y - 4, row.w, SLIDER_H + 8);
        boolean overTrack = over(trackHit);
        boolean draggingThis = gui.rangeDrag != null && gui.rangeDrag.id.equals(id);
        float h = hov("track/" + id, overTrack || draggingThis);

        valueText(id, key, row, formatted, typed, "min-max", draggingThis, h,
            () -> commitRange(min, typedMax, onChange), reset);

        int cy = track.y + SLIDER_H / 2;
        double nLow = Math.clamp((low - min) / (max - min), 0, 1);
        double nHigh = Math.clamp((high - min) / (max - min), 0, 1);
        int xLow = track.x + (int) Math.round(track.w * gui.glide(id + "/lo", nLow, draggingThis ? 30 : 20));
        int xHigh = track.x + (int) Math.round(track.w * gui.glide(id + "/hi", nHigh, draggingThis ? 30 : 20));
        boolean nearLow = Math.abs(gui.mouseX - xLow) <= Math.abs(gui.mouseX - xHigh);
        float hLow = hov("lo/" + id, draggingThis ? !gui.rangeDrag.upper : overTrack && nearLow);
        float hHigh = hov("hi/" + id, draggingThis ? gui.rangeDrag.upper : overTrack && !nearLow);

        rail(row, cy, step, min, max);
        round(new DashboardBase.Box(xLow, cy - 2, Math.max(4, xHigh - xLow), 4), 2, acc, 0);
        knob(xLow, cy, hLow, draggingThis && !gui.rangeDrag.upper);
        knob(xHigh, cy, hHigh, draggingThis && gui.rangeDrag.upper);

        gui.tap(trackHit, () -> {
            double distLow = Math.abs(gui.mouseX - xLow), distHigh = Math.abs(gui.mouseX - xHigh);
            boolean upper = Math.abs(distLow - distHigh) < 2.0 ? gui.mouseX >= xHigh : distHigh < distLow;
            final double[] lastHeard = {low, high};
            gui.rangeDrag = new DropdownSettings.RangeDrag(id, track, min, max, step, low, high, upper, (nl, nh) -> {
                if (Math.abs(nl - lastHeard[0]) > 1e-6 || Math.abs(nh - lastHeard[1]) > 1e-6) {
                    double moved = Math.abs(nl - lastHeard[0]) > 1e-6 ? nl : nh;
                    lastHeard[0] = nl;
                    lastHeard[1] = nh;
                    KothUiSounds.sliderDetent((float) ((moved - min) / (max - min)));
                }
                onChange.accept(nl, nh);
            });
            gui.rangeDrag.start(gui.mouseX);
        }, () -> startEdit(id, editBox(row, formatted), "", () -> commitRange(min, typedMax, onChange)), reset);
    }

    /**
     * The label line of a slider: name on the left, the live value right-aligned ("Range  3.2"). Click the value to
     * type one, right-click to type from empty, middle-click to reset.
     */
    private void valueText(String id, String key, DashboardBase.Box row, String formatted, String typed, String placeholder,
                           boolean dragging, float trackHover, Runnable commit, Runnable reset) {
        DashboardBase.Box edit = editBox(row, formatted);
        if (gui.focusedField(id, edit)) {
            label(key, row, row.w - edit.w - 12);
            editingBox(edit, placeholder, BODY_SIZE, () -> { });
            return;
        }
        int vw = gui.textWidth(formatted, LABEL_SIZE, true);
        DashboardBase.Box hit = new DashboardBase.Box(row.right() - vw - 8, row.y - 4, vw + 8, LABEL_H + 8);
        float hv = hov("val/" + id, over(hit));
        label(key, row, row.w - vw - 12);
        if (hv > .01f) roundAlpha(hit, KothPvpGui.RADIUS_CHIP, DashboardBase.alpha(gui.ink, .06f), 0, hv);
        int color = DashboardBase.mix(gui.ink, acc, Math.max(dragging ? 1f : .35f * trackHover, .8f * hv));
        gui.text(formatted, row.right() - vw - (hv > .01f ? Math.round(4 * hv) : 0), row.y + (LABEL_H - LABEL_SIZE) / 2,
            LABEL_SIZE, c(color), true);
        gui.tap(hit, () -> startEdit(id, edit, typed, commit), () -> startEdit(id, edit, "", commit), reset);
    }

    /** Where a slider's value is typed: over the right end of its label line. */
    private DashboardBase.Box editBox(DashboardBase.Box row, String formatted) {
        int w = Math.min(row.w / 2, Math.max(72, gui.textWidth(formatted, BODY_SIZE, true) + 24));
        return new DashboardBase.Box(row.right() - w, row.y - 4, w, LABEL_H + 8);
    }

    private void startEdit(String id, DashboardBase.Box box, String text, Runnable commit) {
        var edit = new DashboardBase.Edit(id, box, text, ignored -> { }, commit);
        edit.commitOnBlur = true;
        gui.edit = edit;
    }

    /** Accepts "low-high" (or "low, high", or one number for both ends) typed into a range value. */
    private void commitRange(double min, double max, BiConsumer<Double, Double> onChange) {
        var edit = gui.edit;
        if (edit == null) return;
        try {
            String[] parts = edit.text.trim().split("\\s*[–,]\\s*|(?<=\\d)\\s*-\\s*");
            // One number sets both ends: "5000" means exactly 5000.
            if (parts.length == 1) parts = new String[] {parts[0], parts[0]};
            if (parts.length == 2) {
                double a = Double.parseDouble(parts[0]);
                double b = Double.parseDouble(parts[1]);
                if (Double.isFinite(a) && Double.isFinite(b) && a >= min && a <= max && b >= min && b <= max) {
                    onChange.accept(Math.min(a, b), Math.max(a, b));
                    gui.settings.save();
                    gui.edit = null;
                    return;
                }
            }
        } catch (NumberFormatException ignored) { }
        edit.invalid = true;
    }

    /** The slider rail, with a faint tick per step when there are only a few steps. */
    private void rail(DashboardBase.Box row, int cy, double step, double min, double max) {
        round(new DashboardBase.Box(row.x, cy - 2, row.w, 4), 2, DashboardBase.mix(panelFill, gui.ink, gui.light ? .10f : .12f), 0);
        if (step <= 0) return;
        double count = (max - min) / step;
        if (count < 2 || count > 12 || Math.abs(count - Math.rint(count)) > 1e-6) return;
        int n = (int) Math.rint(count);
        int trackX = row.x + KNOB / 2, trackW = row.w - KNOB;
        for (int i = 1; i < n; i++) {
            int x = trackX + (int) Math.round(trackW * i / (double) n);
            fillC(x, cy - 1, 1, 2, DashboardBase.alpha(gui.ink, .22f));
        }
    }

    /** Round knob: light face with an accent centre; grows a little and glows while hovered or dragged. */
    private void knob(int x, int cy, float h, boolean dragging) {
        float lift = Math.max(h, dragging ? 1f : 0f);
        if (lift > .01f) gui.softGlow(x, cy, 30, acc, Math.round((dragging ? 120 : 90) * lift * fade));
        int r = KNOB / 2 + Math.round(lift);
        int face = gui.light ? panelFill : DashboardBase.mix(gui.ink, panelFill, .04f);
        int ring = gui.light ? DashboardBase.alpha(SHADE, .14f) : DashboardBase.alpha(SHADE, .35f);
        round(new DashboardBase.Box(x - r, cy - r, r * 2, r * 2), r, face, ring);
        int inner = 3 + (dragging ? 1 : 0);
        round(new DashboardBase.Box(x - inner, cy - inner, inner * 2, inner * 2), inner, acc, 0);
    }

    /** A value with as many decimals as its step ("3.0" for a 0.1 step, "180" for a whole step). */
    private static String format(double value, double step) {
        if (step <= 0 || !Double.isFinite(step)) return DropdownSettings.formatNum(value);
        int decimals;
        try {
            decimals = Math.clamp(BigDecimal.valueOf(step).stripTrailingZeros().scale(), 0, 3);
        } catch (NumberFormatException e) {
            return DropdownSettings.formatNum(value);
        }
        return decimals == 0 ? Long.toString(Math.round(value)) : String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    // =====================================================================
    // Text entry
    // =====================================================================

    /** Text setting: a field that becomes an inline editor when clicked (saves as you type, Enter closes). */
    private void textField(String id, DashboardBase.Box box, String value, String placeholder, Consumer<String> input) {
        Runnable accept = () -> gui.edit = null;
        if (gui.focusedField(id, box)) {
            gui.edit.action = input;
            gui.edit.accept = accept;
            String typed = gui.edit.text;
            editingBox(box, placeholder, BODY_SIZE, () -> gui.edit = new DashboardBase.Edit(id, box, typed, input, accept));
            return;
        }
        float h = hov("txt/" + id, over(box));
        fieldShell(box, h, false);
        boolean empty = value.isEmpty();
        gui.text(gui.fit(empty ? placeholder : value, box.w - 24, BODY_SIZE, !empty), box.x + 12, box.y + (box.h - BODY_SIZE) / 2,
            BODY_SIZE, c(empty ? gui.faint : gui.ink), !empty);
        gui.tap(box, () -> gui.edit = new DashboardBase.Edit(id, box, value, input, accept), null);
    }

    /** The focused inline editor: accent outline (red when invalid), the typed text and a blinking caret. */
    private void editingBox(DashboardBase.Box b, String placeholder, int size, Runnable click) {
        var edit = gui.edit;
        round(b, KothPvpGui.RADIUS_CHIP, controlFill(), edit.invalid ? RED : DashboardBase.alpha(acc, .85f));
        String typed = edit.text;
        boolean empty = typed.isEmpty();
        String shown = empty ? placeholder : fitTail(typed, b.w - 20, size);
        int ty = b.y + (b.h - size) / 2;
        gui.text(shown, b.x + 8, ty, size, c(empty ? gui.faint : edit.invalid ? RED : gui.ink), true);
        boolean blink = !gui.settings.preferences.motion || (gui.frameTime / 530_000_000L) % 2 == 0;
        if (blink) {
            int cx = b.x + 8 + (empty ? 0 : gui.textWidth(shown, size, true) + 1);
            fillC(cx, ty - 1, 1, size + 2, acc);
        }
        gui.tap(b, click, null);
    }

    /** The end of a string that fits {@code width} (what was typed last stays visible). */
    private String fitTail(String value, int width, int size) {
        if (gui.textWidth(value, size, true) <= width) return value;
        String rest = value;
        while (!rest.isEmpty() && gui.textWidth("…" + rest, size, true) > width) rest = rest.substring(rest.offsetByCodePoints(0, 1));
        return "…" + rest;
    }

    // =====================================================================
    // Description tooltip
    // =====================================================================

    private void drawDescription(DashboardBase.Box box, int header) {
        if (tipRow == null || tipTitle == null) return;
        float h = hov("desc/" + tipTitle, true);
        if (h <= .01f) return;
        int w = box.w - PAD;
        List<String> lines = tipText == null || tipText.isBlank() ? new ArrayList<>() : new ArrayList<>(wrapLines(tipText, w - 24, SMALL, 3));
        boolean hint = tipChanged;
        int th = 12 + 16 + lines.size() * 14 + (hint ? 14 : 0) + 8;
        int bottomY = box.bottom() - 12 - th;
        int topY = box.y + header + 8;
        // At the bottom of the panel, unless the hovered setting sits there: then at the top.
        int y = tipRow.bottom() + 8 > bottomY ? topY : bottomY;
        y += Math.round(4 * (1 - h));
        DashboardBase.Box tip = new DashboardBase.Box(box.x + PAD / 2, y, w, th);
        roundAlpha(tip, KothPvpGui.RADIUS_CARD, tooltipFill(), DashboardBase.alpha(acc, .35f), h);
        roundAlpha(new DashboardBase.Box(tip.x + 12, tip.y + 13, 3, 10), 1, acc, 0, h);
        gui.text(gui.fit(tipTitle, w - 36, SMALL, true), tip.x + 20, tip.y + 12, SMALL, c(DashboardBase.alpha(gui.ink, h)), true);
        int ly = tip.y + 12 + 16;
        for (String text : lines) {
            gui.text(text, tip.x + 12, ly, SMALL, c(DashboardBase.alpha(gui.muted, h)), false);
            ly += 14;
        }
        if (hint) gui.text("Right-click to reset to default", tip.x + 12, ly, MICRO, c(DashboardBase.alpha(gui.faint, h)), false);
    }

    private int tooltipFill() {
        return gui.light ? panelFill : DashboardBase.mix(panelFill, gui.ink, .06f);
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    /** Word-wraps at {@code size}; at most {@code maxLines}, the last one cut with an ellipsis. Cached. */
    private List<String> wrapLines(String text, int width, int size, int maxLines) {
        if (text == null || text.isBlank()) return List.of();
        String cacheKey = size + "/" + width + "/" + maxLines + "/" + text;
        List<String> cached = wrapped.get(cacheKey);
        if (cached != null) return cached;
        List<String> lines = new ArrayList<>();
        String[] words = text.strip().split("\\s+");
        StringBuilder line = new StringBuilder();
        int i = 0;
        for (; i < words.length; i++) {
            String next = line.isEmpty() ? words[i] : line + " " + words[i];
            if (line.isEmpty() || gui.textWidth(next, size, false) <= width) {
                line.setLength(0);
                line.append(next);
                continue;
            }
            lines.add(line.toString());
            line.setLength(0);
            line.append(words[i]);
            if (lines.size() == maxLines) break;
        }
        if (lines.size() < maxLines && !line.isEmpty()) {
            lines.add(gui.fit(line.toString(), width, size, false));
        } else if (lines.size() == maxLines && i < words.length) {
            int last = lines.size() - 1;
            lines.set(last, gui.fit(lines.get(last) + " " + line + "…", width, size, false));
            if (!lines.get(last).endsWith("…")) lines.set(last, lines.get(last) + "…");
        }
        List<String> result = List.copyOf(lines);
        if (wrapped.size() > 256) wrapped.clear();
        wrapped.put(cacheKey, result);
        return result;
    }

    /** Readable text colour on top of {@code fill}. */
    private static int onColor(int fill) {
        int r = fill >> 16 & 255, g = fill >> 8 & 255, b = fill & 255;
        double luminance = (.299 * r + .587 * g + .114 * b) / 255.0;
        return luminance > .66 ? ON_LIGHT : ON_DARK;
    }

    /** Fill of controls (tracks, fields, chips) slightly apart from the panel in both themes. */
    private int controlFill() {
        return DashboardBase.mix(panelFill, gui.ink, gui.light ? .045f : .05f);
    }

    /** 0..1 heartbeat for "listening" states (steady when animations are off). */
    private float pulse() {
        if (!gui.settings.preferences.motion) return 1f;
        return (float) (.5 + .5 * Math.sin(gui.frameTime / 1_000_000_000.0 * 6.0));
    }

    /** Hover test that respects the current clip and the popup / colour picker on top. */
    private boolean over(DashboardBase.Box b) {
        return live && b.has(gui.mouseX, gui.mouseY) && (gui.hitClip == null || gui.hitClip.has(gui.mouseX, gui.mouseY));
    }

    private float hov(String key, boolean over) {
        return (float) gui.ease(hover, "pvpset/h/" + key, over ? 1 : 0, 16);
    }

    /** A colour with its alpha scaled by the current fade. */
    private int c(int color) {
        if (fade >= 1f) return color;
        return DashboardBase.alpha(color, (color >>> 24) / 255f * fade);
    }

    private void round(DashboardBase.Box b, int radius, int fill, int border) {
        roundAlpha(b, radius, fill, border, 1f);
    }

    private void roundAlpha(DashboardBase.Box b, int radius, int fill, int border, float opacity) {
        int value = Math.round(255 * Math.clamp(opacity * fade, 0, 1));
        if (value <= 0 || b.w < 1 || b.h < 1) return;
        gui.fadingPanel(b.x, b.y, b.w, b.h, radius, fill, border, value);
    }

    private void fillC(int x, int y, int w, int h, int color) {
        gui.fill(x, y, w, h, c(color));
    }
}
