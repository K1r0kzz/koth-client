package dev.koth.ui.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.config.KothCatalog;
import dev.koth.config.KothSettings;
import dev.koth.hud.KothHudCards;
import dev.koth.module.KothBlatancy;
import dev.koth.module.KothPresets;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.combat.KothPvpCombat;
import dev.koth.module.combat.KothPvpCrystalEvents;
import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Compact inline module settings drawer, dual-thumb range slider, default-value tick sliders,
 * Auto-Peek drag tracking, and floating 3D visual showcase card for {@link KothDropdownGui}.
 */
public abstract class DropdownSettings extends DashboardShowcase {
    /** Expanded module accordions keyed by "columnKey::moduleName" so each column expands cleanly. */
    protected final Set<String> expandedRows = new HashSet<>();
    /** Smooth 0..1 accordion progress per expanded row key. */
    protected final Map<String, Double> expandProgress = new HashMap<>();
    /** Tracks which module has its inline blatancy "Why?" breakdown open. */
    protected final Set<String> whyExpanded = new HashSet<>();

    /** Dual-thumb range slider drag state. */
    protected RangeDrag rangeDrag;
    /** Column currently owning an active slider/color drag (stays sharp during Auto-Peek). */
    protected String peekOwnerColumn;
    /** Module currently owning the active drag (for Auto-Peek & live HUD feedback). */
    protected String peekOwnerModule;
    /** Anchor column box for the floating 3D visual showcase card. */
    protected Box showcaseAnchorCol;
    /** Setting label highlighted by active X-Ray search (if any). */
    protected String highlightedSetting;

    protected DropdownSettings(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
    }

    protected static String rowKey(String colKey, String moduleName) {
        return colKey + "::" + moduleName;
    }

    protected boolean isRowExpanded(String colKey, String moduleName) {
        return expandedRows.contains(rowKey(colKey, moduleName));
    }

    protected double rowExpansion(String colKey, String moduleName) {
        String key = rowKey(colKey, moduleName);
        boolean open = expandedRows.contains(key);
        return ease(expandProgress, "exp:" + key, open ? 1.0 : 0.0, 18.0);
    }

    protected void toggleRowExpand(String colKey, KothCatalog.Entry item) {
        String name = item.name();
        String key = rowKey(colKey, name);
        if (expandedRows.remove(key)) {
            if (name.equals(selectedModule)) selectedModule = null;
            KothUiSounds.panelClose();
        } else {
            expandedRows.add(key);
            selectedModule = name;
            settingsOpened.put(name, System.nanoTime());
            var recent = settings.preferences.recentModules;
            recent.remove(name);
            recent.addFirst(name);
            while (recent.size() > 8) recent.removeLast();
            KothUiSounds.panelOpen();
        }
        popup = null;
        keyCapture = null;
        edit = null;
    }

    /** Whether the drawer paints its own inset tray; false where the screen already frames it in a panel. */
    protected boolean drawerTray() { return true; }

    /** Measures full uncompressed height of a module's inline settings drawer inside a column of {@code innerW}. */
    protected int measureInlineDrawer(KothCatalog.Entry item, int innerW) {
        String name = item.name();
        int h = 6; // top padding
        // Action toolbar (Bind + Star + Pin + Reset)
        h += 26;
        // Blatancy micro-strip
        h += 24;
        if (whyExpanded.contains(name)) {
            for (var reason : KothBlatancy.score(name).reasons()) {
                h += wrap(reason.text(), Math.max(60, innerW - 26)).size() * 13 + 4;
            }
            h += 4;
        }
        // Legit / Balanced / Blatant preset strip
        if (KothPresets.available(name, item.settings())) h += 28;

        // Visible settings
        int visibleCount = 0;
        for (var option : item.settings()) {
            if (!showsSetting(name, option)) continue;
            h += inlineOptionHeight(option, innerW);
            visibleCount++;
        }
        if (visibleCount == 0) h += 20;
        return h + 8;
    }

    protected int inlineOptionHeight(List<JsonElement> option, int width) {
        String kind = option.get(1).getAsString();
        return switch (kind) {
            case "check" -> 26;
            case "number" -> 36;
            case "range" -> 38;
            case "select", "station", "color", "key", "text", "items", "blocks", "action" -> 42;
            case "multi" -> {
                int cols = width >= 220 ? 2 : 1;
                int rows = (option.get(4).getAsJsonArray().size() + cols - 1) / cols;
                yield 20 + rows * 22 + 4;
            }
            case "waypoints" -> 22 + Math.max(1, dev.koth.module.KothWaypoints.here().size()) * 26 + 4;
            default -> 24;
        };
    }

    /** Renders the inline accordion settings drawer for an expanded module row. */
    protected void drawInlineDrawer(String colKey, KothCatalog.Entry item, Box drawer, String matchedSetting) {
        String name = item.name();
        int x = drawer.x + 6;
        int w = drawer.w - 12;
        int y = drawer.y + 5;

        // Subtle inset glass tray behind settings so hierarchy reads instantly (screens that already frame it skip it).
        if (drawerTray()) plate(new Box(drawer.x + 2, drawer.y, drawer.w - 4, drawer.h - 2), 9,
            0x58090A10, 0x6E07080D, alpha(accent, .22f));

        // 1. Compact Module Toolbar: Keybind · Hold/Toggle · Favorite · Pin · Reset
        drawInlineToolbar(colKey, item, new Box(x, y, w, 22));
        y += 26;

        // 2. Clean monochrome/theme-accent Blatancy bar (e.g. "3/10 · Closet" — no garish red/green/yellow noise!)
        var score = KothBlatancy.score(name);
        Box riskBar = new Box(x, y, w, 20);
        boolean overRisk = riskBar.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float levelRatio = score.level() / 10f;
        int meterColor = mix(MUTED, accent, .25f + .75f * levelRatio);
        plate(riskBar, 6, overRisk ? 0x1AFFFFFF : 0x0EFFFFFF, 0x0AFFFFFF,
            overRisk ? alpha(accent, .55f) : 0x1EFFFFFF);
        double openReveal = progress(settingsOpened.get(name), 360);
        drawThemeBlatancyBar(score.level(), riskBar.x + 6, riskBar.y + 8, 4, 3, openReveal, meterColor);
        String riskText = score.level() + "/10 · " + score.label();
        text(fit(riskText, Math.max(20, riskBar.w - 86), 9, true), riskBar.x + 6 + 10 * 6 + 4, riskBar.y + 4, 9,
            mix(INK, accent, .25f * levelRatio), true);
        right(whyExpanded.contains(name) ? "⌃" : "?", riskBar.right() - 6, riskBar.y + 4, 9, overRisk ? INK : MUTED);
        tap(riskBar, () -> {
            if (!whyExpanded.remove(name)) whyExpanded.add(name);
        }, null);
        y += 24;

        if (whyExpanded.contains(name)) {
            for (var reason : score.reasons()) {
                var lines = wrap(reason.text(), Math.max(60, w - 26));
                if (reason.change() != 0) {
                    String change = (reason.change() > 0 ? "+" : "") + reason.change();
                    text(change, x + 2, y, 9, reason.change() > 0 ? mix(accent, INK, .2f) : MUTED, true);
                } else {
                    fill(x + 4, y + 4, 3, 3, meterColor);
                }
                for (String ln : lines) {
                    text(ln, x + 22, y, 9, reason.change() == 0 ? INK : MUTED, false);
                    y += 13;
                }
                y += 4;
            }
            y += 4;
        }

        // 3. Inline Legit | Balanced | Blatant presets (when available)
        if (KothPresets.available(name, item.settings())) {
            drawCompactPresets(item, new Box(x, y, w, 22));
            y += 28;
        }

        // 4. Staggered animated settings list
        Long openedAt = settingsOpened.get(name);
        int drawn = 0;
        for (var option : item.settings()) {
            if (!showsSetting(name, option)) continue;
            int sh = inlineOptionHeight(option, w);
            boolean hitSearch = matchedSetting != null && matchedSetting.equalsIgnoreCase(label(option));
            double st = openedAt == null || !settings.preferences.motion ? 1.0
                : Math.clamp(((frameTime - openedAt) / 1_000_000.0 - Math.min(drawn, 8) * 18.0) / 220.0, 0, 1);
            float easeS = (float) (1.0 - Math.pow(1.0 - st, 3));
            var pose = graphics.getMatrices();
            pose.pushMatrix();
            try {
                if (easeS < 1f) pose.translate(6f * (1f - easeS), 5f * (1f - easeS));
                drawInlineSetting(colKey, item, option, new Box(x, y, w, sh), hitSearch);
            } finally {
                pose.popMatrix();
            }
            y += sh;
            drawn++;
        }
        if (drawn == 0) {
            text("No configurable settings", x + 2, y + 3, 10, MUTED, false);
        }
    }

    /** Clean theme-synced 10-segment blatancy bar (no garish traffic-light colors). */
    protected void drawThemeBlatancyBar(int level, int x, int y, int segment, int height, double reveal, int barColor) {
        double lit = level * Math.clamp(reveal, 0, 1);
        for (int i = 0; i < 10; i++) {
            float on = (float) Math.clamp(lit - i, 0, 1);
            int c = on <= 0 ? 0x1AFFFFFF : on >= 1 ? barColor : mix(0x1AFFFFFF, barColor, on);
            fill(x + i * (segment + 2), y, segment, height, c);
        }
    }

    private void drawInlineToolbar(String colKey, KothCatalog.Entry item, Box row) {
        String name = item.name();
        int right = row.right();

        // Reset chip (only if user has modified any setting on this module)
        var custom = settings.preferences.modules.get(name);
        boolean modified = custom != null && custom.options != null
            && custom.options.keySet().stream().anyMatch(k -> !k.startsWith("__"));
        if (modified) {
            Box reset = new Box(right - 22, row.y, 22, row.h);
            boolean over = reset.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(reset, 6, over ? alpha(0xFFE56A6A, .26f) : 0x12FFFFFF, 0x0CFFFFFF, over ? 0xAAFF7A85 : 0x1EFFFFFF);
            text("↺", reset.x + 6, reset.y + 4, 11, over ? INK : MUTED, true);
            tap(reset, () -> resetModule(item), null);
            right -= 26;
        }

        // Copy & Paste single-module settings share codes ("KOTH-MOD-...")
        Box pasteBtn = new Box(right - 20, row.y, 20, row.h);
        boolean overPaste = pasteBtn.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(pasteBtn, 6, overPaste ? alpha(accent, .22f) : 0x10FFFFFF, 0x0AFFFFFF,
            overPaste ? alpha(accent, .65f) : 0x1CFFFFFF);
        text("↓", pasteBtn.x + 6, pasteBtn.y + 4, 10, overPaste ? INK : MUTED, true);
        if (overPaste) onSettingHovered("Paste module code", "Import settings for " + KothCatalog.displayName(name) + " from clipboard (Ctrl+Z undoes)");
        tap(pasteBtn, () -> pasteModuleShareCode(item), null);
        right -= 23;

        Box copyBtn = new Box(right - 20, row.y, 20, row.h);
        boolean overCopy = copyBtn.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(copyBtn, 6, overCopy ? alpha(accent, .22f) : 0x10FFFFFF, 0x0AFFFFFF,
            overCopy ? alpha(accent, .65f) : 0x1CFFFFFF);
        text("↑", copyBtn.x + 6, copyBtn.y + 4, 10, overCopy ? INK : MUTED, true);
        if (overCopy) onSettingHovered("Copy module code", "Copy " + KothCatalog.displayName(name) + " settings to clipboard to share with friends");
        tap(copyBtn, () -> copyModuleShareCode(item), null);
        right -= 24;

        // Pin-to-top chip
        boolean pinned = settings.preferences.pinnedModules.contains(name);
        Box pin = new Box(right - 20, row.y, 20, row.h);
        boolean overPin = pin.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(pin, 6, pinned || overPin ? alpha(accent, pinned ? .28f : .16f) : 0x12FFFFFF, 0x0CFFFFFF,
            pinned ? alpha(accent, .8f) : overPin ? alpha(accent, .5f) : 0x1EFFFFFF);
        text(pinned ? "◆" : "◇", pin.x + 5, pin.y + 4, 11, pinned ? accent : overPin ? INK : MUTED, pinned);
        if (overPin) onSettingHovered(pinned ? "Unpin module" : "Pin to top", "Keep this module pinned at the top of its category column");
        tap(pin, () -> {
            if (settings.preferences.pinnedModules.remove(name)) {
                settings.notices.add("pin:" + name, KothCatalog.displayName(name) + " unpinned", false);
                KothUiSounds.pop(.86f);
            } else {
                settings.preferences.pinnedModules.addFirst(name);
                settings.notices.add("pin:" + name, KothCatalog.displayName(name) + " pinned to top", true);
                KothUiSounds.keyLatch();
            }
            settings.save();
        }, null);
        right -= 23;

        // Favorite star chip
        boolean fav = favorite(name);
        Box star = new Box(right - 20, row.y, 20, row.h);
        boolean overStar = star.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(star, 6, fav || overStar ? alpha(accent, fav ? .28f : .16f) : 0x12FFFFFF, 0x0CFFFFFF,
            fav ? alpha(accent, .8f) : overStar ? alpha(accent, .5f) : 0x1EFFFFFF);
        text(fav ? "★" : "☆", star.x + 4, star.y + 3, 12, fav ? accent : overStar ? INK : MUTED, fav);
        if (overStar) onSettingHovered(fav ? "Remove favorite" : "Favorite module", "Starred modules appear in your ★ Favorites smart column");
        tap(star, () -> {
            var st = state(name);
            st.favorite = !st.favorite;
            settings.save();
            if (st.favorite) KothUiSounds.starCaught(1.12f);
            else KothUiSounds.pop(.84f);
        }, null);
        right -= 24;

        // Hold / Toggle mode chip (for PvP combat/crystal modules)
        boolean hasHold = KothPvpCombat.owns(name) || KothPvpCrystalEvents.owns(name);
        if (hasHold && right - row.x > 96) {
            boolean hold = KothPvpCombat.owns(name) ? KothPvpCombat.hold(name) : KothPvpCrystalEvents.hold();
            String hl = hold ? "Hold" : "Tog";
            int hw = textWidth(hl, 9, true) + 12;
            Box hb = new Box(right - hw, row.y, hw, row.h);
            boolean overH = hb.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(hb, 6, hold ? alpha(accent, .22f) : 0x12FFFFFF, 0x0CFFFFFF, overH || hold ? alpha(accent, .6f) : 0x1EFFFFFF);
            text(hl, hb.x + 6, hb.y + 5, 9, hold ? accent : overH ? INK : MUTED, true);
            tap(hb, () -> {
                if (KothPvpCombat.owns(name)) KothPvpCombat.hold(name, !hold);
                else KothPvpCrystalEvents.hold(!hold);
                settings.save();
            }, null);
            right -= hw + 4;
        }

        // Keybind chip (left side of toolbar)
        if (KothRuntimeModules.hasModuleKey(name)) {
            boolean listening = keyCapture != null && keyCapture.module.equals(name) && keyCapture.setting.isEmpty();
            int code = KothRuntimeModules.moduleKeyCode(name);
            String label = listening ? "Press key…" : code >= 0 ? "⌨ " + KothHudCards.shortKey(KothRuntimeModules.moduleKey(name)) : "⌨ Bind";
            Box bind = new Box(row.x, row.y, Math.max(42, right - row.x), row.h);
            boolean over = bind.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            boolean lit = listening || code >= 0;
            plate(bind, 6, listening ? alpha(accent, .36f) : lit ? alpha(accent, .18f) : 0x12FFFFFF,
                0x0CFFFFFF, listening ? accent : lit || over ? alpha(accent, .6f) : 0x1EFFFFFF);
            text(fit(label, bind.w - 10, 9, true), bind.x + 6, bind.y + 5, 9, listening ? INK : lit ? mix(accent, INK, .35f) : over ? INK : MUTED, true);
            tap(bind, () -> {
                edit = null;
                keyCapture = new KeyCapture(name, "", value -> KothRuntimeModules.setModuleKey(name, value.getAsInt()));
            }, () -> {
                if (code >= 0) {
                    KothRuntimeModules.setModuleKey(name, -1);
                    settings.save();
                    settings.notices.add("unbind:" + name, KothCatalog.displayName(name) + " unbound", false);
                    KothUiSounds.keyLatch();
                }
            });
        } else {
            text(fit(item.category(), Math.max(20, right - row.x), 9, false), row.x + 2, row.y + 5, 9, MUTED, false);
        }
    }

    private void drawCompactPresets(KothCatalog.Entry item, Box row) {
        String name = item.name();
        var current = KothPresets.current(name, item.settings(), key -> currentOption(item, key));
        var presets = KothPresets.Preset.values();
        int gap = 4;
        int w = (row.w - gap * (presets.length - 1)) / presets.length;
        // Unified KOTH theme-accent preset pills (crisp, cohesive, no harsh traffic colors)
        for (int i = 0; i < presets.length; i++) {
            var preset = presets[i];
            int bx = row.x + i * (w + gap);
            int bw = i == presets.length - 1 ? row.right() - bx : w;
            Box box = new Box(bx, row.y, bw, row.h);
            boolean active = preset == current;
            boolean over = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(box, 6, active ? alpha(accent, .34f) : over ? 0x1CFFFFFF : 0x10FFFFFF,
                active ? alpha(accent, .18f) : 0x0AFFFFFF,
                active ? alpha(accent, .90f) : over ? alpha(accent, .52f) : 0x1CFFFFFF);
            String lbl = preset.label;
            text(lbl, box.x + (box.w - textWidth(lbl, 9, active)) / 2, box.y + 5, 9,
                active ? INK : over ? INK : MUTED, active);
            tap(box, () -> applyPreset(item, preset), null);
        }
    }

    private void drawInlineSetting(String colKey, KothCatalog.Entry item, List<JsonElement> option, Box row, boolean searchHit) {
        String name = item.name();
        String key = label(option);
        String kind = option.get(1).getAsString();
        var existing = settings.preferences.modules.get(name);
        JsonElement fallback = option.get(2);
        JsonElement saved = existing == null ? fallback : existing.options.getOrDefault(key, fallback);
        JsonElement value = validOptionValue(kind, KothRuntimeModules.settingValue(name, key, saved), fallback);
        boolean editable = !kind.equals("readonly") && KothRuntimeModules.settingEditable(name, key);
        boolean changed = editable && !(kind.equals("color")
            ? fallback.getAsString().equalsIgnoreCase(value.getAsString()) : fallback.equals(value));

        // Top subtle hairline between settings
        fill(row.x + 2, row.y, row.w - 4, 1, 0x10FFFFFF);

        // Highlight if search matched this setting, or subtle tint if modified from default.
        if (searchHit) {
            plate(new Box(row.x, row.y + 2, row.w, row.h - 3), 6, alpha(accent, .20f), alpha(accent, .10f), alpha(accent, .65f));
        } else if (changed) {
            fill(row.x, row.y + 5, 2, row.h - 10, alpha(accent, .75f));
        }
        if (editable && unsavedInConfig(name, key, fallback, value)) {
            paint.fadingPanel(graphics, row.x + 3, row.y + 7, 4, 4, 2, 0xFFE8C55A, 0, 255);
        }

        // Hovering a setting exposes its description tooltip (after brief dwell or via frameHoveredSetting).
        if (row.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY))) {
            String desc = option.size() > 3 ? option.get(3).getAsString() : "";
            if (!desc.isBlank()) onSettingHovered(key, desc);
        }

        Consumer<JsonElement> save = next -> saveOption(name, key, fallback, next);
        Runnable resetOne = changed ? () -> {
            saveOption(name, key, fallback, fallback);
            KothUiSounds.click();
        } : null;

        if (!editable) {
            text(fit(key, row.w - 64, 10, false), row.x + 5, row.y + 6, 10, MUTED, false);
            right("Locked", row.right() - 4, row.y + 6, 9, 0x808A8A97);
            return;
        }

        switch (kind) {
            case "check" -> {
                boolean checked = value.getAsBoolean();
                text(fit(key, row.w - 42, 10, checked), row.x + 5, row.y + 7, 10, checked ? INK : mix(MUTED, INK, .45f), checked);
                Box sw = new Box(row.right() - 32, row.y + 5, 30, 16);
                Runnable flip = () -> {
                    save.accept(new JsonPrimitive(!checked));
                    KothUiSounds.pluck(checked ? .90f : 1.15f);
                };
                drawMiniSwitch(sw, "ddchk/" + colKey + "/" + name + "/" + key, checked, flip, resetOne);
                // Clicking anywhere on the check row toggles too!
                tap(new Box(row.x, row.y + 1, row.w - 34, row.h - 2), flip, resetOne);
            }
            case "number" -> {
                double cur = value.getAsDouble();
                double min = option.get(4).getAsDouble();
                double max = option.get(5).getAsDouble();
                double step = option.get(6).getAsDouble();
                Double def = defaultNumber(fallback, -1);
                drawCompactSlider(colKey, name, key, row, cur, min, max, step, def,
                    next -> save.accept(new JsonPrimitive(next)));
            }
            case "range" -> {
                double low = value.getAsJsonArray().get(0).getAsDouble();
                double high = value.getAsJsonArray().get(1).getAsDouble();
                double min = option.get(4).getAsDouble();
                double max = option.get(5).getAsDouble();
                double step = option.get(6).getAsDouble();
                Double defLow = defaultNumber(fallback, 0);
                Double defHigh = defaultNumber(fallback, 1);
                drawDualRangeSlider(colKey, name, key, row, low, high, min, max, step, defLow, defHigh,
                    (nextLow, nextHigh) -> save.accept(pair(nextLow, nextHigh)));
            }
            case "select" -> {
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                Box pill = new Box(row.x + 4, row.y + 18, row.w - 8, 20);
                boolean open = popup != null && popup.anchor.equals(pill);
                boolean over = pill.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
                plate(pill, 6, open ? alpha(accent, .24f) : over ? 0x1CFFFFFF : 0x12FFFFFF,
                    0x0CFFFFFF, open ? alpha(accent, .8f) : over ? alpha(accent, .45f) : 0x1EFFFFFF);
                String cur = value.getAsString();
                text(fit(cur, pill.w - 22, 10, true), pill.x + 7, pill.y + 4, 10, INK, true);
                right(open ? "⌃" : "⌄", pill.right() - 6, pill.y + 3, 10, over || open ? accent : MUTED);
                List<String> choices = option.get(4).getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList();
                tap(pill, () -> showPopup(pill, cur, choices, chosen -> {
                        save.accept(new JsonPrimitive(chosen));
                        KothUiSounds.pluck(1.10f);
                    }),
                    () -> {
                        // Right-click quick-cycles enum choices with tactile glass pluck!
                        if (!choices.isEmpty()) {
                            int idx = choices.indexOf(cur);
                            save.accept(new JsonPrimitive(choices.get((idx + 1) % choices.size())));
                            KothUiSounds.pluck(1.06f);
                        }
                    }, resetOne);
            }
            case "multi" -> {
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                var choices = option.get(4).getAsJsonArray();
                int cols = row.w >= 220 ? 2 : 1;
                int gap = 4;
                int cellW = (row.w - 8 - (cols - 1) * gap) / cols;
                for (int i = 0; i < choices.size(); i++) {
                    String lbl = choices.get(i).getAsString();
                    boolean chosen = value.getAsJsonArray().contains(new JsonPrimitive(lbl));
                    Box chip = new Box(row.x + 4 + (i % cols) * (cellW + gap), row.y + 19 + (i / cols) * 22, cellW, 18);
                    boolean over = chip.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
                    plate(chip, 5, chosen ? alpha(accent, .26f) : over ? 0x18FFFFFF : 0x0EFFFFFF,
                        chosen ? alpha(accent, .14f) : 0x08FFFFFF,
                        chosen ? alpha(accent, .75f) : over ? alpha(accent, .4f) : 0x1AFFFFFF);
                    paint.fadingPanel(graphics, chip.x + 5, chip.y + 6, 5, 5, 3, chosen ? accent : 0x44FFFFFF, 0, 255);
                    text(fit(lbl, cellW - 18, 9, chosen), chip.x + 14, chip.y + 4, 9, chosen ? INK : MUTED, chosen);
                    tap(chip, () -> {
                        var next = value.getAsJsonArray().deepCopy();
                        if (chosen) next.remove(new JsonPrimitive(lbl));
                        else next.add(lbl);
                        save.accept(next);
                    }, resetOne);
                }
            }
            case "color" -> {
                int argb = color(value.getAsString(), color(fallback.getAsString(), 0xFFFFFFFF));
                boolean alphaEnabled = KothPvpCrystalEvents.owns(name);
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                Box pill = new Box(row.x + 4, row.y + 18, row.w - 8, 20);
                boolean over = pill.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
                plate(pill, 6, over ? 0x1CFFFFFF : 0x12FFFFFF, 0x0CFFFFFF, over ? alpha(accent, .5f) : 0x1EFFFFFF);
                plate(new Box(pill.x + 5, pill.y + 4, 12, 12), 4, argb | 0xFF000000, argb | 0xFF000000, 0x44FFFFFF);
                String hex = alphaEnabled ? String.format(Locale.ROOT, "#%08X", argb) : hexColor(argb);
                text(hex, pill.x + 22, pill.y + 4, 10, INK, false);
                right("⌄", pill.right() - 6, pill.y + 3, 10, MUTED);
                tap(pill, () -> {
                    popup = null;
                    edit = null;
                    peekOwnerColumn = colKey;
                    peekOwnerModule = name;
                    colorPicker = new ColorPicker(pill, key, argb, save, alphaEnabled);
                }, resetOne);
            }
            case "key" -> {
                boolean listening = keyCapture != null && keyCapture.module.equals(name) && keyCapture.setting.equals(key);
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                Box pill = new Box(row.x + 4, row.y + 18, row.w - 8, 20);
                boolean over = pill.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
                plate(pill, 6, listening ? alpha(accent, .30f) : over ? 0x1CFFFFFF : 0x12FFFFFF, 0x0CFFFFFF,
                    listening ? accent : over ? alpha(accent, .5f) : 0x1EFFFFFF);
                String bindText = listening ? "Press a key… (Esc cancels)" : keyLabel(value);
                text(fit(bindText, pill.w - 12, 10, listening), pill.x + 7, pill.y + 4, 10, listening ? INK : mix(accent, INK, .4f), listening);
                tap(pill, () -> { edit = null; keyCapture = new KeyCapture(name, key, save); }, resetOne);
            }
            case "text" -> {
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                Box pill = new Box(row.x + 4, row.y + 18, row.w - 8, 20);
                field("dd/" + colKey + "/" + name + "/" + key, pill, value.isJsonNull() ? "" : value.getAsString(), "Type value…",
                    txt -> save.accept(new JsonPrimitive(txt)), () -> edit = null, true);
            }
            case "items" -> {
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                itemListField(new Box(row.x + 4, row.y + 18, row.w - 8, 20), value.getAsString(), name, key, fallback);
            }
            case "blocks" -> {
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                blockListField(new Box(row.x + 4, row.y + 18, row.w - 8, 20), value.getAsString(), name, key, fallback);
            }
            case "waypoints" -> {
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                waypointList(new Box(row.x + 4, row.y + 19, row.w - 8, row.h - 22));
            }
            case "action" -> {
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                Box btn = new Box(row.x + 4, row.y + 18, row.w - 8, 20);
                button(btn, option.size() > 4 ? option.get(4).getAsString() : key, false, () -> KothRuntimeModules.invokeSetting(name, key));
            }
            case "station" -> {
                text(fit(key, row.w - 8, 10, false), row.x + 5, row.y + 4, 10, mix(MUTED, INK, .65f), false);
                stationField(new Box(row.x + 4, row.y + 18, row.w - 8, 20), name, key, value.getAsString(), save);
            }
            default -> text(fit(key, row.w - 10, 10, false), row.x + 5, row.y + 6, 10, MUTED, false);
        }
    }

    /** Whether a switch that is on gets a soft accent halo; screens with a calmer look turn it off. */
    protected boolean switchGlow() { return true; }

    /** Crisp mini liquid switch with smooth droplet slide. */
    protected void drawMiniSwitch(Box box, String glideKey, boolean on, Runnable toggle, Runnable rightClick) {
        float t = (float) glide(glideKey, on ? 1.0 : 0.0, 24.0);
        int radius = settings.preferences.classicSwitch ? 3 : box.h / 2;
        if (t > .08f && switchGlow()) glow(box, radius, accent, .30f * t);
        plate(box, radius, 0x22FFFFFF, 0x10FFFFFF, alpha(0xFFFFFFFF, .22f * (1 - t)));
        if (t > .01f) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, radius, accent, 0, Math.round(255 * t));
        int knob = box.h - 4;
        int kx = box.x + 2 + Math.round((box.w - knob - 4) * t);
        plate(new Box(kx, box.y + 2, knob, knob), settings.preferences.classicSwitch ? 2 : knob / 2,
            0xFFF6F6FA, 0xFFDADAE4, 0);
        tap(box, toggle, rightClick);
    }

    /**
     * Compact inline slider with default-value tick mark, live exact value pill (click to type!),
     * Shift 10x fine-tuning, middle-click reset, and Auto-Peek world transparency during drag.
     */
    protected void drawCompactSlider(String colKey, String module, String key, Box row,
                                     double value, double min, double max, double step, Double def, Consumer<Double> input) {
        if (max <= min) return;
        String id = "ddnum/" + colKey + "/" + module + "/" + key;
        String formatted = formatNum(value);
        int valW = Math.max(36, Math.min(62, textWidth(formatted, 10, true) + 12));
        Box valBox = new Box(row.right() - valW - 2, row.y + 3, valW, 16);
        text(fit(key, Math.max(24, valBox.x - row.x - 10), 10, false), row.x + 5, row.y + 5, 10, mix(MUTED, INK, .65f), false);

        // Exact-value pill (left or right click to type directly!)
        boolean focused = focusedField(id, valBox);
        if (focused) {
            field(id, valBox, formatted, "Val", ignored -> {}, () -> commitNumber(min, max, input), true, true);
        } else {
            boolean overVal = valBox.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(valBox, 5, overVal ? alpha(accent, .22f) : 0x12FFFFFF, 0x0CFFFFFF,
                overVal ? alpha(accent, .6f) : 0x1AFFFFFF);
            text(fit(formatted, valBox.w - 8, 9, true),
                valBox.x + (valBox.w - textWidth(fit(formatted, valBox.w - 8, 9, true), 9, true)) / 2,
                valBox.y + 3, 9, overVal ? INK : mix(accent, INK, .45f), true);
            tap(valBox, () -> {
                edit = new Edit(id, valBox, formatted, ignored -> {}, () -> commitNumber(min, max, input));
                edit.commitOnBlur = true;
            }, def == null ? null : () -> {
                double t = Math.clamp(def, min, max);
                if (t != value) { input.accept(t); settings.save(); }
            });
        }

        // Track
        Box trackHit = new Box(row.x + 4, row.y + 19, row.w - 8, 15);
        int cy = trackHit.y + trackHit.h / 2;
        int trackX = trackHit.x + 4;
        int trackW = Math.max(12, trackHit.w - 8);
        boolean overTrack = trackHit.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        double norm = Math.clamp((value - min) / (max - min), 0, 1);
        double visNorm = glide("sl/" + id, norm, 28.0);
        int fillW = Math.max(2, (int) Math.round(trackW * visNorm));

        // Base groove
        plate(new Box(trackX, cy - 2, trackW, 4), 2, 0x26FFFFFF, 0x18FFFFFF, 0);
        // Default value tick marker so you can always see where default sits!
        if (def != null) {
            double defNorm = Math.clamp((def - min) / (max - min), 0, 1);
            int defX = trackX + (int) Math.round(trackW * defNorm);
            fill(defX, cy - 4, 1, 8, 0x55FFFFFF);
        }
        // Risk zones: where this setting makes the module more (red/orange) or less (green) obvious.
        int riskAt = 0;
        for (var zone : riskZones(module, key, min, max, null)) {
            double from = Math.clamp((zone.from() - min) / (max - min), 0, 1), to = Math.clamp((zone.to() - min) / (max - min), 0, 1);
            int zx = trackX + (int) Math.round(trackW * from), zw = (int) Math.round(trackW * (to - from));
            if (zw <= 0) continue;
            int color = zone.add() > 0 ? dev.koth.module.KothBlatancy.color(zone.add() >= 2 ? 9 : 7) : dev.koth.module.KothBlatancy.color(1);
            fill(zx, cy + 3, zw, 2, alpha(color, zone.add() > 0 ? .8f : .45f));
            if (zone.add() > 0) fill(zone.from() > min ? zx : zx + zw - 1, cy - 4, 1, 8, alpha(color, .9f));
            if (zone.add() > 0 && value >= zone.from() && value <= zone.to()) riskAt += zone.add();
        }
        // Accent progress fill
        plate(new Box(trackX, cy - 2, fillW, 4), 2, mix(accent, 0xFFFFFFFF, .16f), accent, 0);
        // Glowing thumb (ringed in the risk colour when the value sits in a risk zone)
        int knobX = trackX + (int) Math.round(trackW * visNorm);
        boolean active = overTrack || (drag != null && drag.box.equals(trackHit));
        int riskColor = riskAt > 0 ? dev.koth.module.KothBlatancy.color(riskAt >= 2 ? 9 : 7) : 0;
        if (active) paint.softGlow(graphics, knobX, cy, 18, riskAt > 0 ? riskColor : accent, 140);
        int kr = active ? 5 : 4;
        plate(new Box(knobX - kr, cy - kr, kr * 2, kr * 2), kr, 0xFFFFFFFF, mix(accent, 0xFFFFFFFF, .4f),
            riskAt > 0 ? riskColor : alpha(accent, .9f));

        tap(trackHit, () -> {
            peekOwnerColumn = colKey;
            peekOwnerModule = module;
            final double[] lastHeard = {value};
            drag = new Slider(new Box(trackX, trackHit.y, trackW, trackHit.h), min, max, step, next -> {
                if (Math.abs(next - lastHeard[0]) > 1e-6) {
                    lastHeard[0] = next;
                    KothUiSounds.sliderDetent((float) ((next - min) / (max - min)));
                }
                input.accept(next);
            });
            drag.start(mouseX, norm);
        }, () -> {
            edit = new Edit(id, valBox, "", ignored -> {}, () -> commitNumber(min, max, input));
            edit.commitOnBlur = true;
        }, def == null ? null : () -> {
            double target = Math.clamp(def, min, max);
            if (target != value) { input.accept(target); settings.save(); }
        });
    }

    /**
     * Signature KOTH Dropdown control: a unified Dual-Thumb Range Slider on ONE track.
     * Grabs whichever handle is closer, renders a glowing accent span between min and max,
     * shows default ticks, supports Shift 10x fine-tuning, middle-click reset, and right-click text entry ("min-max").
     */
    protected void drawDualRangeSlider(String colKey, String module, String key, Box row,
                                       double low, double high, double min, double max, double step,
                                       Double defLow, Double defHigh, BiConsumer<Double, Double> onChange) {
        if (max <= min) return;
        String id = "ddrng/" + colKey + "/" + module + "/" + key;
        String formatted = formatNum(low) + " – " + formatNum(high);
        int valW = Math.max(48, Math.min(84, textWidth(formatted, 9, true) + 12));
        Box valBox = new Box(row.right() - valW - 2, row.y + 3, valW, 16);
        text(fit(key, Math.max(24, valBox.x - row.x - 10), 10, false), row.x + 5, row.y + 5, 10, mix(MUTED, INK, .65f), false);

        boolean focused = focusedField(id, valBox);
        if (focused) {
            field(id, valBox, formatted, "min-max", ignored -> {}, () -> commitRange(min, max, onChange), true, true);
        } else {
            boolean overVal = valBox.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(valBox, 5, overVal ? alpha(accent, .22f) : 0x12FFFFFF, 0x0CFFFFFF,
                overVal ? alpha(accent, .6f) : 0x1AFFFFFF);
            String shown = fit(formatted, valBox.w - 6, 9, true);
            text(shown, valBox.x + (valBox.w - textWidth(shown, 9, true)) / 2, valBox.y + 3, 9,
                overVal ? INK : mix(accent, INK, .45f), true);
            tap(valBox, () -> {
                edit = new Edit(id, valBox, formatNum(low) + "-" + formatNum(high), ignored -> {}, () -> commitRange(min, max, onChange));
                edit.commitOnBlur = true;
            }, defLow != null && defHigh != null ? () -> {
                onChange.accept(Math.clamp(defLow, min, max), Math.clamp(defHigh, min, max));
                settings.save();
            } : null);
        }

        Box trackHit = new Box(row.x + 4, row.y + 20, row.w - 8, 16);
        int cy = trackHit.y + trackHit.h / 2;
        int trackX = trackHit.x + 5;
        int trackW = Math.max(12, trackHit.w - 10);
        boolean overTrack = trackHit.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));

        double nLow = Math.clamp((low - min) / (max - min), 0, 1);
        double nHigh = Math.clamp((high - min) / (max - min), 0, 1);
        double vLow = glide("rl/" + id, nLow, 28.0);
        double vHigh = glide("rh/" + id, nHigh, 28.0);
        int xLow = trackX + (int) Math.round(trackW * vLow);
        int xHigh = trackX + (int) Math.round(trackW * vHigh);

        // Groove
        plate(new Box(trackX, cy - 2, trackW, 4), 2, 0x26FFFFFF, 0x18FFFFFF, 0);
        // Default ticks
        if (defLow != null) fill(trackX + (int) Math.round(trackW * Math.clamp((defLow - min) / (max - min), 0, 1)), cy - 4, 1, 8, 0x48FFFFFF);
        if (defHigh != null) fill(trackX + (int) Math.round(trackW * Math.clamp((defHigh - min) / (max - min), 0, 1)), cy - 4, 1, 8, 0x48FFFFFF);

        // Highlighted span between low and high
        int spanW = Math.max(3, xHigh - xLow);
        plate(new Box(xLow, cy - 2, spanW, 4), 2, mix(accent, 0xFFFFFFFF, .18f), accent, 0);

        boolean draggingThis = rangeDrag != null && rangeDrag.id.equals(id);
        boolean activeLow = draggingThis ? !rangeDrag.upper : (overTrack && Math.abs(mouseX - xLow) <= Math.abs(mouseX - xHigh));
        boolean activeHigh = draggingThis ? rangeDrag.upper : (overTrack && Math.abs(mouseX - xHigh) < Math.abs(mouseX - xLow));

        if (activeLow) paint.softGlow(graphics, xLow, cy, 18, accent, 140);
        if (activeHigh) paint.softGlow(graphics, xHigh, cy, 18, accent, 140);

        int rLow = activeLow ? 5 : 4;
        int rHigh = activeHigh ? 5 : 4;
        plate(new Box(xLow - rLow, cy - rLow, rLow * 2, rLow * 2), rLow, 0xFFFFFFFF, mix(accent, 0xFFFFFFFF, .35f), alpha(accent, .9f));
        plate(new Box(xHigh - rHigh, cy - rHigh, rHigh * 2, rHigh * 2), rHigh, 0xFFFFFFFF, mix(accent, 0xFFFFFFFF, .35f), alpha(accent, .9f));

        tap(trackHit, () -> {
            peekOwnerColumn = colKey;
            peekOwnerModule = module;
            double distLow = Math.abs(mouseX - xLow);
            double distHigh = Math.abs(mouseX - xHigh);
            // If thumbs overlap, pick upper when clicking to the right of them and lower when clicking left.
            boolean pickUpper = Math.abs(distLow - distHigh) < 2.0 ? mouseX >= xHigh : distHigh < distLow;
            final double[] lastHeard = {low, high};
            rangeDrag = new RangeDrag(id, new Box(trackX, trackHit.y, trackW, trackHit.h), min, max, step, low, high, pickUpper, (nl, nh) -> {
                if (Math.abs(nl - lastHeard[0]) > 1e-6 || Math.abs(nh - lastHeard[1]) > 1e-6) {
                    double changed = Math.abs(nl - lastHeard[0]) > 1e-6 ? nl : nh;
                    lastHeard[0] = nl;
                    lastHeard[1] = nh;
                    KothUiSounds.sliderDetent((float) ((changed - min) / (max - min)));
                }
                onChange.accept(nl, nh);
            });
            rangeDrag.start(mouseX);
        }, () -> {
            edit = new Edit(id, valBox, formatNum(low) + "-" + formatNum(high), ignored -> {}, () -> commitRange(min, max, onChange));
            edit.commitOnBlur = true;
        }, defLow != null && defHigh != null ? () -> {
            onChange.accept(Math.clamp(defLow, min, max), Math.clamp(defHigh, min, max));
            settings.save();
        } : null);
    }

    private void commitRange(double min, double max, BiConsumer<Double, Double> onChange) {
        if (edit == null) return;
        try {
            String[] parts = edit.text.trim().split("\\s*[-–,]\\s*");
            if (parts.length == 2) {
                double a = Double.parseDouble(parts[0]);
                double b = Double.parseDouble(parts[1]);
                if (Double.isFinite(a) && Double.isFinite(b) && a >= min && a <= max && b >= min && b <= max) {
                    onChange.accept(Math.min(a, b), Math.max(a, b));
                    settings.save();
                    edit = null;
                    return;
                }
            }
        } catch (NumberFormatException ignored) {}
        edit.invalid = true;
    }

    protected static String formatNum(double value) {
        if (Math.abs(value - Math.rint(value)) < 1e-6) return Long.toString(Math.round(value));
        double rounded = Math.round(value * 100.0) / 100.0;
        if (Math.abs(rounded * 10 - Math.rint(rounded * 10)) < 1e-6) return String.format(Locale.ROOT, "%.1f", rounded);
        return String.format(Locale.ROOT, "%.2f", rounded);
    }

    /** The preview card as drawn this frame (null when hidden), and its drag state. */
    protected Box showcaseCard;
    protected boolean showcaseDragging;
    private double showcaseGrabX, showcaseGrabY;
    private static final int SHOWCASE_GRIP = 70;

    /**
     * Left click on the preview card's header (not its fold button) starts moving it; a double click puts it
     * back beside its module's column. Returns true when the click was taken.
     */
    protected boolean grabShowcase(double x, double y, boolean twice) {
        Box card = showcaseCard;
        if (card == null || settings.preferences.showcaseCollapsed) return false;
        if (x < card.x || x >= card.right() || y < card.y || y >= card.y + SHOWCASE_GRIP) return false;
        if (x >= card.right() - 40 && y < card.y + 36) return false; // fold button
        if (twice) {
            settings.preferences.dropdownShowcaseX = -1;
            settings.preferences.dropdownShowcaseY = -1;
            settings.save();
            return true;
        }
        showcaseDragging = true;
        showcaseGrabX = x - card.x;
        showcaseGrabY = y - card.y;
        moveShowcase(x, y);
        return true;
    }

    protected void moveShowcase(double x, double y) {
        Box card = showcaseCard;
        int w = card == null ? 260 : card.w, h = card == null ? 300 : card.h;
        settings.preferences.dropdownShowcaseX = (int) Math.round(Math.clamp(x - showcaseGrabX, 4, Math.max(4, screenWidth - w - 4)));
        settings.preferences.dropdownShowcaseY = (int) Math.round(Math.clamp(y - showcaseGrabY, 4, Math.max(4, screenHeight - h - 4)));
    }

    protected void dropShowcase() {
        showcaseDragging = false;
        settings.save();
    }

    /** Floating 3D cosmetic/sky preview card drawn neatly beside the column of the selected visual module. */
    protected void drawFloatingShowcase() {
        KothCatalog.Entry entry = showcaseModule();
        if (entry != null) showcaseEntry = entry;
        double seconds = Math.clamp((frameTime - showcaseFrame) / 1_000_000_000.0, 0, .05);
        showcaseFrame = frameTime;
        double target = entry != null && showcaseAnchorCol != null ? 1.0 : 0.0;
        showcaseSplit += (target - showcaseSplit) * (settings.preferences.motion ? -Math.expm1(-18 * seconds) : 1.0);
        if (Math.abs(target - showcaseSplit) < .003) showcaseSplit = target;
        if (showcaseSplit <= .01 || showcaseEntry == null || showcaseAnchorCol == null) { showcaseCard = null; return; }

        int sw = settings.preferences.showcaseCollapsed ? SHOWCASE_TAB : Math.min(290, Math.max(225, (int) (screenWidth * .19)));
        int sh = Math.min(400, Math.max(270, Math.min(screenHeight - 110, showcaseAnchorCol.h)));
        // Place cleanly to the right of the anchor column; flip to left if it would clip off screen.
        int sx = showcaseAnchorCol.right() + 12;
        if (sx + sw > screenWidth - 12) sx = showcaseAnchorCol.x - sw - 12;
        sx = Math.clamp(sx, 12, Math.max(12, screenWidth - sw - 12));
        int sy = Math.clamp(showcaseAnchorCol.y, 68, Math.max(68, screenHeight - sh - 16));
        var prefs = settings.preferences;
        boolean placed = prefs.dropdownShowcaseX >= 0 && prefs.dropdownShowcaseY >= 0;
        if (placed) {
            // You dragged it somewhere: keep it there (kept on screen if the window got smaller).
            sx = Math.clamp(prefs.dropdownShowcaseX, 4, Math.max(4, screenWidth - sw - 4));
            sy = Math.clamp(prefs.dropdownShowcaseY, 4, Math.max(4, screenHeight - sh - 4));
        }

        int slide = (int) Math.round(22 * (1 - showcaseSplit));
        Box card = new Box(placed ? sx : sx + (sx >= showcaseAnchorCol.x ? slide : -slide), sy, sw, sh);
        showcaseCard = card;
        graphics.createNewRootLayer();
        // Luminous bridge line connecting showcase card to its parent column (only while it sits beside it).
        int bridgeY = Math.clamp(showcaseAnchorCol.y + 54, card.y + 18, card.bottom() - 18);
        int bx1 = card.x >= showcaseAnchorCol.right() ? showcaseAnchorCol.right() : card.right();
        int bx2 = card.x >= showcaseAnchorCol.right() ? card.x : showcaseAnchorCol.x;
        if (!placed && bx2 > bx1) fill(bx1, bridgeY, bx2 - bx1, 2, alpha(accent, .65f * (float) showcaseSplit));
        if (showcaseDragging) glow(card, 14, accent, .35f);
        paint.dialogShadow(graphics, card.x, card.y, card.w, card.h);
        Box outer = hitClip;
        clip(new Box(sx - 4, sy - 4, sw + 8, sh + 8));
        drawShowcase(showcaseEntry, card);
        unclip();
        hitClip = outer;
    }

    @Override
    protected void closeColorPicker() {
        super.closeColorPicker();
        peekOwnerColumn = null;
        peekOwnerModule = null;
    }

    /** Hook for KothDropdownGui to record hovered setting tooltip. */
    protected abstract void onSettingHovered(String label, String description);

    /** Dual-thumb range slider drag controller. */
    protected static final class RangeDrag {
        final String id;
        final Box track;
        final double min, max, step;
        double low, high;
        final boolean upper;
        final BiConsumer<Double, Double> onChange;
        private double lastX = Double.NaN;
        private double position;

        RangeDrag(String id, Box track, double min, double max, double step,
                  double low, double high, boolean upper, BiConsumer<Double, Double> onChange) {
            this.id = id;
            this.track = track;
            this.min = min;
            this.max = max;
            this.step = step;
            this.low = low;
            this.high = high;
            this.upper = upper;
            this.onChange = onChange;
        }

        private static boolean fine() {
            var client = net.minecraft.client.MinecraftClient.getInstance();
            return client != null && client.getWindow() != null
                && (InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT)
                    || InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT));
        }

        void start(double x) {
            double curNorm = ((upper ? high : low) - min) / (max - min);
            position = fine() ? Math.clamp(curNorm, 0, 1) : Math.clamp((x - track.x) / (double) track.w, 0, 1);
            lastX = x;
            if (!fine()) set(x);
        }

        void set(double x) {
            double t;
            if (Double.isNaN(lastX)) {
                t = Math.clamp((x - track.x) / (double) track.w, 0, 1);
            } else {
                double moved = (x - lastX) / (double) track.w;
                t = position = Math.clamp(position + (fine() ? moved * .1 : moved), 0, 1);
                if (!fine() && x >= track.x && x <= track.right()) {
                    t = position = Math.clamp((x - track.x) / (double) track.w, 0, 1);
                }
            }
            lastX = x;
            double requested = min + (max - min) * t;
            double snapped = step > 0 ? Math.clamp(min + Math.round((requested - min) / step) * step, min, max) : requested;
            if (upper) {
                high = Math.max(low, snapped);
            } else {
                low = Math.min(high, snapped);
            }
            onChange.accept(low, high);
        }
    }
}
