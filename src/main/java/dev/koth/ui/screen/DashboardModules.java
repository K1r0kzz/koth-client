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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** Module grid, module cards, module detail and settings controls. */
public abstract class DashboardModules extends DashboardBase {
    protected DashboardModules(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
    }

    protected static final Map<String, List<String>> SUBGROUPS = Map.of(
        "Combat", List.of("Crystal", "Cart", "Mace", "Spear-Mace", "General PvP"),
        "Visuals", List.of("ESP", "World", "HUD", "Cosmetics"));

    /** The sub-group of a Combat or Visuals module, from its name; "" for other categories. */
    protected static String subgroup(KothCatalog.Entry item) {
        String name = item.name().toLowerCase(Locale.ROOT);
        if (item.category().equals("Combat")) {
            if (hasAny(name, "spear", "lunge")) return "Spear-Mace";
            if (hasAny(name, "mace", "wind charge", "breach", "stun slam", "elytra")) return "Mace";
            if (hasAny(name, "cart", "tnt", "rail")) return "Cart";
            if (hasAny(name, "crystal", "anchor", "obsidian", "glowstone", "double hand")) return "Crystal";
            return "General PvP";
        }
        if (item.category().equals("Visuals")) {
            if (hasAny(name, "esp", "tracer", "chams", "name tag", "nametag", "outline", "glow", "highlight", "xray", "x-ray",
                "storage", "target", "finder", "prediction")) return "ESP";
            if (hasAny(name, "wing", "halo", "cape", "skin", "hat", "aura", "trail", "cosmetic", "pet", "character", "emote",
                "animation", "circle", "landing", "footstep", "shockwave", "inspect", "hand", "heat color"))
                return "Cosmetics";
            if (hasAny(name, "hud", "card", "crosshair", "keystroke", "counter", "overlay", "indicator", "notification",
                "scoreboard", "armor", "potion", "coordinates", "graph")) return "HUD";
            return "World";
        }
        return "";
    }

    private static boolean hasAny(String text, String... words) {
        for (String word : words) if (text.contains(word)) return true;
        return false;
    }

    protected void drawModules(Box area) {
        if (detailModule != null) {
            drawModuleDetail(area);
            return;
        }
        List<KothCatalog.Entry> group = catalog.modules().stream()
            .filter(item -> category.equals("All modules") || item.category().equals(category)).toList();
        String query = search.toLowerCase(Locale.ROOT).trim();
        List<KothCatalog.Entry> results = group.stream()
            .filter(item -> KothCatalog.displayName(item.name()).toLowerCase(Locale.ROOT).contains(query)
                || item.settings().stream().anyMatch(option -> label(option).toLowerCase(Locale.ROOT).contains(query)))
            .filter(item -> pvp.isEmpty() || !item.category().equals("Combat") || item.modes().contains(pvp))
            .filter(item -> subgroup.isEmpty() || subgroup(item).equals(subgroup))
            .filter(item -> filter == 0 || (filter == 1 ? enabled(item.name()) : favorite(item.name())))
            .toList();
        if (area.h < 88) return;
        int heading = area.w < 340 ? 23 : 27;
        int titleWidth = typography.heading(graphics, category, area.x, area.y, heading, INK);
        String count = results.size() + " of " + group.size() + " · "
            + group.stream().filter(item -> enabled(item.name())).count() + " enabled";
        int countX = area.x + titleWidth + 12;
        Box gridButton = new Box(area.right() - 118, area.y + 2, 118, 28);
        if (countX + textWidth(count, 11, false) <= gridButton.x - 10) text(count, countX, area.y + 12, 11, MUTED, false);
        String gridLabel = switch (settings.preferences.dashboardGrid) {
            case "List" -> "☰  List";
            case "2 Columns" -> "▦  2 columns";
            case "3 Columns" -> "▦  3 columns";
            default -> "▦  Auto grid";
        };
        button(gridButton, gridLabel + "  ⌄", false, () -> showPopup(gridButton, settings.preferences.dashboardGrid, GRID_MODES, next -> {
            settings.preferences.dashboardGrid = next;
            settings.save();
            restartCatalog();
        }));
        int filterX = area.x;
        for (int i = 0; i < FILTERS.size(); i++) {
            int next = i;
            int w = 26 + textWidth(FILTERS.get(i), 11, false);
            button(new Box(filterX, area.y + 48, w, 31), FILTERS.get(i), filter == i, () -> {
                filter = next;
                restartCatalog();
            });
            filterX += w + 5;
        }
        boolean wrapped = filterX + 107 > area.right();
        Box modes = new Box(wrapped ? area.x : filterX, area.y + (wrapped ? 84 : 48), 107, 31);
        button(modes, PVP.get(pvp) + "  ▾", false, () ->
            showPopup(modes, PVP.values().stream().toList(), value -> {
                for (var entry : PVP.entrySet()) if (entry.getValue().equals(value)) pvp = entry.getKey();
                restartCatalog();
            }));

        int gridTop = wrapped ? 130 : 94;
        // Sub-groups inside Combat and Visuals.
        var groups = SUBGROUPS.get(category);
        if (groups == null) subgroup = "";
        else {
            int gx = area.x, gy = area.y + gridTop - 4;
            for (String name : new ArrayList<>(java.util.stream.Stream.concat(java.util.stream.Stream.of(""), groups.stream()).toList())) {
                String label = name.isEmpty() ? "All" : name;
                long size = name.isEmpty() ? group.size() : group.stream().filter(item -> subgroup(item).equals(name)).count();
                if (size == 0) continue;
                String caption = label + "  " + size;
                int w = textWidth(caption, 10, false) + 18;
                if (gx + w > area.right()) break;
                button(new Box(gx, gy, w, 24), caption, subgroup.equals(name), () -> { subgroup = name; restartCatalog(); });
                gx += w + 5;
            }
            gridTop += 30;
        }
        if (query.isEmpty()) gridTop += drawQuickStrip(new Box(area.x, area.y + gridTop, area.w, 26));
        Box body = new Box(area.x, area.y + gridTop, area.w, area.h - gridTop);
        if (body.h <= 40) return;
        moduleViewportHeight = body.h;
        KothCatalog.Entry selected = selectedModule == null ? null
            : catalog.modules().stream().filter(item -> item.name().equals(selectedModule)).findFirst().orElse(null);
        if (selected == null) selectedModule = null;
        // The list gives up its right side to the settings panel with an interruptible ease-out.
        double seconds = Math.clamp((frameTime - panelSplitFrame) / 1_000_000_000.0, 0, .05);
        panelSplitFrame = frameTime;
        double target = selected != null ? 1 : 0;
        panelSplit += (target - panelSplit) * (settings.preferences.motion ? -Math.expm1(-22 * seconds) : 1);
        if (Math.abs(target - panelSplit) < .002) panelSplit = target;
        if (selected != null) panelModule = selected;
        // Sizes snap to their final values and the panel slides in under a clip, so the animation
        // never changes a width (every new width would re-rasterize the rows and panel textures).
        int panelWidth = (int)Math.round(Math.min(400, Math.max(300, body.w * .42)));
        boolean open = selected != null;
        Box list = new Box(body.x, body.y, body.w - (open ? panelWidth + 14 : 0), body.h);
        drawModuleList(results, list);
        if (panelSplit > .01 && panelModule != null) {
            int panelHeight = Math.clamp(settingsPanelHeight(panelModule, panelWidth), Math.min(260, body.h), body.h);
            int slide = (int)Math.round((panelWidth + 14) * (1 - panelSplit));
            Box slot = new Box(body.right() - panelWidth - 14, body.y, panelWidth + 14, body.h);
            Box panelBox = new Box(body.right() - panelWidth + slide, body.bottom() - panelHeight, panelWidth, panelHeight);
            Box outer = hitClip;
            // The clip reaches 12 px left of the panel so its edge shade shows.
            clip(intersection(slot, new Box(panelBox.x - 12, panelBox.y, panelBox.w + 12, panelBox.h)));
            drawSettingsPanel(panelModule, panelBox);
            unclip();
            hitClip = outer;
        }
    }

    /**
     * Favorites first, then the modules opened most recently: one click opens a module's settings,
     * right click switches it on or off. Returns the height it used (0 when there is nothing to show).
     */
    protected int drawQuickStrip(Box strip) {
        List<KothCatalog.Entry> chips = new ArrayList<>();
        for (var item : catalog.modules()) if (favorite(item.name())) chips.add(item);
        for (String recent : settings.preferences.recentModules) {
            catalog.modules().stream().filter(item -> item.name().equals(recent) && !chips.contains(item)).findFirst().ifPresent(chips::add);
        }
        if (chips.isEmpty()) return 0;
        int x = strip.x;
        for (var item : chips) {
            String name = item.name();
            boolean fav = favorite(name), on = enabled(name);
            String label = KothCatalog.displayName(name);
            int w = textWidth(label, 11, on) + 34;
            if (x + w > strip.right()) break;
            Box chip = new Box(x, strip.y, w, strip.h);
            float over = (float)ease(rowHover, "chip/" + name, chip.has(mouseX, mouseY) ? 1 : 0, 18);
            boolean open = name.equals(selectedModule);
            int fill = open ? alpha(accent, .22f) : 0x12FFFFFF;
            plate(chip, 8, fill, fill, open ? alpha(accent, .8f) : alpha(accent, on ? .45f : .12f));
            if (over > .01f) paint.fadingPanel(graphics, chip.x, chip.y, chip.w, chip.h, 8, alpha(accent, .14f), alpha(accent, .6f), Math.round(255 * over));
            text(fav ? "★" : "↺", chip.x + 9, chip.y + 6, 11, fav ? accent : MUTED, fav);
            text(label, chip.x + 24, chip.y + 6, 11, on ? mix(accent, INK, .35f) : INK, on);
            tap(chip, () -> { if (!open) selectModule(item); }, () -> toggleModule(name, on));
            x += w + 6;
        }
        return strip.h + 10;
    }

    protected static final int ROW_HEIGHT = 60, ROW_GAP = 6;

    protected int rowHeight() { return settings.preferences.compactDashboard ? 44 : ROW_HEIGHT; }

    protected static final List<String> GRID_MODES = List.of("Auto", "List", "2 Columns", "3 Columns");
    protected static final int GRID_GAP = 8;

    /** How many module cards fit side by side in a list this wide, for the chosen layout. */
    protected int gridColumns(int width) {
        return switch (settings.preferences.dashboardGrid) {
            case "List" -> 1;
            case "2 Columns" -> width >= 520 ? 2 : 1;
            case "3 Columns" -> width >= 780 ? 3 : width >= 520 ? 2 : 1;
            default -> width >= 1060 ? 3 : width >= 600 ? 2 : 1;
        };
    }

    protected int gridCardHeight() { return settings.preferences.compactDashboard ? 66 : 92; }

    /** Modules as rows (one per line) or as a 2 / 3 column card grid: name, description, risk, key, star and switch. */
    protected void drawModuleList(List<KothCatalog.Entry> results, Box viewport) {
        int cols = gridColumns(viewport.w - 10);
        int rowH = cols > 1 ? gridCardHeight() : rowHeight();
        int gap = cols > 1 ? GRID_GAP : ROW_GAP;
        int rows = (results.size() + cols - 1) / cols;
        int content = Math.max(0, rows * (rowH + gap) - gap);
        int maxScroll = Math.max(0, content - viewport.h);
        scroll = Math.clamp(scroll, 0, maxScroll);
        double seconds = Math.clamp((frameTime - catalogScrollFrame) / 1_000_000_000.0, 0, .05);
        catalogScrollFrame = frameTime;
        double blend = settings.preferences.motion ? -Math.expm1(-19 * seconds) : 1;
        catalogScrollPosition += (scroll - catalogScrollPosition) * blend;
        if (Math.abs(scroll - catalogScrollPosition) < .25) catalogScrollPosition = scroll;
        catalogScrollPosition = Math.clamp(catalogScrollPosition, 0, maxScroll);
        scrollers.add(new Scroll(viewport, delta -> scroll = Math.clamp(scroll + delta, 0, maxScroll)));
        // Rows within one viewport above or below are drawn invisibly, a few more each frame, so their
        // text is rasterized before scrolling reveals them.
        long warmKey = catalogChanged * 31 + results.size() * 7L + viewport.w + cols * 131L;
        if (warmKey != catalogWarmKey) { catalogWarmKey = warmKey; catalogWarmRows = 0; }
        int warmed = 0;
        int rowWidth = viewport.w - (maxScroll > 0 ? 10 : 0);
        int cellW = cols > 1 ? (rowWidth - (cols - 1) * gap) / cols : rowWidth;
        double elapsed = (System.nanoTime() - catalogChanged) / 1_000_000.0;
        Box outer = hitClip;
        clip(viewport);
        int top = viewport.y - (int)Math.round(catalogScrollPosition);
        for (int i = 0; i < results.size(); i++) {
            int y = top + (i / cols) * (rowH + gap);
            int cellX = viewport.x + (i % cols) * (cellW + gap);
            boolean visible = y + rowH > viewport.y && y < viewport.bottom();
            boolean near = y + rowH > viewport.y - viewport.h && y < viewport.bottom() + viewport.h;
            if (!visible && !(near && warmed++ < catalogWarmRows)) continue;
            int realMouseX = mouseX, realMouseY = mouseY;
            if (!visible) { mouseX = Integer.MIN_VALUE / 2; mouseY = Integer.MIN_VALUE / 2; }
            double progress = Math.clamp((elapsed - i * 22) / 260, 0, 1);
            int shift = settings.preferences.motion && i < 10 ? (int)Math.round(8 * Math.pow(1 - progress, 3)) : 0;
            rowReveal = settings.preferences.motion && i < 10 ? Math.clamp((elapsed - i * 22 - 120) / 420, 0, 1) : 1;
            if (cols > 1) drawModuleTile(results.get(i), new Box(cellX, y + shift, cellW, rowH));
            else drawModuleRow(results.get(i), new Box(viewport.x, y + shift, rowWidth, rowH));
            mouseX = realMouseX;
            mouseY = realMouseY;
        }
        if (catalogWarmRows < results.size()) catalogWarmRows += 2;
        if (results.isEmpty()) text("No modules match this filter.", viewport.x + 4, viewport.y + 8, 13, MUTED, false);
        unclip();
        hitClip = outer;
        scrollBar(viewport, (int)Math.round(catalogScrollPosition), maxScroll, content);
    }

    /** 0..1 while a row is entering; the blatancy meter fills with it. */
    protected double rowReveal = 1;

    protected void drawModuleRow(KothCatalog.Entry item, Box box) {
        String name = item.name();
        boolean active = enabled(name);
        boolean chosen = name.equals(selectedModule);
        boolean hover = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        // Hover eases in and out; the highlight is one cached tile drawn at a changing opacity.
        float lift = (float)ease(rowHover, name, hover ? 1 : 0, 18);
        // State lives in the surface: selected rows carry an accent edge, enabled rows a faint accent tint.
        int fill = chosen ? mix(ROW_FILL, accent, .10f) : active ? mix(ROW_FILL, accent, .05f) : ROW_FILL;
        plate(box, 10, fill, fill, chosen ? alpha(accent, .55f) : active ? alpha(accent, .22f) : 0x0FFFFFFF);
        if (!chosen && lift > .01f) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 10, ROW_HOVER, 0x22FFFFFF, Math.round(255 * lift));
        boolean picked = multiSelected.contains(name);
        if (picked) plate(box, 10, 0, 0, alpha(accent, .95f));
        boolean motion = settings.preferences.motion;
        // Toggling a module washes the row in the accent colour for a moment.
        Long toggled = switchChanged.get(name);
        if (motion && toggled != null) {
            double since = (frameTime - toggled) / 1_000_000.0;
            if (since < 290) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 10, alpha(accent, active ? .16f : .07f), alpha(accent, .5f),
                Math.round(255 * (float)(since < 50 ? since / 50 : 1 - (since - 50) / 240)));
        }
        tap(box, () -> { if (shiftDown()) toggleMultiSelect(name); else selectModule(item); }, () -> selectModule(item));
        boolean compactRow = settings.preferences.compactDashboard;
        // Compact rows drop the description line; it appears as a tooltip on hover instead.
        if (compactRow && hover) frameHoveredModule = name;
        int middle = box.y + box.h / 2;

        int x = box.x + 18 + Math.round(2 * lift);
        if (picked) text("✓", x - 5, middle - 11, 13, accent, true);
        else text(chosen ? "⌄" : "›", x - 4, middle - (chosen ? 13 : 11), 14, chosen ? accent : mix(0x66FFFFFF, 0xCCFFFFFF, lift), false);
        x += 14;
        int textRight = box.right() - 64;
        // Bound key as a small keycap next to the switch, in the accent colour.
        int code = KothRuntimeModules.hasModuleKey(name) ? KothRuntimeModules.moduleKeyCode(name) : -1;
        if (code > 0) {
            String bind = KothHudCards.shortKey(KothRuntimeModules.moduleKey(name));
            int capW = textWidth(bind, 9, true) + 12;
            Box cap = new Box(box.right() - 58 - capW, middle - 7, capW, 15);
            if (cap.x > x + 60) {
                plate(cap, 4, active ? mix(accent, INK, .1f) : alpha(accent, .18f), active ? accent : alpha(accent, .1f),
                    alpha(accent, active ? 1 : .7f));
                text(bind, cap.x + 6, cap.y + 2, 9, active ? base : mix(accent, INK, .5f), true);
                textRight = Math.min(textRight, cap.x - 8);
            }
        }
        marqueeText("row:" + name, KothCatalog.displayName(name), x, box.y + (compactRow ? 8 : 10), textRight - x, 13,
            active ? mix(accent, INK, .32f) : INK, true, hover);
        if (!compactRow) {
            String description = moduleDescription(item);
            text(fit(description, textRight - x, 11, false), x, box.y + 28, 11, MUTED, false);
        }

        // Risk as one quiet line: the label takes its colour only when it matters (Closet and up), the score stays muted.
        var score = KothBlatancy.score(name);
        Box meter = new Box(x - 2, box.y + (compactRow ? 26 : 43), 120, 12);
        String risk = score.label();
        int riskColor = score.level() >= 4 ? score.color() : MUTED;
        text(risk, meter.x + 2, meter.y - 1, 10, riskColor, false);
        text(score.level() + "/10", meter.x + 2 + textWidth(risk, 10, false) + 5, meter.y - 1, 10, alpha(MUTED, .7f), false);
        tap(meter, () -> { selectModule(item); whyOpen = true; selectedModule = name; }, null);

        Box toggle = new Box(box.right() - 50, middle - 9, 32, 18);
        if (KothRuntimeModules.implemented(name)) {
            switchControl(toggle, active, progress(switchChanged.get(name), 290), () -> toggleModule(name, active));
        } else {
            text("—", toggle.x + 11, toggle.y + 1, 11, MUTED, false);
        }
    }

    /**
     * One module card in the grid: icon badge, name, a line of description, a colour-coded risk pill and its key,
     * with the star and switch on the right. Enabled cards get an accent wash and a lit left bar. Click opens the
     * settings, right-click switches the module on or off.
     */
    protected void drawModuleTile(KothCatalog.Entry item, Box box) {
        String name = item.name();
        boolean active = enabled(name);
        boolean chosen = name.equals(selectedModule);
        boolean live = KothRuntimeModules.implemented(name);
        boolean hover = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        boolean compact = settings.preferences.compactDashboard;
        boolean motion = settings.preferences.motion;
        double t = (frameTime - opened) / 1_000_000_000.0;
        float lift = (float)ease(rowHover, name, hover ? 1 : 0, 18);
        float on = (float)ease(rowHover, "on/" + name, active ? 1 : 0, 14);
        int fill = chosen ? mix(ROW_FILL, accent, .10f) : ROW_FILL;
        plate(box, 10, fill, fill, chosen ? alpha(accent, .62f) : HAIRLINE);
        if (on > .01f) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 10, alpha(accent, .085f), alpha(accent, .34f), Math.round(255 * on));
        if (!chosen && lift > .01f) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 10, ROW_HOVER, alpha(accent, .30f), Math.round(255 * lift));
        edgeLight(box, 10, .7f + .7f * lift);
        boolean picked = multiSelected.contains(name);
        if (picked) {
            glow(box, 10, accent, .22f);
            plate(box, 10, 0, 0, alpha(accent, .95f));
        }
        edgeReveal(box, 10, 1f);
        Long toggled = switchChanged.get(name);
        if (motion && toggled != null) {
            double since = (frameTime - toggled) / 1_000_000.0;
            if (since < 290) paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 10, alpha(accent, active ? .18f : .07f), alpha(accent, .55f),
                Math.round(255 * (float)(since < 50 ? since / 50 : 1 - (since - 50) / 240)));
        }
        if (chosen && motion) drawSheen(box, t);
        if (on > .01f) {
            int barH = Math.max(2, Math.round((box.h - 24) * on));
            int barY = box.y + (box.h - barH) / 2;
            float breathe = motion ? .5f + .5f * (float)Math.sin(t * 2.2 + name.hashCode() % 7) : .6f;
            paint.fadingPanel(graphics, box.x - 1, barY - 2, 6, barH + 4, 3, alpha(accent, .35f), 0, Math.round(255 * on * (.35f + .45f * breathe)));
            fill(box.x + 1, barY, 2, barH, alpha(accent, on));
        }
        tap(box, () -> { if (shiftDown()) toggleMultiSelect(name); else selectModule(item); },
            () -> { if (live) toggleModule(name, active); else selectModule(item); });
        if (compact && hover) frameHoveredModule = name;

        int pad = compact ? 10 : 12;
        Box badge = new Box(box.x + pad, box.y + pad, 24, 24);
        int badgeFill = alpha(accent, .12f + .12f * on);
        plate(badge, 7, badgeFill, badgeFill, alpha(accent, .22f + .35f * on));
        drawModuleIcon(moduleIcon(item), badge.x + 4, badge.y + 4, 16, active ? mix(accent, 0xFFFFFFFF, .25f) : mix(MUTED, INK, .35f + .45f * lift));
        if (picked) {
            Box tick = new Box(badge.right() - 9, badge.y - 5, 14, 14);
            plate(tick, 7, accent, accent, 0);
            text("✓", tick.x + 3, tick.y + 1, 9, luminance(accent) > .6f ? 0xFF0B0B10 : 0xFFFFFFFF, true);
        }

        Box toggle = new Box(box.right() - pad - 32, box.y + pad + 3, 32, 18);
        if (live) switchControl(toggle, active, progress(switchChanged.get(name), 290), () -> toggleModule(name, active));
        else text("—", toggle.x + 11, toggle.y + 1, 11, MUTED, false);
        int textRight = toggle.x - 8;
        boolean fav = favorite(name);
        float starAlpha = fav ? 1 : lift;
        if (starAlpha > .03f) {
            Box star = new Box(toggle.x - 22, box.y + pad + 3, 18, 18);
            boolean overStar = star.has(mouseX, mouseY) && hover;
            text(fav ? "★" : "☆", star.x + 3, star.y + 1, 13, fav ? accent : alpha(overStar ? INK : MUTED, starAlpha), false);
            tap(star, () -> {
                var state = state(name);
                state.favorite = !state.favorite;
                settings.save();
                KothUiSounds.click();
            }, null);
            textRight = star.x - 4;
        }
        int nameX = badge.right() + 10;
        marqueeText("tile:" + name, KothCatalog.displayName(name), nameX, box.y + pad + (compact ? 5 : 1), textRight - nameX, 13,
            active ? mix(accent, INK, .32f) : INK, true, hover);
        if (!compact) text(fit(moduleDescription(item), box.right() - pad - nameX, 11, false), nameX, box.y + pad + 18, 11, MUTED, false);

        int by = box.bottom() - pad - 15;
        var score = KothBlatancy.score(name);
        String risk = score.label() + "  " + score.level() + "/10";
        Box pill = new Box(compact ? nameX : box.x + pad, by, textWidth(risk, 9, true) + 20, 15);
        int riskColor = score.color();
        plate(pill, 7, alpha(riskColor, .15f), alpha(riskColor, .15f), alpha(riskColor, .42f));
        plate(new Box(pill.x + 6, pill.y + 5, 5, 5), 2, riskColor, riskColor, 0);
        text(risk, pill.x + 14, pill.y + 3, 9, mix(riskColor, INK, .35f), true);
        tap(pill, () -> { selectModule(item); whyOpen = true; selectedModule = name; }, null);
        int right = box.right() - pad;
        int code = KothRuntimeModules.hasModuleKey(name) ? KothRuntimeModules.moduleKeyCode(name) : -1;
        if (code > 0) {
            String bind = KothHudCards.shortKey(KothRuntimeModules.moduleKey(name));
            int capW = textWidth(bind, 9, true) + 12;
            Box cap = new Box(right - capW, by, capW, 15);
            if (cap.x > pill.right() + 6) {
                plate(cap, 4, active ? mix(accent, INK, .1f) : alpha(accent, .18f), active ? accent : alpha(accent, .1f), alpha(accent, active ? 1 : .7f));
                text(bind, cap.x + 6, cap.y + 3, 9, active ? base : mix(accent, INK, .5f), true);
                right = cap.x - 6;
            }
        }
        int count = item.settings().size();
        if (count > 0) {
            String settingsLabel = count + (count == 1 ? " setting" : " settings");
            int sw = textWidth(settingsLabel, 9, false);
            if (right - sw > pill.right() + 8) text(settingsLabel, right - sw, by + 3, 9, alpha(MUTED, .8f + .2f * lift), false);
        }
    }

    /** A small chip on the settings panel's category line; returns the x after it (nothing when it does not fit). */
    private int headerChip(int x, int y, int limit, String label, Runnable action) {
        Box chip = new Box(x, y, textWidth(label, 10, false) + 12, 16);
        if (chip.right() > limit) return x;
        boolean over = chip.has(mouseX, mouseY);
        plate(chip, 5, over ? alpha(accent, .22f) : 0x10FFFFFF, over ? alpha(accent, .22f) : 0x10FFFFFF, alpha(accent, over ? .7f : .3f));
        text(label, chip.x + 6, chip.y + 3, 10, over ? INK : MUTED, false);
        tap(chip, action, null);
        return chip.right() + 6;
    }

    /** A soft band of light that sweeps across a box every few seconds (clipped to the box). */
    protected void drawSheen(Box box, double t) {
        double cycle = (t % 3.2) / 1.1;
        if (cycle >= 1) return;
        int band = 46;
        int center = box.x - band + (int)Math.round((box.w + band * 2) * (1 - Math.pow(1 - cycle, 2)));
        graphics.enableScissor(box.x + 1, box.y + 1, box.right() - 1, box.bottom() - 1);
        try {
            for (int i = -band / 2; i < band / 2; i += 2) {
                float k = 1 - Math.abs(i) / (band / 2f);
                fill(center + i, box.y + 1, 2, box.h - 2, alpha(0xFFFFFFFF, .07f * k * k));
            }
        } finally {
            graphics.disableScissor();
        }
    }

    /** Ten small segments in the blatancy colour; empty ones stay as a faint track. */
    protected void drawBlatancyMeter(KothBlatancy.Score score, int x, int y, int segment, int height) {
        drawBlatancyMeter(score, x, y, segment, height, 1);
    }

    /** reveal 0..1 fills the segments one after another. */
    protected void drawBlatancyMeter(KothBlatancy.Score score, int x, int y, int segment, int height, double reveal) {
        double lit = score.level() * reveal;
        for (int i = 0; i < 10; i++) {
            float on = (float)Math.clamp(lit - i, 0, 1);
            int color = on <= 0 ? 0x17FFFFFF : on >= 1 ? score.color() : mix(0x17FFFFFF, score.color(), on);
            fill(x + i * (segment + 2), y, segment, height, color);
        }
    }

    /** Eases a keyed position toward target; the first call jumps straight there. */
    protected double glide(String key, double target, double rate) {
        if (!glideValues.containsKey(key)) {
            glideValues.put(key, target);
            lastEaseFrame.put(key, frameTime);
            return target;
        }
        double seconds = Math.clamp((frameTime - lastEaseFrame.getOrDefault(key, frameTime)) / 1_000_000_000.0, 0, .05);
        lastEaseFrame.put(key, frameTime);
        double value = glideValues.get(key);
        value += (target - value) * (settings.preferences.motion ? -Math.expm1(-rate * seconds) : 1);
        if (Math.abs(target - value) < .05) value = target;
        glideValues.put(key, value);
        return value;
    }

    /** Frame-rate independent ease toward target for a keyed value; returns the new value. */
    protected double ease(java.util.Map<String, Double> values, String key, double target, double rate) {
        double seconds = Math.clamp((frameTime - lastEaseFrame.getOrDefault(key, frameTime)) / 1_000_000_000.0, 0, .05);
        lastEaseFrame.put(key, frameTime);
        double value = values.getOrDefault(key, target == 0 ? 0 : 0d);
        value += (target - value) * (settings.preferences.motion ? -Math.expm1(-rate * seconds) : 1);
        if (Math.abs(target - value) < .004) value = target;
        if (value == 0) values.remove(key); else values.put(key, value);
        return value;
    }

    private static final java.util.Map<String, String> OWN_DESCRIPTIONS = new java.util.HashMap<>();

    protected String moduleDescription(KothCatalog.Entry item) {
        String rated = KothBlatancy.description(item.name());
        if (!rated.isEmpty()) return rated;
        String written = MODULE_DESCRIPTIONS.get(item.name());
        if (written != null) return written;
        return OWN_DESCRIPTIONS.computeIfAbsent(item.name(), name -> {
            // Modules that came with their own text.
            String own = dev.koth.addon.fx.KothPortedVisuals.description(name);
            var visual = own == null ? dev.koth.addon.fx.KothFxVisuals.module(name) : null;
            if (visual != null) own = visual.description();
            return own != null && !own.isBlank() ? own : "Configure " + KothCatalog.displayName(name) + ".";
        });
    }

    protected void selectModule(KothCatalog.Entry item) {
        if (item.name().equals(selectedModule)) {
            selectedModule = null;
            KothUiSounds.panelClose();
        } else {
            selectedModule = item.name();
            var recent = settings.preferences.recentModules;
            recent.remove(item.name());
            recent.addFirst(item.name());
            while (recent.size() > 8) recent.removeLast();
            whyOpen = false;
            optionScroll.remove(item.name());
            settingsOpened.put(item.name(), System.nanoTime());
            KothUiSounds.panelOpen();
        }
        popup = null;
        keyCapture = null;
        edit = null;
    }

    protected void toggleModule(String name, boolean active) {
        if (KothRuntimeModules.setEnabled(name, !active)) {
            remember(KothCatalog.displayName(name) + (active ? " on" : " off"), name, null, () -> {
                KothRuntimeModules.setEnabled(name, active);
                switchChanged.put(name, System.nanoTime());
            }, () -> {
                KothRuntimeModules.setEnabled(name, !active);
                switchChanged.put(name, System.nanoTime());
            });
            switchChanged.put(name, System.nanoTime());
            KothUiSounds.toggle(name, !active);
        }
    }

    protected static final int PANEL_HEADER = 112;

    protected int whyHeight(KothCatalog.Entry item, int width) {
        if (!whyOpen) return 0;
        int height = 12;
        for (var reason : KothBlatancy.score(item.name()).reasons()) height += wrap(reason.text(), width - 40).size() * 15 + 6;
        return height;
    }

    protected int settingsPanelHeight(KothCatalog.Entry item, int width) {
        int inner = width - 28;
        return PANEL_HEADER + whyHeight(item, inner) + presetsHeight(item) + optionsHeight(item, inner - 9) + 22;
    }

    protected int presetsHeight(KothCatalog.Entry item) {
        return KothPresets.available(item.name(), item.settings()) ? 32 : 0;
    }

    /** Legit / Balanced / Blatant: moves only the settings that change how obvious the module is. */
    private void drawPresets(KothCatalog.Entry item, Box row) {
        String name = item.name();
        var current = KothPresets.current(name, item.settings(), key -> currentOption(item, key));
        text("Preset", row.x, row.y + 6, 10, MUTED, true);
        int left = row.x + textWidth("Preset", 10, true) + 12, gap = 5;
        var presets = KothPresets.Preset.values();
        int w = (row.right() - left - gap * (presets.length - 1)) / presets.length;
        for (int i = 0; i < presets.length; i++) {
            var preset = presets[i];
            int bx = left + i * (w + gap);
            Box box = new Box(bx, row.y, i == presets.length - 1 ? row.right() - bx : w, row.h);
            button(box, preset.label, preset == current, () -> applyPreset(item, preset));
        }
    }

    protected JsonElement currentOption(KothCatalog.Entry item, String key) {
        for (var option : item.settings()) {
            if (!label(option).equals(key)) continue;
            var state = settings.preferences.modules.get(item.name());
            JsonElement stored = state == null ? option.get(2) : state.options.getOrDefault(key, option.get(2));
            return KothRuntimeModules.settingValue(item.name(), key, stored);
        }
        return null;
    }

    /** Applies a preset as one undo step. */
    protected void applyPreset(KothCatalog.Entry item, KothPresets.Preset preset) {
        String name = item.name();
        var values = KothPresets.values(name, item.settings(), preset);
        List<Runnable> restores = new ArrayList<>();
        boolean wasUndoing = undoing;
        undoing = true;
        try {
            for (var option : item.settings()) {
                String key = label(option);
                JsonElement next = values.get(key);
                if (next == null || !KothRuntimeModules.settingEditable(name, key)) continue;
                JsonElement fallback = option.get(2), old = currentOption(item, key);
                if (old == null || old.equals(next)) continue;
                JsonElement before = old.deepCopy();
                if (saveOption(name, key, fallback, next)) restores.add(() -> saveOption(name, key, fallback, before));
            }
        } finally {
            undoing = wasUndoing;
        }
        if (restores.isEmpty()) return;
        remember(preset.label + " preset (" + KothCatalog.displayName(name) + ")", name, null,
            () -> restores.forEach(Runnable::run), () -> applyPreset(item, preset));
        settings.notices.add("preset:" + name, KothCatalog.displayName(name) + ": " + preset.label + " preset", true);
        KothUiSounds.toggle(name, true);
    }

    /**
     * Where a number setting changes the module's blatancy level, from the module ratings: "&gt;" rules mark the stretch
     * above their threshold, "&lt;" rules the stretch below it. {@code only} keeps one kind (for range sliders), or null.
     */
    protected List<RiskZone> riskZones(String module, String setting, double min, double max, String only) {
        List<RiskZone> zones = null;
        for (var rule : dev.koth.module.KothBlatancy.rules(module)) {
            if (!rule.setting().equals(setting) || rule.add() == 0 || only != null && !only.equals(rule.op())) continue;
            double threshold;
            try { threshold = rule.value().getAsDouble(); } catch (RuntimeException notNumber) { continue; }
            RiskZone zone = switch (rule.op()) {
                case ">" -> threshold < max ? new RiskZone(Math.max(min, threshold), max, rule.add()) : null;
                case "<" -> threshold > min ? new RiskZone(min, Math.min(max, threshold), rule.add()) : null;
                default -> null;
            };
            if (zone == null) continue;
            if (zones == null) zones = new ArrayList<>();
            zones.add(zone);
        }
        return zones == null ? List.of() : zones;
    }

    /** Last blatancy level shown per module, and when and by how much it last changed (live risk feedback). */
    private record RiskPulse(int level, int delta, long at) {}
    private final Map<String, RiskPulse> riskPulses = new HashMap<>();

    /** The settings of the selected module, anchored to the bottom right of the module area. */
    protected void drawSettingsPanel(KothCatalog.Entry item, Box panel) {
        String name = item.name();
        // Inspector drawer: soft shade on its leading edge, the panel, a lit rim and an accent hairline on top.
        paint.fadingPanel(graphics, panel.x - 10, panel.y + 6, 12, panel.h - 12, 6, 0xFF000000, 0, 46);
        plate(panel, 12, PANEL_FILL, PANEL_FILL, alpha(mix(HAIRLINE, accent, .25f), .9f));
        edgeLight(panel, 12, .8f);
        gradientLine(panel.x + 14, panel.y, panel.w - 28, alpha(accent, .55f));
        int x = panel.x + 16, right = panel.right() - 16;
        Box badge = new Box(x, panel.y + 16, 30, 30);
        plate(badge, 8, alpha(accent, .16f), alpha(accent, .16f), alpha(accent, .30f));
        drawModuleIcon(moduleIcon(item), badge.x + 5, badge.y + 5, 20);
        // The bind button (and its ✕) share the header row: keep the title clear of them.
        int bindArea = KothRuntimeModules.hasModuleKey(name)
            ? 70 + Math.min(150, textWidth("Bind  " + KothRuntimeModules.moduleKey(name), 10, false) + 22) + 30 : 120;
        text(fit(KothCatalog.displayName(name), Math.max(60, right - x - 42 - bindArea), 15, true), x + 42, panel.y + 15, 15, INK, true);
        text(item.category(), x + 42, panel.y + 34, 11, MUTED, false);
        var custom = settings.preferences.modules.get(name);
        if (custom != null && custom.options != null && !custom.options.isEmpty()) {
            // Reset every setting of this module to its default (one Ctrl+Z step brings them all back).
            int resetX = x + 42 + textWidth(item.category(), 11, false) + 10;
            Box resetAll = new Box(resetX, panel.y + 32, textWidth("Reset all", 10, false) + 12, 16);
            boolean over = resetAll.has(mouseX, mouseY);
            plate(resetAll, 5, over ? alpha(accent, .22f) : 0x10FFFFFF, over ? alpha(accent, .22f) : 0x10FFFFFF, alpha(accent, over ? .7f : .3f));
            text("Reset all", resetAll.x + 6, resetAll.y + 3, 10, over ? INK : MUTED, false);
            tap(resetAll, () -> resetModule(item), null);
        }
        {
            // Copy this module's settings as a code, or paste a code from another module or player.
            int chipX = x + 42 + textWidth(item.category(), 11, false) + 10;
            if (custom != null && custom.options != null && !custom.options.isEmpty()) chipX += textWidth("Reset all", 10, false) + 18;
            int limit = right - bindArea;
            chipX = headerChip(chipX, panel.y + 32, limit, "Copy", () -> copyModuleShareCode(item));
            headerChip(chipX, panel.y + 32, limit, "Paste", () -> pasteModuleShareCode(item));
        }
        boolean active = enabled(name);
        if (KothRuntimeModules.implemented(name)) {
            switchControl(new Box(right - 62, panel.y + 21, 32, 18), active,
                progress(switchChanged.get(name), 290), () -> toggleModule(name, active));
        }
        Box close = new Box(right - 20, panel.y + 18, 22, 22);
        text("×", close.x + 6, close.y + 1, 16, close.has(mouseX, mouseY) ? INK : MUTED, false);
        tap(close, () -> selectModule(item), null);

        var score = KothBlatancy.score(name);
        // Live feedback: when a setting moves the level, the chip flashes and shows the change for a moment.
        var pulse = riskPulses.get(name);
        if (pulse == null || pulse.level() != score.level()) {
            pulse = new RiskPulse(score.level(), pulse == null ? 0 : score.level() - pulse.level(), pulse == null ? 0 : frameTime);
            riskPulses.put(name, pulse);
        }
        double pulseAge = pulse.delta() == 0 ? 9 : (frameTime - pulse.at()) / 1_000_000_000.0;
        Box chip = new Box(x, panel.y + 58, right - x, 34);
        boolean chipHover = chip.has(mouseX, mouseY);
        plate(chip, 8, chipHover ? 0x14FFFFFF : 0x0BFFFFFF, chipHover ? 0x14FFFFFF : 0x0BFFFFFF, alpha(score.color(), .28f));
        if (pulseAge < 1.6) {
            float fade = (float)(1 - pulseAge / 1.6);
            paint.fadingPanel(graphics, chip.x, chip.y, chip.w, chip.h, 8, score.color(), 0, Math.round(70 * fade * fade));
        }
        double opened = progress(settingsOpened.get(name), 420);
        text(score.level() + "/10", chip.x + 12, chip.y + 9, 14, score.color(), true);
        text(score.label(), chip.x + 58, chip.y + 4, 11, INK, true);
        if (pulseAge < 1.6) {
            String change = (pulse.delta() > 0 ? "▲ +" : "▼ ") + pulse.delta();
            text(change, chip.x + 58 + textWidth(score.label(), 11, true) + 8, chip.y + 5, 10,
                KothBlatancy.color(pulse.delta() > 0 ? 8 : 1), true);
        }
        drawBlatancyMeter(score, chip.x + 58, chip.y + 21, 7, 3, settings.preferences.motion ? 1 - Math.pow(1 - opened, 3) : 1);
        right((whyOpen ? "Hide why" : "Why?") + "  " + (whyOpen ? "⌃" : "⌄"), chip.right() - 12, chip.y + 11, 10, MUTED);
        tap(chip, () -> whyOpen = !whyOpen, null);

        int y = chip.bottom() + 8;
        int presets = presetsHeight(item);
        if (presets > 0) {
            drawPresets(item, new Box(x, y, right - x, 24));
            y += presets;
        }
        if (KothRuntimeModules.hasModuleKey(name)) {
            boolean listening = keyCapture != null && keyCapture.module.equals(name) && keyCapture.setting.isEmpty();
            String binding = listening ? "Press a key…" : "Bind  " + KothRuntimeModules.moduleKey(name);
            int bindWidth = Math.min(150, textWidth(binding, 10, false) + 22);
            Box bind = new Box(right - 62 - bindWidth - 8, panel.y + 18, bindWidth, 24);
            button(bind, fit(binding, bind.w - 12, 10, false), listening, () -> {
                edit = null;
                keyCapture = new KeyCapture(name, "", value -> KothRuntimeModules.setModuleKey(name, value.getAsInt()));
            });
            unbindButton(name, new Box(bind.x - 28, bind.y, 24, 24), bind, listening);
            if (listening) right("Esc cancels · Backspace removes", right, panel.y + 44, 9, MUTED);
        }
        if (whyOpen) {
            y += 4;
            for (var reason : score.reasons()) {
                var lines = wrap(reason.text(), chip.w - 40);
                if (reason.change() != 0) {
                    String change = (reason.change() > 0 ? "+" : "") + reason.change();
                    text(change, x + 2, y, 11, reason.change() > 0 ? KothBlatancy.color(8) : KothBlatancy.color(1), true);
                } else {
                    fill(x + 4, y + 6, 4, 4, score.color());
                }
                for (String line : lines) {
                    text(line, x + 30, y, 11, reason.change() == 0 ? INK : MUTED, false);
                    y += 15;
                }
                y += 6;
            }
            y += 2;
        }
        fill(x, y, right - x, 1, 0x14FFFFFF);
        // Settings rise into place and fade in when a module opens.
        double entrance = settings.preferences.motion ? progress(settingsOpened.get(name), 240) : 1;
        int rise = (int)Math.round(10 * Math.pow(1 - entrance, 3));
        Box settingsArea = new Box(x, y + 10, right - x, panel.bottom() - y - 18);
        drawSettings(item, new Box(settingsArea.x, settingsArea.y + rise, settingsArea.w, settingsArea.h - rise));
        if (entrance < 1) paint.fadingPanel(graphics, settingsArea.x - 2, settingsArea.y, settingsArea.w + 4, settingsArea.h, 0,
            PANEL_FILL, 0, Math.round(255 * (float)Math.pow(1 - entrance, 2)));
    }

    protected void pageButton(Box box, String label, boolean available, int direction) {
        if (available) button(box, label, false, () -> { page += direction; scroll = 0; catalogScrollPosition = 0; });
        else {
            panel(box, alpha(surface, .24f), alpha(accent, .15f));
            text(label, box.x + 13, box.y + 5, 16, alpha(MUTED, .50f), false);
        }
    }

    protected int rowHeight(List<KothCatalog.Entry> entries, int first, int end, int cell) {
        int height = 116;
        for (int i = first; i < end; i++) height = Math.max(height, cardHeight(entries.get(i), cell));
        return height;
    }

    protected int cardHeight(KothCatalog.Entry item, int cell) {
        if (!expanded.contains(item.name())) return 116;
        int content = optionsHeight(item, cell - 28);
        return 124 + Math.min(Math.max(26, content + 8), maxOptionsHeight());
    }

    protected int maxOptionsHeight() {
        return Math.min(420, Math.max(88, moduleViewportHeight - 134));
    }

    protected void drawModuleIcon(int icon, int x, int y, int size) {
        drawModuleIcon(icon, x, y, size, mix(accent, 0xFFFFFFFF, .12f));
    }

    protected void drawModuleIcon(int icon, int x, int y, int size, int tint) {
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, MODULE_ICONS, x, y,
            (icon % 4) * ICON_TILE, (icon / 4) * ICON_TILE, size, size,
            ICON_TILE, ICON_TILE, ICON_TILE * 4, ICON_TILE * 5, tint);
    }

    protected void drawCard(KothCatalog.Entry item, Box box) {
        String name = item.name();
        boolean active = enabled(name);
        boolean hover = box.has(mouseX, mouseY);
        if (hover && hitClip != null && hitClip.has(mouseX, mouseY)) frameHoveredModule = name;
        float glass = glassOpacity();
        int panel = mix(surface, settings.preferences.dashboardAccent, .23f);
        int top = active ? mix(surface, accent, .34f) : alpha(panel, glass);
        int bottom = active ? alpha(surface, .77f) : alpha(base, glass);
        paint.glass(graphics, box.x, box.y, box.w, box.h, 8, top, bottom,
            alpha(accent, active ? .66f : .31f), active ? 140 : 148, hover);
        Box badge = new Box(box.x + 11, box.y + 11, 25, 25);
        paint.glass(graphics, badge.x, badge.y, badge.w, badge.h, 6,
            alpha(accent, .24f), alpha(mix(base, accent, .20f), .62f), 0, 145, false);
        drawModuleIcon(moduleIcon(item), badge.x + 3, badge.y + 3, 19);
        boolean caution = KothRuntimeModules.blatant(name);
        String conflict = conflictNote(name);
        text(fit(KothCatalog.displayName(name), box.w - (caution ? 116 : 84) - (conflict != null ? 22 : 0), 13, true),
            box.x + 46, box.y + 16, 13, INK, true);
        if (conflict != null) {
            // Amber badge: this module shares its key with another, or fights a module that is also on.
            Box clash = new Box(box.right() - (caution ? 85 : 63), box.y + 13, 16, 16);
            boolean clashHover = clash.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(clash, 8, clashHover ? 0x66E8B04A : 0x33E8B04A, 0x28E8B04A, 0x99F2C36B);
            text("⇄", clash.x + 3, clash.y + 2, 11, 0xFFF5CD7A, true);
            if (clashHover) frameConflictNote = name + "\n" + conflict;
        }
        if (caution) {
            Box warning = new Box(box.right() - 63, box.y + 13, 16, 16);
            boolean warningHover = warning.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(warning, 8, warningHover ? 0x66ED5361 : 0x33ED5361, 0x28ED5361, 0x99FF7481);
            text("!", warning.x + 6, warning.y + 1, 12, 0xFFFF7E89, true);
            if (warningHover) frameHoveredWarning = name;
        }
        Box toggle = new Box(box.right() - 41, box.y + 13, 29, 16);
        boolean live = KothRuntimeModules.implemented(name);
        if (live) {
            switchControl(toggle, active, progress(switchChanged.get(name), 290), () -> {
                if (KothRuntimeModules.setEnabled(name, !active)) {
                    switchChanged.put(name, System.nanoTime());
                    KothUiSounds.toggle(name, !active);
                }
            });
        } else {
            plate(toggle, 7, alpha(base, .70f), alpha(base, .70f), alpha(line, .60f));
            text("—", toggle.x + 9, toggle.y + 1, 10, MUTED, false);
        }
        String summary = live
            ? String.join("  ·  ", item.settings().stream().limit(3).map(KothDashboard::label).toList())
            : "Runtime unavailable";
        text(fit(summary, box.w - 24, 11, false), box.x + 12, box.y + 50, 11, MUTED, false);
        if (!item.settings().isEmpty()) tap(box, null, () -> openCardOptions(item));
        int count = item.settings().size();
        String caption = (KothRuntimeModules.implemented(name) ? "●  " : "⚙  ") + count + (count == 1 ? " setting " : " settings ") + (expanded.contains(name) ? "⌃" : "⌄");
        Box config = new Box(box.x + 11, box.y + 80, textWidth(caption, 10, false) + 16, 24);
        boolean open = expanded.contains(name);
        plate(config, 7, alpha(open ? accent : surface, open ? .20f : .62f), alpha(surface, .40f), line);
        text(caption, config.x + 8, config.y + 5, 10, count == 0 ? alpha(MUTED, .55f) : INK, false);
        if (count != 0) tap(config, () -> openCardOptions(item), null);
        Box star = new Box(box.right() - 37, box.y + 79, 26, 25);
        paint.glass(graphics, star.x, star.y, star.w, star.h, 6, 0x2DEDB1D1, 0x8C2C1833, 0x2EF6B8D6, 145, false);
        boolean starred = favorite(name);
        text(starred ? "★" : "☆", star.x + 5, star.y + 2, 16, starred ? accent : MUTED, false);
        tap(star, () -> { var state = state(name); state.favorite = !state.favorite; }, null);
        // Keybind chip beside the star: click to bind, right-click to unbind.
        int room = star.x - 6 - (config.right() + 8);
        if (KothRuntimeModules.hasModuleKey(name) && room >= 34) {
            boolean listening = keyCapture != null && keyCapture.module.equals(name) && keyCapture.setting.isEmpty();
            int code = KothRuntimeModules.moduleKeyCode(name);
            String label = listening ? "Press a key" : code >= 0 ? KothRuntimeModules.moduleKey(name) : "Bind";
            Box chipBox = new Box(0, box.y + 79, Math.min(room, textWidth("⌨ " + label, 10, false) + 14), 25);
            chipBox = new Box(star.x - 6 - chipBox.w, chipBox.y, chipBox.w, chipBox.h);
            boolean bound = code >= 0 || listening;
            plate(chipBox, 6, alpha(bound ? accent : surface, bound ? .20f : .62f), alpha(surface, .40f), bound ? alpha(accent, .55f) : line);
            text(fit("⌨ " + label, chipBox.w - 12, 10, false), chipBox.x + 7, chipBox.y + 7, 10, bound ? INK : MUTED, false);
            tap(chipBox, () -> { edit = null; keyCapture = new KeyCapture(name, "", value -> KothRuntimeModules.setModuleKey(name, value.getAsInt())); },
                () -> { if (code >= 0) { KothRuntimeModules.setModuleKey(name, -1); settings.save(); } });
        }
        if (expanded.contains(name)) {
            Box options = new Box(box.x + 11, box.y + 116, box.w - 22, box.h - 124);
            double reveal = progress(settingsOpened.get(name), 155);
            Box outer = hitClip;
            clip(options);
            drawSettings(item, new Box(options.x, options.y - (int)Math.round(4 * (1 - reveal)), options.w, options.h));
            if (reveal < 1) fill(options.x, options.y, options.w, options.h, alpha(base, (float)((1 - reveal) * .42)));
            unclip();
            hitClip = outer;
        }
    }

    protected void drawModuleTooltip() {
        if (!java.util.Objects.equals(hoveredModule, frameHoveredModule)) {
            hoveredModule = frameHoveredModule;
            moduleHoverStarted = frameTime;
        }
        String note = frameConflictNote;
        boolean caution = frameHoveredWarning != null || note != null;
        String target = note != null ? note.substring(0, note.indexOf('\n')) : caution ? frameHoveredWarning : hoveredModule;
        if (hudFullscreen || target == null || detailModule != null || popup != null || quickSwitch || colorPicker != null
            || !caution && frameTime - moduleHoverStarted < 2_000_000_000L) return;
        String description = note != null ? note.substring(note.indexOf('\n') + 1)
            : caution ? "Blatant module. Use with caution."
            : MODULE_DESCRIPTIONS.getOrDefault(target, "Configure " + target + ".");
        int width = Math.min(310, screenWidth - 30);
        var lines = wrap(description, width - 24);
        int height = 41 + lines.size() * 15;
        int x = Math.clamp(mouseX + 16, 8, screenWidth - width - 8);
        int y = Math.clamp(mouseY + 18, 8, screenHeight - height - 8);
        graphics.createNewRootLayer();
        panel(new Box(x, y, width, height), mix(base, 0xFF000000, .18f), line);
        text(fit(target, width - 24, 12, true), x + 12, y + 10, 12, caution ? 0xFFFF7E89 : INK, true);
        int row = y + 30;
        for (String value : lines) {
            text(value, x + 12, row, 11, MUTED, false);
            row += 15;
        }
    }

    // ---- conflict badges -------------------------------------------------------------------------------

    /** Modules that fight each other when both are on, with why. */
    protected static final String[][] CONFLICTS = {
        {"Safe Walk", "Parkour", "Safe Walk stops you at block edges, so Parkour never gets to jump."},
        {"High Jump", "Long Jump", "Both change your jump; together the jump height and distance are unpredictable."},
        {"Aim Assist", "Silent Aim", "Both aim for you; they pull against each other."},
        {"Kill Aura", "Trigger Bot", "Both attack for you, so hits double up and break your timing."},
        {"Auto Totem", "Auto Inventory Totem", "Both move totems; they can swap the same slot twice."},
        {"Anchor Macro", "Anchor Macro V2", "Two versions of the same macro fire on the same anchor."},
        {"Auto Hit Crystal", "Auto Hit Crystal V2", "Two versions of the same module run on the same crystal."},
        {"Auto Crystal", "Auto Hit Crystal", "Both place and break crystals; they race each other."},
    };
    private final Map<Integer, List<String>> keyOwners = new HashMap<>();
    private long keyOwnersAt;

    /** Why a module's card shows the conflict badge, or null. */
    protected String conflictNote(String name) {
        if (enabled(name)) {
            for (String[] pair : CONFLICTS) {
                String other = pair[0].equals(name) ? pair[1] : pair[1].equals(name) ? pair[0] : null;
                if (other != null && enabled(other)) return KothCatalog.displayName(other) + " is also on. " + pair[2];
            }
        }
        if (!KothRuntimeModules.hasModuleKey(name)) return null;
        int code = KothRuntimeModules.moduleKeyCode(name);
        if (code < 0) return null;
        if (frameTime - keyOwnersAt > 750_000_000L) {
            keyOwnersAt = frameTime;
            keyOwners.clear();
            for (var entry : catalog.modules()) {
                if (!KothRuntimeModules.hasModuleKey(entry.name())) continue;
                int key = KothRuntimeModules.moduleKeyCode(entry.name());
                if (key >= 0) keyOwners.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entry.name());
            }
        }
        var owners = keyOwners.getOrDefault(code, List.of());
        if (owners.size() < 2) return null;
        var others = owners.stream().filter(other -> !other.equals(name)).map(KothCatalog::displayName).toList();
        if (others.isEmpty()) return null;
        return "Shares its key (" + KothRuntimeModules.moduleKey(name) + ") with " + String.join(", ", others.subList(0, Math.min(3, others.size())))
            + (others.size() > 3 ? " and " + (others.size() - 3) + " more" : "") + ". One press toggles all of them.";
    }

    protected void openCardOptions(KothCatalog.Entry item) {
        // Modules open in the settings panel beside the list instead of a separate page.
        if (!item.name().equals(selectedModule)) selectModule(item);
    }

    protected void closeModuleDetail() {
        detailModule = null;
        popup = null;
        keyCapture = null;
        edit = null;
    }

    protected void drawModuleDetail(Box area) {
        var item = detailModule;
        typography.heading(graphics, item.name(), area.x, area.y, 23, INK);
        button(new Box(area.x, area.y + 32, 75, 26), "‹  Back", false, this::closeModuleDetail);
        Box viewport = new Box(area.x, area.y + 67, area.w, area.h - 67);
        if (viewport.h < 20) return;
        int width = viewport.w - 12;
        int total = 64;
        detailLayout = true;
        try {
            total += visualPreviewHeight(item.name());
            for (var option : item.settings()) if (showsSetting(item.name(), option)) total += optionHeight(option, width - 40);
            int max = Math.max(0, total - viewport.h);
            detailScroll = Math.clamp(detailScroll, 0, max);
            double seconds = Math.clamp((frameTime - scrollFrame) / 1_000_000_000.0, 0, .05);
            scrollFrame = frameTime;
            double blend = settings.preferences.motion ? -Math.expm1(-19 * seconds) : 1;
            detailScrollPosition += (detailScroll - detailScrollPosition) * blend;
            if (Math.abs(detailScroll - detailScrollPosition) < .25) detailScrollPosition = detailScroll;
            detailScrollPosition = Math.clamp(detailScrollPosition, 0, max);
            scrollers.add(new Scroll(viewport, delta -> detailScroll = Math.clamp(detailScroll + delta, 0, max)));
            Box outer = hitClip;
            clip(viewport);
            double entrance = settings.preferences.motion
                ? Math.clamp((frameTime - detailOpened) / 180_000_000.0, 0, 1) : 1;
            int shift = (int)Math.round(6 * Math.pow(1 - entrance, 3));
            int y = viewport.y + shift - (int)Math.round(detailScrollPosition);
            panel(new Box(viewport.x, y, width, total), mix(base, surface, .12f), line);
            text(item.name(), viewport.x + 22, y + 14, 15, INK, true);
            boolean active = enabled(item.name());
            switchControl(new Box(viewport.x + width - 53, y + 13, 32, 19), active,
                progress(switchChanged.get(item.name()), 290), () -> {
                    if (KothRuntimeModules.setEnabled(item.name(), !active)) {
                        switchChanged.put(item.name(), System.nanoTime());
                        KothUiSounds.toggle(item.name(), !active);
                    }
                });
            text("Configure " + item.name() + ".", viewport.x + 22, y + 37, 11, MUTED, false);
            if (KothRuntimeModules.hasModuleKey(item.name())) {
                boolean listening = keyCapture != null && keyCapture.module.equals(item.name()) && keyCapture.setting.isEmpty();
                String binding = listening ? "Press a key…" : "Bind · " + KothRuntimeModules.moduleKey(item.name());
                Box bind = new Box(viewport.x + width - 238, y + 11, 171, 28);
                if (KothPvpCombat.owns(item.name())) button(new Box(bind.x - 84,bind.y,76,28),
                    KothPvpCombat.hold(item.name()) ? "Hold" : "Toggle",false,
                    () -> KothPvpCombat.hold(item.name(),!KothPvpCombat.hold(item.name())));
                else if (KothPvpCrystalEvents.owns(item.name())) button(new Box(bind.x - 84, bind.y, 76, 28),
                    KothPvpCrystalEvents.hold() ? "Hold" : "Toggle", false,
                    () -> KothPvpCrystalEvents.hold(!KothPvpCrystalEvents.hold()));
                button(bind, fit(binding, bind.w - 14, 11, false), listening, () -> {
                    edit = null;
                    keyCapture = new KeyCapture(item.name(), "", value ->
                        KothRuntimeModules.setModuleKey(item.name(), value.getAsInt()));
                });
                boolean holdButton = KothPvpCombat.owns(item.name()) || KothPvpCrystalEvents.owns(item.name());
                unbindButton(item.name(), new Box(bind.x - (holdButton ? 84 : 0) - 34, bind.y, 28, 28), bind, listening);
                if (listening) text("Esc cancels · Backspace removes the key", bind.x, bind.bottom() + 3, 10, MUTED, false);
            }
            y += 64;
            int preview = visualPreviewHeight(item.name());
            if (preview > 0) drawVisualPreview(item, new Box(viewport.x + 20, y, Math.min(520, width - 40), preview));
            y += preview;
            for (var option : item.settings()) {
                if (!showsSetting(item.name(), option)) continue;
                int height = optionHeight(option, width - 40);
                if (y + height > viewport.y && y < viewport.bottom()) {
                    setting(item, option, new Box(viewport.x + 20, y, width - 40, height));
                }
                y += height;
            }
            unclip();
            hitClip = outer;
            scrollBar(viewport, (int)Math.round(detailScrollPosition), max, total);
        } finally {
            detailLayout = false;
        }
    }

    protected void toggleOptions(KothCatalog.Entry item) {
        if (expanded.add(item.name())) {
            settingsOpened.put(item.name(), System.nanoTime());
            if (visualStyleKey(item.name()) != null) revealVisualPreview = item.name();
        } else {
            expanded.remove(item.name());
            settingsOpened.remove(item.name());
        }
        optionScroll.remove(item.name());
        edit = null;
    }

    protected int optionsHeight(KothCatalog.Entry item, int width) {
        int height = visualPreviewHeight(item.name());
        for (var option : item.settings()) if (showsSetting(item.name(), option)) height += optionHeight(option, width);
        return height;
    }

    protected int optionHeight(List<JsonElement> option, int width) {
        String kind = option.get(1).getAsString();
        if (kind.equals("waypoints"))
            return 31 + descriptionLines(option, width).size() * 15 + Math.max(1, dev.koth.module.KothWaypoints.here().size()) * 30 + 8;
        if (kind.equals("multi")) {
            int available = detailLayout && width >= 530 ? (int)(width*.37)-7 : width-14;
            int columns = Math.max(1,Math.min(3,available/125));
            int controls = (option.get(4).getAsJsonArray().size()+columns-1)/columns*25;
            int copyWidth = detailLayout && width >= 530 ? (int)(width*.60)-28 : width;
            int textHeight = 27+descriptionLines(option,copyWidth).size()*15;
            return detailLayout && width >= 530 ? Math.max(controls+18,textHeight) : textHeight+controls+12;
        }
        if (detailLayout && width >= 530) {
            int copyWidth = (int)(width * .60) - 28;
            int textHeight = 27 + descriptionLines(option, copyWidth).size() * 15;
            return Math.max(kind.equals("range") ? 80 : kind.equals("key") ? 63 : 51, textHeight);
        }
        int controls = switch (kind) {
            case "check" -> 0;
            case "key" -> 56;
            case "range" -> 67;
            default -> 39;
        };
        return 31 + descriptionLines(option, width).size() * 15 + controls;
    }

    protected List<String> descriptionLines(List<JsonElement> option, int width) {
        String description = option.get(3).getAsString();
        int usable = width - 16;
        return settingLines.computeIfAbsent(new SettingMeasure(description, usable),
            key -> wrap(key.description(), Math.max(20, key.width())));
    }

    protected List<String> wrap(String value, int width) {
        if (value.isBlank()) return List.of();
        List<String> lines = new ArrayList<>();
        String remaining = value.strip();
        while (!remaining.isEmpty()) {
            int end = 0;
            int lastSpace = -1;
            while (end < remaining.length()) {
                int next = remaining.offsetByCodePoints(end, 1);
                if (end > 0 && textWidth(remaining.substring(0, next), 11, false) > width) break;
                if (remaining.charAt(end) == ' ') lastSpace = end;
                end = next;
            }
            if (end < remaining.length() && lastSpace > 0) end = lastSpace;
            lines.add(remaining.substring(0, end).stripTrailing());
            remaining = remaining.substring(end).stripLeading();
        }
        return List.copyOf(lines);
    }

    protected void drawSettings(KothCatalog.Entry item, Box inner) {
        if (item.settings().isEmpty()) {
            text("No settings", inner.x + 2, inner.y + 4, 11, MUTED, false);
            return;
        }
        String name = item.name();
        int width = inner.w - 9;
        int total = optionsHeight(item, width) + 8;
        int max = Math.max(0, total - inner.h);
        int offset = Math.clamp(optionScroll.getOrDefault(name, 0), 0, max);
        if (max > 0) scrollers.add(new Scroll(intersection(inner, hitClip),
            delta -> optionScroll.put(name, Math.clamp(optionScroll.getOrDefault(name, offset) + delta, 0, max)),
            delta -> delta > 0 ? optionScroll.getOrDefault(name, offset) < max : optionScroll.getOrDefault(name, offset) > 0));
        Box outer = hitClip;
        clip(inner);
        int row = inner.y - offset;
        int previewHeight = visualPreviewHeight(name);
        if (previewHeight > 0 && row + previewHeight > inner.y && row < inner.bottom()) {
            drawVisualPreview(item, new Box(inner.x, row, width, previewHeight));
        }
        row += previewHeight;
        Long openedAt = settingsOpened.get(name);
        int index = 0;
        for (var option : item.settings()) {
            if (!showsSetting(item.name(), option)) continue;
            int height = optionHeight(option, width);
            if (row + height > inner.y && row < inner.bottom()) {
                // Rows arrive one after another: each rises a few pixels and fades in, 28 ms apart.
                double t = openedAt == null || !settings.preferences.motion ? 1
                    : Math.clamp(((frameTime - openedAt) / 1_000_000.0 - Math.min(index, 6) * 28) / 260, 0, 1);
                float eased = (float)(1 - Math.pow(1 - t, 3));
                var pose = graphics.getMatrices();
                pose.pushMatrix();
                pose.translate(0, 9 * (1 - eased));
                setting(item, option, new Box(inner.x, row, width, height));
                pose.popMatrix();
                if (eased < 1) paint.fadingPanel(graphics, inner.x - 2, row, width + 4, height, 0, PANEL_FILL, 0, Math.round(255 * (1 - eased)));
            }
            row += height;
            index++;
        }
        unclip();
        hitClip = outer;
        scrollBar(inner, offset, max, total);
    }

    protected void setting(KothCatalog.Entry item, List<JsonElement> option, Box row) {
        String name = item.name(), key = label(option), kind = option.get(1).getAsString();
        var existing = settings.preferences.modules.get(name);
        JsonElement fallback = option.get(2);
        JsonElement saved = existing == null ? fallback : existing.options.getOrDefault(key, fallback);
        JsonElement value = validOptionValue(kind, KothRuntimeModules.settingValue(name, key, saved), fallback);
        boolean editable = !kind.equals("readonly") && KothRuntimeModules.settingEditable(name, key);
        boolean changed = editable && !(kind.equals("color")
            ? fallback.getAsString().equalsIgnoreCase(value.getAsString()) : fallback.equals(value));
        int padding = 7;
        fill(row.x + padding, row.y, row.w - padding * 2, 1, alpha(accent, .22f));
        if (changed) plate(new Box(row.x + 2, row.y + 2, row.w - 4, row.h - 4), 5,
            alpha(accent, .07f), alpha(accent, .07f), 0);
        if (editable && unsavedInConfig(name, key, fallback, value)) {
            // Changed since the loaded config was saved (only meaningful with autosave off).
            paint.fadingPanel(graphics, row.x, row.y + 10, 4, 4, 2, 0xFFE8C55A, 0, 255);
        }
        boolean wide = detailLayout && row.w >= 530 && !kind.equals("waypoints");
        int copyWidth = wide ? (int)(row.w * .60) - 28 : row.w;
        int reserve = wide ? row.w - copyWidth : kind.equals("check") ? 42 : 0;
        text(fit(key, row.w - reserve - (changed ? 46 : 0) - padding * 2, 12, true),
            row.x + padding, row.y + 7, 12, INK, true);
        if (!editable) {
            text(fit("Unavailable in this runtime", row.w - padding * 2, 11, false),
                row.x + padding, row.y + 23, 11, MUTED, false);
            return;
        }
        if (changed) {
            Box reset = new Box(row.right() - reserve - 46, row.y + 4, 41, 17);
            text("Reset", reset.x + 5, reset.y + 3, 10, reset.has(mouseX, mouseY) ? INK : MUTED, false);
            tap(reset, () -> saveOption(name, key, fallback, fallback), null);
        }
        int y = row.y + 24;
        for (String line : descriptionLines(option, copyWidth)) {
            text(line, row.x + padding, y, 11, MUTED, false);
            y += 15;
        }
        Box input = wide
            ? new Box(row.x + (int)(row.w * .63), row.y + 8, (int)(row.w * .37) - padding, 30)
            : new Box(row.x + padding, y + 3, row.w - padding * 2, 36);
        Consumer<JsonElement> save = next -> saveOption(name, key, fallback, next);
        switch (kind) {
            case "multi" -> {
                var choices = option.get(4).getAsJsonArray();
                int columns=Math.max(1,Math.min(3,input.w/125)),cell=(input.w-(columns-1)*6)/columns;
                for(int i=0;i<choices.size();i++) {
                    String label=choices.get(i).getAsString();boolean chosen=value.getAsJsonArray().contains(new JsonPrimitive(label));
                    Box chip=new Box(input.x+(i%columns)*(cell+6),input.y+(i/columns)*25,cell,21);
                    plate(chip,6,alpha(chosen?accent:base,chosen?.25f:.7f),alpha(surface,.4f),chosen?alpha(accent,.7f):line);
                    plate(new Box(chip.x+6,chip.y+7,7,7),3,chosen?accent:MUTED,chosen?accent:MUTED,0);
                    text(fit(label,cell-24,10,false),chip.x+18,chip.y+5,10,chosen?INK:MUTED,false);
                    tap(chip,()->{var next=value.getAsJsonArray().deepCopy();if(chosen)next.remove(new JsonPrimitive(label));else next.add(label);save.accept(next);},null);
                }
            }
            case "check" -> {
                boolean checked = value.getAsBoolean();
                Box check = new Box(row.right() - 43, row.y + 6, 36, 20);
                // The knob glides across and the track crossfades instead of snapping.
                float on = (float)glide("check/" + name + "/" + key, checked ? 1 : 0, 24);
                int off = mix(base, 0xFF000000, .23f);
                plate(check, 10, off, off, alpha(accent, .37f * (1 - on)));
                if (on > .01f) paint.fadingPanel(graphics, check.x, check.y, check.w, check.h, 10, accent, 0, Math.round(255 * on));
                int knob = check.x + 4 + Math.round((check.w - 20) * on);
                plate(new Box(knob, check.y + 4, 12, 12), 6, MUTED, MUTED, 0);
                if (on > .01f) paint.fadingPanel(graphics, knob, check.y + 4, 12, 12, 6, base, 0, Math.round(255 * on));
                tap(check, () -> save.accept(new JsonPrimitive(!checked)), null);
            }
            case "select" -> {
                boolean open = popup != null && popup.anchor.equals(input);
                settingControl(input, open);
                text(fit(value.getAsString(), input.w - 27, 12, false), input.x + 9, input.y + 9, 12, INK, false);
                right(open ? "⌃" : "⌄", input.right() - 8, input.y + 7, 13, INK);
                tap(input, () -> showPopup(input, value.getAsString(),
                    option.get(4).getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList(),
                    chosen -> save.accept(new JsonPrimitive(chosen))), null);
            }
            case "number" -> {
                sliderRisk = riskZones(name, key, option.get(4).getAsDouble(), option.get(5).getAsDouble(), null);
                numberSlider(name + "/" + key, input, value.getAsDouble(), option.get(4).getAsDouble(), option.get(5).getAsDouble(),
                    dev.koth.module.KothLatencyLimits.typedMax(name, key, option.get(5).getAsDouble()), option.get(6).getAsDouble(),
                    defaultNumber(option.get(2), -1), next -> save.accept(new JsonPrimitive(next)));
            }
            case "range" -> {
                double low = value.getAsJsonArray().get(0).getAsDouble(), high = value.getAsJsonArray().get(1).getAsDouble();
                Double lowReset = defaultNumber(option.get(2), 0), highReset = defaultNumber(option.get(2), 1);
                text("Minimum", input.x, input.y + 7, 10, MUTED, false);
                text("Maximum", input.x, input.y + 39, 10, MUTED, false);
                double typedMax = dev.koth.module.KothLatencyLimits.typedMax(name, key, option.get(5).getAsDouble());
                // Ratings compare a range's lower end for "<" and its upper end for ">".
                sliderRisk = riskZones(name, key, option.get(4).getAsDouble(), option.get(5).getAsDouble(), "<");
                numberSlider(name + "/" + key + "/minimum", new Box(input.x + 49, input.y, input.w - 49, input.h),
                    low, option.get(4).getAsDouble(), option.get(5).getAsDouble(), typedMax, option.get(6).getAsDouble(), lowReset,
                    next -> save.accept(pair(next, Math.max(next, high))));
                sliderRisk = riskZones(name, key, option.get(4).getAsDouble(), option.get(5).getAsDouble(), ">");
                numberSlider(name + "/" + key + "/maximum", new Box(input.x + 49, input.y + 32, input.w - 49, input.h),
                    high, option.get(4).getAsDouble(), option.get(5).getAsDouble(), typedMax, option.get(6).getAsDouble(), highReset,
                    next -> save.accept(pair(Math.min(low, next), next)));
            }
            case "key" -> {
                boolean listening = keyCapture != null && keyCapture.module.equals(name) && keyCapture.setting.equals(key);
                String binding = listening ? "Press a key…" : keyLabel(value);
                settingControl(input, listening);
                String badge = listening ? "Esc" : "Edit";
                Box shortcut = new Box(input.right() - 35, input.y + 7, 28, 18);
                plate(shortcut, 4, 0, 0, line);
                text(badge, shortcut.x + 5, shortcut.y + 3, 10, listening ? accent : MUTED, false);
                text(fit(binding, input.w - 52, 12, false), input.x + 9, input.y + 9, 12, INK, false);
                if (listening) text("Esc cancels · Backspace clears", input.x, input.bottom() + 4, 10, MUTED, false);
                tap(input, () -> { edit = null; keyCapture = new KeyCapture(name, key, save); }, null);
            }
            case "items" -> itemListField(input, value.getAsString(), name, key, fallback);
            case "blocks" -> blockListField(input, value.getAsString(), name, key, fallback);
            case "waypoints" -> waypointList(new Box(input.x, input.y, input.w, row.bottom() - input.y));
            case "action" -> button(input, option.get(4).getAsString(), false, () -> KothRuntimeModules.invokeSetting(name, key));
            case "station" -> stationField(input, name, key, value.getAsString(), save);
            case "color" -> colorField(input, key, color(value.getAsString(), color(fallback.getAsString(), 0xFFFFFFFF)), save,
                KothPvpCrystalEvents.owns(name));
            case "text" -> field(name + "/" + key, input, value.isJsonNull() ? "" : value.getAsString(), "Value",
                text -> save.accept(new JsonPrimitive(text)), () -> {}, true);
            default -> text("Preview only", input.x, input.y + 2, 11, MUTED, false);
        }
    }

    protected void settingControl(Box input, boolean active) {
        int background = mix(base, active ? accent : 0xFF000000, active ? .06f : .14f);
        int border = active || input.has(mouseX, mouseY) ? alpha(accent, .65f) : line;
        plate(input, 7, background, background, border);
    }

    protected void colorField(Box input, String label, int rgb, Consumer<JsonElement> save) {
        colorField(input, label, rgb, save, false);
    }

    protected void colorField(Box input, String label, int rgb, Consumer<JsonElement> save, boolean transparency) {
        settingControl(input, false);
        fill(input.x + 8, input.y + 7, 18, 18, rgb);
        text(transparency ? String.format(Locale.ROOT, "#%08X", rgb) : hexColor(rgb), input.x + 33, input.y + 9, 12, INK, false);
        right("⌄", input.right() - 8, input.y + 7, 13, MUTED);
        tap(input, () -> {
            popup = null;
            edit = null;
            colorPicker = new ColorPicker(input, label, rgb, save, transparency);
        }, null);
    }

    protected void drawColorPicker(ColorPicker picker) {
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        int width = 220;
        int height = picker.transparency ? 200 : 170;
        int x = Math.clamp(picker.anchor.x, 5, screenWidth - width - 5);
        int y = Math.clamp(picker.anchor.bottom() + 4, 5, screenHeight - height - 5);
        plate(new Box(x, y, width, height), 10, mix(base, surface, .40f), base, line);
        text(fit(picker.label, width - 42, 12, true), x + 12, y + 9, 12, INK, true);
        Box close = new Box(x + width - 25, y + 5, 18, 19);
        text("×", close.x + 5, close.y + 1, 14, close.has(mouseX, mouseY) ? INK : MUTED, false);
        tap(close, this::closeColorPicker, null);
        Box plane = new Box(x + 12, y + 28, width - 24, 86);
        Box hues = new Box(plane.x, plane.bottom() + 8, plane.w, 11);
        fill(plane.x, plane.y, plane.w, plane.h, Color.HSBtoRGB(picker.hue, 1, 1));
        drawColorTexture(COLOR_PLANE, plane, COLOR_TEXTURE_SIZE);
        drawColorTexture(COLOR_HUES, hues, 1);
        int markerX = plane.x + Math.round(picker.saturation * (plane.w - 1));
        int markerY = plane.y + Math.round((1 - picker.brightness) * (plane.h - 1));
        plate(new Box(markerX - 5, markerY - 5, 11, 11), 5, 0, 0, 0xFF151219);
        plate(new Box(markerX - 4, markerY - 4, 9, 9), 4, 0, 0, 0xFFFFFFFF);
        int hueX = hues.x + Math.round(picker.hue * (hues.w - 1));
        plate(new Box(hueX - 3, hues.y - 2, 7, hues.h + 4), 3, 0, 0, 0xFFFFFFFF);
        tap(plane, () -> beginColorDrag(plane, false), null);
        tap(hues, () -> beginColorDrag(hues, true), null);

        if (picker.transparency) {
            Box opacity = new Box(plane.x, y + 139, plane.w, 11);
            int opaque = picker.rgb() | 0xFF000000;
            for (int i = 0; i < opacity.w; i++) {
                fill(opacity.x + i, opacity.y, 1, opacity.h, i / 6 % 2 == 0 ? 0xFF606068 : 0xFF303038);
                fill(opacity.x + i, opacity.y, 1, opacity.h, alpha(opaque, (float)i / (opacity.w - 1)));
            }
            int opacityX = opacity.x + Math.round(picker.opacity * (opacity.w - 1));
            plate(new Box(opacityX - 3, opacity.y - 2, 7, opacity.h + 4), 3, 0, 0, 0xFFFFFFFF);
            tap(opacity, () -> {
                colorDrag = new ColorDrag(opacity, 2);
                colorDrag.set(picker, mouseX, mouseY);
            }, null);
        }

        int rgb = picker.rgb();
        int footer = picker.transparency ? 168 : 138;
        fill(plane.x, y + footer + 4, 23, 16, rgb);
        String hex = picker.transparency ? String.format(Locale.ROOT, "#%08X", rgb) : hexColor(rgb);
        field("color-picker/" + picker.label, new Box(plane.x + 32, y + footer, plane.w - 32, 23), hex, picker.transparency ? "#AARRGGBB" : "#RRGGBB", text -> {
            if (text.matches(picker.transparency ? "#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?" : "#[0-9a-fA-F]{6}")) {
                picker.setRgb(color(text, rgb));
                picker.commit();
            }
        }, () -> edit = null, true);
    }

    protected void drawColorTexture(Identifier texture, Box box, int height) {
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, texture, box.x, box.y, 0, 0, box.w, box.h,
            COLOR_TEXTURE_SIZE, height, COLOR_TEXTURE_SIZE, height, 0xFFFFFFFF);
    }

    protected void beginColorDrag(Box area, boolean hue) {
        colorDrag = new ColorDrag(area, hue ? 1 : 0);
        colorDrag.set(colorPicker, mouseX, mouseY);
    }

    protected void closeColorPicker() {
        if (colorDrag != null) colorPicker.commit();
        colorDrag = null;
        colorPicker = null;
        edit = null;
    }

    /**
     * "items" setting: the chosen items as icons plus a count; a click opens {@link KothItemPickerScreen}
     * (every item and block with a search). The value stays comma-separated item IDs.
     */
    protected void itemListField(Box input, String value, String module, String key, JsonElement fallback) {
        var ids = new ArrayList<net.minecraft.item.ItemStack>();
        for (String token : value.split(",")) {
            var id = net.minecraft.util.Identifier.tryParse(token.trim());
            if (token.isBlank() || id == null || !net.minecraft.registry.Registries.ITEM.containsId(id)) continue;
            ids.add(net.minecraft.registry.Registries.ITEM.get(id).getDefaultStack());
        }
        boolean over = input.has(mouseX, mouseY);
        plate(input, 5, alpha(base, over ? .9f : .74f), alpha(base, .90f), over ? alpha(accent, .6f) : line);
        String badge = "Choose";
        int badgeWidth = textWidth(badge, 10, true) + 12;
        Box edit = new Box(input.right() - badgeWidth - 5, input.y + (input.h - 16) / 2, badgeWidth, 16);
        plate(edit, 4, alpha(accent, .22f), alpha(accent, .22f), alpha(accent, .6f));
        text(badge, edit.x + 6, edit.y + 3, 10, INK, true);
        int iconY = input.y + (input.h - 16) / 2, x = input.x + 6;
        if (ids.isEmpty()) {
            text(fit("Any item · click to choose", edit.x - input.x - 12, 11, false), input.x + 7, input.y + (input.h - 11) / 2, 11, MUTED, false);
        } else {
            String count = ids.size() == 1 ? "1 item" : ids.size() + " items";
            int countWidth = textWidth(count, 10, false);
            int room = edit.x - x - countWidth - 12;
            int fits = Math.max(0, room / 18);
            for (int i = 0; i < Math.min(fits, ids.size()); i++, x += 18) graphics.drawItem(ids.get(i), x, iconY);
            if (ids.size() > fits && fits > 0) { text("…", x, input.y + (input.h - 10) / 2, 10, MUTED, false); x += 10; }
            text(count, x + 4, input.y + (input.h - 10) / 2, 10, MUTED, false);
        }
        String title = key + " · " + KothCatalog.displayName(module);
        tap(input, () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new KothItemPickerScreen(this, title, value, accent,
            next -> saveOption(module, key, fallback, new JsonPrimitive(next)))), null);
    }

    /**
     * "blocks" setting (Block Scanner › Target Blocks): the chosen blocks as icons, each over the colour its box is
     * drawn in; a click opens {@link KothBlockPickerScreen}. The value stays comma-separated block IDs.
     */
    protected void blockListField(Box input, String value, String module, String key, JsonElement fallback) {
        var blocks = new ArrayList<net.minecraft.block.Block>();
        for (String token : value.split(",")) {
            var id = net.minecraft.util.Identifier.tryParse(token.trim());
            if (token.isBlank() || id == null || !net.minecraft.registry.Registries.BLOCK.containsId(id)) continue;
            blocks.add(net.minecraft.registry.Registries.BLOCK.get(id));
        }
        boolean over = input.has(mouseX, mouseY);
        if (over) glow(input, 5, accent, .18f);
        plate(input, 5, alpha(base, over ? .9f : .74f), alpha(base, .90f), over ? alpha(accent, .6f) : line);
        String badge = "Choose";
        int badgeWidth = textWidth(badge, 10, true) + 12;
        Box edit = new Box(input.right() - badgeWidth - 5, input.y + (input.h - 16) / 2, badgeWidth, 16);
        plate(edit, 4, alpha(accent, over ? .4f : .22f), alpha(accent, over ? .4f : .22f), alpha(accent, .6f));
        text(badge, edit.x + 6, edit.y + 3, 10, INK, true);
        int iconY = input.y + (input.h - 16) / 2 - 1, x = input.x + 6;
        if (blocks.isEmpty()) {
            text(fit("No blocks · click to choose", edit.x - input.x - 12, 11, false), input.x + 7, input.y + (input.h - 11) / 2, 11, MUTED, false);
        } else {
            String count = blocks.size() == 1 ? "1 block" : blocks.size() + " blocks";
            int countWidth = textWidth(count, 10, false);
            int room = edit.x - x - countWidth - 12;
            int fits = Math.max(0, room / 18);
            for (int i = 0; i < Math.min(fits, blocks.size()); i++, x += 18) {
                var block = blocks.get(i);
                graphics.drawItem(block.asItem().getDefaultStack(), x, iconY);
                fill(x + 3, iconY + 17, 10, 1, dev.koth.donut.setting.BlockListSetting.colorOf(block) | 0xFF000000);
            }
            if (blocks.size() > fits && fits > 0) { text("…", x, input.y + (input.h - 10) / 2, 10, MUTED, false); x += 10; }
            text(count, x + 4, input.y + (input.h - 10) / 2, 10, MUTED, false);
        }
        String subtitle = KothCatalog.displayName(module) + " · pick the blocks to highlight";
        tap(input, () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new KothBlockPickerScreen(this, key, subtitle, value, accent,
            paint, typography, dev.koth.donut.setting.BlockListSetting::colorOf,
            next -> saveOption(module, key, fallback, new JsonPrimitive(next)))), null);
    }

    /** Waypoints › Saved: this server's waypoints with Share (clipboard) and delete. */
    protected void waypointList(Box area) {
        var list = dev.koth.module.KothWaypoints.here();
        if (list.isEmpty()) {
            text("No waypoints on this server yet", area.x + 2, area.y + 8, 11, MUTED, false);
            return;
        }
        String dimension = dev.koth.module.KothWaypoints.dimension();
        int y = area.y;
        for (var point : list) {
            Box row = new Box(area.x, y, area.w, 26);
            boolean here = point.dimension().equals(dimension);
            plate(row, 6, alpha(base, row.has(mouseX, mouseY) ? .92f : .74f), alpha(base, .88f), line);
            fill(row.x + 7, row.y + 8, 3, 10, here ? point.color() : alpha(point.color(), .45f));
            Box remove = new Box(row.right() - 25, row.y + 3, 20, 20);
            Box share = new Box(remove.x - 60, row.y + 3, 55, 20);
            Box picture = new Box(share.x - 25, row.y + 3, 20, 20);
            String where = (dev.koth.module.KothStreamer.hideWaypoints() ? "Hidden" : point.x() + " " + point.y() + " " + point.z())
                + " · " + dev.koth.module.KothWaypoints.dimensionLabel(point.dimension());
            int room = picture.x - row.x - 26;
            int nameWidth = Math.min(textWidth(point.name(), 11, true), room / 2);
            text(fit(point.name(), nameWidth, 11, true), row.x + 16, row.y + 8, 11, here ? INK : MUTED, true);
            text(fit(where, room - nameWidth - 10, 10, false), row.x + 26 + nameWidth, row.y + 9, 10, MUTED, false);
            button(share, "Share", false, () -> dev.koth.module.KothWaypoints.share(point));
            // Picture shown on the label: click picks one, right-click removes it.
            var icon = dev.koth.module.KothWaypoints.icon(point);
            boolean overPicture = picture.has(mouseX, mouseY);
            plate(picture, 5, overPicture ? alpha(accent, .22f) : 0, overPicture ? alpha(accent, .22f) : 0, overPicture ? alpha(accent, .7f) : line);
            if (icon != null) {
                int texture = dev.koth.module.KothWaypoints.iconSize();
                graphics.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, icon, picture.x + 2, picture.y + 2, 0, 0,
                    picture.w - 4, picture.h - 4, texture, texture, texture, texture);
            } else {
                text("+", picture.x + (picture.w - textWidth("+", 12, true)) / 2, picture.y + 3, 12, overPicture ? INK : MUTED, true);
            }
            if (overPicture) frameConflictNote = point.name() + "\n" + (icon != null ? "Click to change the picture, right-click to remove it." : "Click to add a picture above its label.");
            tap(picture, () -> dev.koth.module.KothWaypoints.chooseIcon(point), () -> dev.koth.module.KothWaypoints.clearIcon(point));
            boolean danger = remove.has(mouseX, mouseY);
            plate(remove, 5, danger ? 0x33F88995 : 0, danger ? 0x33F88995 : 0, danger ? 0xFFF88995 : line);
            text("✕", remove.x + 6, remove.y + 5, 10, danger ? 0xFFF88995 : MUTED, false);
            tap(remove, () -> dev.koth.module.KothWaypoints.remove(point), null);
            y += 30;
        }
    }

    protected void stationField(Box input, String module, String key, String current, Consumer<JsonElement> save) {
        var options = new LinkedHashMap<String, String>();
        options.put("No station", "");
        String selected = "No station";
        for (var station : KothRuntimeModules.radioStations(module, key)) {
            String title = station.title();
            if (options.containsKey(title)) title += " · " + station.key();
            options.put(title, station.key());
            if (station.key().equals(current)) selected = title;
        }
        button(input, selected + "  ▾", false,
            () -> showPopup(input, List.copyOf(options.keySet()), option -> save.accept(new JsonPrimitive(options.get(option)))));
    }

    protected boolean saveOption(String module, String key, JsonElement fallback, JsonElement value) {
        var previousState = settings.preferences.modules.get(module);
        JsonElement saved = previousState == null ? fallback : previousState.options.getOrDefault(key, fallback);
        JsonElement previous = KothRuntimeModules.settingValue(module, key, saved);
        if (!KothRuntimeModules.applySetting(module, key, value)) return false;
        if (previous != null && !previous.equals(value)) {
            JsonElement restore = previous.deepCopy();
            JsonElement again = value.deepCopy();
            remember(key + " (" + KothCatalog.displayName(module) + ")", module, key, () -> saveOption(module, key, fallback, restore),
                () -> saveOption(module, key, fallback, again));
        }
        if (fallback.equals(value)) state(module).options.remove(key);
        else state(module).options.put(key, value);
        settings.save();
        return true;
    }

    /**
     * Removes a module's keybind so it has none: a ✕ beside the bind button while a key is bound, and a right-click
     * on the bind button itself.
     */
    protected void unbindButton(String name, Box clear, Box bind, boolean listening) {
        boolean bound = KothRuntimeModules.moduleKeyCode(name) >= 0;
        Runnable unbind = () -> {
            if (KothRuntimeModules.moduleKeyCode(name) < 0) return;
            keyCapture = null;
            KothRuntimeModules.setModuleKey(name, -1);
            settings.save();
            settings.notices.add("unbind:" + name, KothCatalog.displayName(name) + " has no keybind now", false);
            KothUiSounds.keyLatch();
        };
        tap(bind, null, unbind);
        if (!bound || listening) return;
        boolean over = clear.has(mouseX, mouseY);
        plate(clear, 6, over ? 0x40ED5361 : 0x14FFFFFF, over ? 0x30ED5361 : 0x10FFFFFF, over ? 0x99FF7481 : line);
        text("✕", clear.x + (clear.w - textWidth("✕", 11, false)) / 2, clear.y + (clear.h - 11) / 2, 11, over ? 0xFFFF9AA8 : MUTED, false);
        tap(clear, unbind, null);
    }

    /** A catalog default as a number (index -1: the value itself, else that item of a pair), or null. */
    protected static Double defaultNumber(JsonElement fallback, int index) {
        try {
            JsonElement value = index < 0 ? fallback : fallback.getAsJsonArray().get(index);
            return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsDouble() : null;
        } catch (RuntimeException notNumeric) { return null; }
    }

    /** Every setting of the module back to its default, as one undo step. */
    protected void resetModule(KothCatalog.Entry item) {
        String name = item.name();
        List<Runnable> restores = new ArrayList<>();
        boolean wasUndoing = undoing;
        undoing = true;
        try {
            for (var option : item.settings()) {
                String key = label(option);
                var state = settings.preferences.modules.get(name);
                if (state == null || !state.options.containsKey(key) || !KothRuntimeModules.settingEditable(name, key)) continue;
                JsonElement fallback = option.get(2), old = state.options.get(key).deepCopy();
                if (saveOption(name, key, fallback, fallback)) restores.add(() -> saveOption(name, key, fallback, old));
            }
        } finally {
            undoing = wasUndoing;
        }
        if (restores.isEmpty()) return;
        remember("Reset " + KothCatalog.displayName(name), name, null, () -> restores.forEach(Runnable::run), () -> resetModule(item));
        settings.notices.add("reset:" + name, KothCatalog.displayName(name) + " reset to defaults", false);
        KothUiSounds.panelClose();
    }

    /** True when the loaded config saved a different value and autosave is off (so the change is not in the config yet). */
    protected boolean unsavedInConfig(String module, String key, JsonElement fallback, JsonElement value) {
        var prefs = settings.preferences;
        if (prefs.configAutosave || prefs.loadedConfig == null) return false;
        var profile = prefs.profiles.get(prefs.loadedConfig);
        if (profile == null || profile.modules() == null) return false;
        var saved = profile.modules().get(module);
        JsonElement stored = saved == null || saved.options == null ? fallback : saved.options.getOrDefault(key, fallback);
        return stored != null && !stored.equals(value);
    }

    protected boolean showsSetting(String module, List<JsonElement> option) {
        String label = label(option);
        // Combat engine modules (Auto Mace, Mace Swap, Targets) hide settings with the engine's own rules.
        Boolean engine = dev.koth.module.mace.EngineModule.shows(module, label);
        if (engine != null) return engine;
        if (module.equals(KothRuntimeModules.SHOW_HUD)) return KothRuntimeModules.showsHudSetting(label);
        if (module.equals(SilentAura.NAME)) return SilentAura.showsSetting(label);
        if (module.equals(CrystalAura.NAME)) return CrystalAura.showsSetting(label);
        if (module.equals(dev.koth.module.mace.AutoMace.NAME)) return dev.koth.module.mace.AutoMace.showsSetting(label);
        if (KothPvpCombat.owns(module) && module.equals(KothPvpCombat.ANCHOR)) {
            return switch(label) {
                case "Place Bind", "Place Swap" -> KothRuntimeModules.flag(module,"Place",true);
                case "Place Swap Back" -> KothRuntimeModules.flag(module,"Place",true) && KothRuntimeModules.choice(module,"Place Swap","None").equals("Swap");
                case "Glowstone Swap", "Only On Place Bind" -> KothRuntimeModules.flag(module,"Glowstone",true);
                case "Glowstone Swap Back" -> KothRuntimeModules.flag(module,"Glowstone",true) && KothRuntimeModules.choice(module,"Glowstone Swap","None").equals("Swap");
                case "Explode Slot", "Explode Swap" -> KothRuntimeModules.flag(module,"Explode",true);
                case "Explode Swap Back" -> KothRuntimeModules.flag(module,"Explode",true) && KothRuntimeModules.choice(module,"Explode Swap","None").equals("Swap");
                default -> true;
            };
        }
        if (KothPvpCrystalEvents.owns(module) && label.equals("Color")) return KothRuntimeModules.flag(module, "Render", true);
        if (label.equals(visualStyleKey(module))) return false;
        if (module.equals(KothSky.NAME)) return KothSky.showsSetting(label);
        if (!module.equals(KothWings.MODULE)) return true;
        if (label.startsWith("Halo ") != haloTab) return false;
        if ((label.equals("Halo visible") || label.equals("Show wings")) && measuredCell >= 241) return false;
        if (haloTab) return !label.equals("Halo colour")
            || !KothRuntimeModules.flag(module, "Halo match your skin", false);
        return !label.equals("Colour")
            || WingDesign.byLabel(KothRuntimeModules.choice(module, "Wings", "Seraph")).supportsTint;
    }

    protected String visualStyleKey(String module) {
        return switch (module) {
            case KothSky.NAME -> "Sky style";
            case KothWings.MODULE -> haloTab ? "Halo design" : "Wings";
            default -> null;
        };
    }

    protected int visualPreviewHeight(String module) {
        // The showcase hosts the preview, so the settings list leaves it out.
        if (visualStyleKey(module) == null || selectedModule != null && selectedModule.equals(module)) return 0;
        return Math.min(maxOptionsHeight(), module.equals(KothSky.NAME) ? 155 : 204);
    }

    protected void drawVisualPreview(KothCatalog.Entry item, Box area) {
        String module = item.name();
        boolean sky = module.equals(KothSky.NAME);
        boolean compact = !sky && area.h < 118 && area.w >= 152;
        int tabs = sky || compact ? 0 : 25;
        int side = compact ? 59 : 0;
        if (compact) {
            button(new Box(area.right() - 55, area.y + 2, 53, 22), "Wings", !haloTab, () -> selectCosmeticTab(false));
            button(new Box(area.right() - 55, area.y + 27, 53, 22), "Halos", haloTab, () -> selectCosmeticTab(true));
        } else if (!sky) {
            int half = (area.w - 8) / 2;
            button(new Box(area.x + 2, area.y + 1, half, 21), "Wings", !haloTab, () -> selectCosmeticTab(false));
            button(new Box(area.x + 6 + half, area.y + 1, half, 21), "Halos", haloTab, () -> selectCosmeticTab(true));
        }
        Box stage = new Box(area.x + 2, area.y + 2 + tabs, area.w - 4 - side, area.h - 34 - tabs);
        boolean stageHovered = hitClip != null && hitClip.has(mouseX, mouseY) && stage.has(mouseX, mouseY);
        plate(stage, 7, mix(base, surface, stageHovered && !sky ? .46f : .33f), base, line);
        Box image = new Box(stage.x + 4, stage.y + 4, stage.w - 8, stage.h - 8);
        if (sky) {
            if (skyPreview == null) skyPreview = new KothSkyPreview(client.getTextureManager());
            skyPreview.draw(graphics, image.x, image.y, image.w, image.h, settings.preferences.motion);
        } else if (KothWings.drawPreview(graphics, image.x, image.y, image.w, image.h,
                                         mouseX, mouseY, unitX, unitY, haloTab ? KothHalo.NAME : KothWings.NAME,
                                         settings.preferences.motion)) {
            if (!haloTab) {
                tap(image, KothWings::flapPreview, null);
                if (image.w >= 108 && image.h >= 45) {
                    button(new Box(image.right() - 47, image.bottom() - 22, 44, 21),
                        "Flap", false, KothWings::flapPreview);
                }
            }
        } else {
            String empty = fit("Join a world to preview your avatar", image.w - 8, 11, false);
            text(empty, image.x + (image.w - textWidth(empty, 11, false)) / 2,
                image.y + (image.h - 11) / 2, 11, MUTED, false);
        }

        styleSelector(item, stage.x, stage.right(), area.bottom() - 29);
    }

    /** ‹ design ⌄ › row (plus Hide/Show for wings and halos) between x and right at y. */
    protected void styleSelector(KothCatalog.Entry item, int x, int right, int y) {
        String module = item.name();
        boolean sky = module.equals(KothSky.NAME);
        Box stage = new Box(x, y, right - x, 24);
        String key = visualStyleKey(module);
        var setting = item.settings().stream().filter(entry -> label(entry).equals(key)).findFirst().orElse(null);
        if (setting == null) return;
        JsonElement fallback = setting.get(2);
        List<String> choices = setting.get(4).getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList();
        String active = KothRuntimeModules.choice(module, key, fallback.getAsString());
        int index = Math.max(0, choices.indexOf(active));
        Consumer<String> select = chosen -> saveOption(module, key, fallback, new JsonPrimitive(chosen));
        if (!sky && stage.w >= 148) {
            String visibilityKey = haloTab ? "Halo visible" : "Show wings";
            boolean visible = KothRuntimeModules.flag(module, visibilityKey, true);
            button(new Box(right - 44, y, 44, 24), visible ? "Hide" : "Show", false, () ->
                saveOption(module, visibilityKey, new JsonPrimitive(true), new JsonPrimitive(!visible)));
            right -= 48;
        }
        Box selector = new Box(stage.x + 29, y, right - stage.x - 58, 24);
        button(new Box(stage.x, y, 25, 24), "‹", false,
            () -> select.accept(choices.get(Math.floorMod(index - 1, choices.size()))));
        String count = (index + 1) + " / " + choices.size();
        int countWidth = textWidth(count, 10, false);
        boolean showCount = selector.w >= 139;
        button(selector, fit(active, selector.w - (showCount ? countWidth * 2 + 29 : 29), 11, false) + "  ⌄", false,
            () -> showPopup(selector, active, choices, select));
        if (showCount) right(count, selector.right() - 8, selector.y + 6, 10, MUTED);
        button(new Box(right - 25, y, 25, 24), "›", false,
            () -> select.accept(choices.get((index + 1) % choices.size())));
    }

    protected void selectCosmeticTab(boolean halo) {
        if (haloTab == halo) return;
        haloTab = halo;
        optionScroll.remove(KothWings.MODULE);
        revealVisualPreview = KothWings.MODULE;
    }

    protected boolean enabled(String name) {
        return KothRuntimeModules.implemented(name) && KothRuntimeModules.enabled(name);
    }

    protected boolean favorite(String name) {
        var value = settings.preferences.modules.get(name);
        return value != null && value.favorite;
    }

    protected KothSettings.ModuleState state(String name) {
        return settings.preferences.modules.computeIfAbsent(name, key -> new KothSettings.ModuleState());
    }

    // Implemented by a subclass layer.
    protected abstract float glassOpacity();
    protected abstract void restartCatalog();

    // Implemented by a subclass layer.
    protected abstract void showPopup(Box origin, List<String> options, Consumer<String> select);
    protected abstract void showPopup(Box origin, String current, List<String> options, Consumer<String> select);
    protected boolean namingMode;
    protected String modeName = "";
    private boolean modeNameFocus;
    private static final String NEW_MODE = "＋ New mode…", MODE_PREFIX = "◆ ";

    protected boolean inPvpMode(KothCatalog.Entry item) {
        if (pvp.isEmpty()) return true;
        if (pvp.equals(FAVORITES_MODE)) return favorite(item.name());
        if (pvp.startsWith(CUSTOM_MODE)) {
            var members = settings.preferences.customModes.get(pvp.substring(CUSTOM_MODE.length()));
            return members != null && members.contains(item.name());
        }
        return !item.category().equals("Combat") || item.modes().contains(pvp);
    }

    protected String pvpLabel(String key) {
        if (key.startsWith(CUSTOM_MODE)) return MODE_PREFIX + key.substring(CUSTOM_MODE.length());
        return PVP.getOrDefault(key, "PvP modes");
    }

    protected void showPvpModes(Box anchor) {
        List<String> options = new ArrayList<>(PVP.values());
        for (String name : settings.preferences.customModes.keySet()) options.add(MODE_PREFIX + name);
        options.add(NEW_MODE);
        String deleting = pvp.startsWith(CUSTOM_MODE) ? "✕ Delete " + pvp.substring(CUSTOM_MODE.length()) : null;
        if (deleting != null) options.add(deleting);
        showPopup(anchor, pvpLabel(pvp), options, value -> {
            if (value.equals(NEW_MODE)) {
                namingMode = true;
                modeName = "";
                modeNameFocus = true;
                return;
            }
            if (value.equals(deleting)) {
                String name = pvp.substring(CUSTOM_MODE.length());
                var removed = settings.preferences.customModes.remove(name);
                pvp = "";
                settings.save();
                if (removed != null) remember("Delete mode " + name, null, null, () -> {
                    settings.preferences.customModes.put(name, removed);
                    settings.save();
                }, () -> {
                    settings.preferences.customModes.remove(name);
                    settings.save();
                });
                restartCatalog();
                return;
            }
            if (value.startsWith(MODE_PREFIX)) pvp = CUSTOM_MODE + value.substring(MODE_PREFIX.length());
            else for (var entry : PVP.entrySet()) if (entry.getValue().equals(value)) pvp = entry.getKey();
            namingMode = false;
            restartCatalog();
        });
    }

    // =====================================================================================================
    // Shared by the Dashboard and the Dropdown: multi-select, Soft Panic, risk sweeps, module share codes,
    // the ">" commands of Ctrl+K, the "?" shortcut sheet, GUI preference export/import and hover marquees.
    // =====================================================================================================

    /** Modules picked with Shift+Click; the bulk bar acts on all of them. */
    protected final Set<String> multiSelected = new LinkedHashSet<>();
    /** Modules Soft Panic switched off (null while it is not active); shared by both GUIs. */
    protected static List<String> softPanicRestore;

    /** Called after something changes the risk picture (the Dropdown refreshes its risk pill). */
    protected void riskChanged() {}

    protected boolean shiftDown() {
        var window = client == null ? null : client.getWindow();
        return window != null && (net.minecraft.client.util.InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT)
            || net.minecraft.client.util.InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT));
    }

    /** Shift+Click: adds the module to the selection, or takes it out again. */
    protected void toggleMultiSelect(String name) {
        if (!multiSelected.remove(name)) {
            multiSelected.add(name);
            KothUiSounds.comboPop(multiSelected.size());
        } else {
            KothUiSounds.pop(.84f);
        }
    }

    /** Soft Panic: switches off every blatant (7/10+) module, and switches them back on when released. */
    protected void toggleSoftPanic() {
        if (softPanicRestore != null) {
            int restored = 0;
            for (String name : softPanicRestore) {
                if (!enabled(name) && KothRuntimeModules.implemented(name)) {
                    toggleModule(name, false);
                    restored++;
                }
            }
            softPanicRestore = null;
            settings.notices.add("soft-panic", "Soft Panic off · " + restored + " modules back on", true);
            KothUiSounds.panelOpen();
        } else {
            List<String> off = new ArrayList<>();
            for (var item : catalog.modules()) {
                String name = item.name();
                if (enabled(name) && KothBlatancy.score(name).level() >= 7 && KothRuntimeModules.implemented(name)) {
                    toggleModule(name, true);
                    off.add(name);
                }
            }
            softPanicRestore = off;
            settings.notices.add("soft-panic", off.isEmpty() ? "Soft Panic on · nothing blatant was running"
                : "Soft Panic on · " + off.size() + " blatant modules off (click again to restore)", true);
            KothUiSounds.panelClose();
        }
        riskChanged();
    }

    protected void toggleStreamerMode() {
        String name = dev.koth.module.KothStreamer.NAME;
        boolean on = enabled(name);
        toggleModule(name, on);
        settings.notices.add("streamer", on ? "Streamer Mode off" : "Streamer Mode on · name, server and coordinates hidden", true);
    }

    /** The bar that acts on every Shift+Click selected module, along the bottom of {@code area}. */
    protected void drawBulkActionBar(float anim, Box area, boolean pins) {
        int count = multiSelected.size();
        String title = count + " selected";
        int w = Math.min(area.w - 28, pins ? 540 : 480);
        int h = 38;
        int x = area.x + (area.w - w) / 2;
        int y = area.bottom() - h - 14 + (int) Math.round(30f * (1f - anim));
        Box bar = new Box(x, y, w, h);

        graphics.createNewRootLayer();
        paint.dialogShadow(graphics, bar.x, bar.y, bar.w, bar.h);
        elevated(bar, 14, LEVEL_3 | 0xFF000000, alpha(accent, .72f));
        tap(bar, () -> {}, () -> {});

        int cx = bar.x + 12, cy = bar.y + bar.h / 2;
        plate(new Box(cx, cy - 8, textWidth(title, 10, true) + 12, 16), 8, alpha(accent, .28f), alpha(accent, .14f), alpha(accent, .8f));
        text(title, cx + 6, cy - 5, 10, INK, true);
        cx += textWidth(title, 10, true) + 20;

        int btnH = 24;
        cx = drawBulkButton(cx, cy - btnH / 2, btnH, "Enable", () -> bulkSetEnabled(true));
        cx = drawBulkButton(cx, cy - btnH / 2, btnH, "Disable", () -> bulkSetEnabled(false));
        cx = drawBulkButton(cx, cy - btnH / 2, btnH, "Legit", this::bulkLegit);
        cx = drawBulkButton(cx, cy - btnH / 2, btnH, "★ Star", this::bulkToggleStar);
        if (pins) cx = drawBulkButton(cx, cy - btnH / 2, btnH, "◆ Pin", this::bulkTogglePin);
        cx = drawBulkButton(cx, cy - btnH / 2, btnH, "↺ Reset", this::bulkReset);

        Box clear = new Box(bar.right() - 26, cy - 11, 22, 22);
        text("×", clear.x + 6, clear.y + 3, 14, clear.has(mouseX, mouseY) ? INK : MUTED, false);
        tap(clear, () -> { multiSelected.clear(); KothUiSounds.click(); }, null);
    }

    protected int drawBulkButton(int x, int y, int h, String label, Runnable action) {
        int w = textWidth(label, 9, true) + 14;
        Box b = new Box(x, y, w, h);
        boolean over = b.has(mouseX, mouseY);
        plate(b, 7, over ? alpha(accent, .32f) : 0x16FFFFFF, 0x0CFFFFFF, over ? alpha(accent, .85f) : 0x22FFFFFF);
        text(label, b.x + 7, b.y + 7, 9, over ? INK : mix(MUTED, INK, .8f), true);
        tap(b, action, null);
        return x + w + 5;
    }

    protected void bulkSetEnabled(boolean desired) {
        List<String> changed = new ArrayList<>();
        for (String name : multiSelected) {
            if (KothRuntimeModules.implemented(name) && enabled(name) != desired && KothRuntimeModules.setEnabled(name, desired)) {
                switchChanged.put(name, System.nanoTime());
                changed.add(name);
            }
        }
        riskChanged();
        if (changed.isEmpty()) return;
        remember((desired ? "Enable " : "Disable ") + changed.size() + " modules", "", null,
            () -> { changed.forEach(n -> { KothRuntimeModules.setEnabled(n, !desired); switchChanged.put(n, System.nanoTime()); }); riskChanged(); },
            () -> { changed.forEach(n -> { KothRuntimeModules.setEnabled(n, desired); switchChanged.put(n, System.nanoTime()); }); riskChanged(); });
        settings.notices.add("bulk", (desired ? "Enabled " : "Disabled ") + changed.size() + " selected modules", desired);
        KothUiSounds.sparkle();
    }

    protected void bulkLegit() {
        List<Runnable> restores = new ArrayList<>();
        List<Runnable> redos = new ArrayList<>();
        int count = 0;
        boolean was = undoing;
        undoing = true;
        try {
            for (var item : catalog.modules()) {
                if (!multiSelected.contains(item.name()) || !KothPresets.available(item.name(), item.settings())) continue;
                var values = KothPresets.values(item.name(), item.settings(), KothPresets.Preset.LEGIT);
                boolean hit = false;
                for (var opt : item.settings()) {
                    String k = label(opt);
                    JsonElement next = values.get(k);
                    if (next == null || !KothRuntimeModules.settingEditable(item.name(), k)) continue;
                    JsonElement fb = opt.get(2), old = currentOption(item, k);
                    if (old == null || old.equals(next)) continue;
                    JsonElement b = old.deepCopy(), a = next.deepCopy();
                    if (saveOption(item.name(), k, fb, a)) {
                        restores.add(() -> saveOption(item.name(), k, fb, b));
                        redos.add(() -> saveOption(item.name(), k, fb, a));
                        hit = true;
                    }
                }
                if (hit) count++;
            }
        } finally {
            undoing = was;
        }
        if (restores.isEmpty()) { settings.notices.add("bulk", "Selected modules already at Legit", true); return; }
        remember("Legit preset (" + count + " selected)", "", null, () -> restores.forEach(Runnable::run), () -> redos.forEach(Runnable::run));
        settings.notices.add("bulk", "Applied Legit preset to " + count + " modules", true);
        KothUiSounds.sparkle();
    }

    protected void bulkToggleStar() {
        boolean anyUnstarred = multiSelected.stream().anyMatch(n -> !favorite(n));
        for (String name : multiSelected) state(name).favorite = anyUnstarred;
        settings.save();
        settings.notices.add("bulk", (anyUnstarred ? "Starred " : "Unstarred ") + multiSelected.size() + " modules", anyUnstarred);
        KothUiSounds.click();
    }

    protected void bulkTogglePin() {
        boolean anyUnpinned = multiSelected.stream().anyMatch(n -> !settings.preferences.pinnedModules.contains(n));
        for (String name : multiSelected) {
            settings.preferences.pinnedModules.remove(name);
            if (anyUnpinned) settings.preferences.pinnedModules.addFirst(name);
        }
        settings.save();
        settings.notices.add("bulk", (anyUnpinned ? "Pinned " : "Unpinned ") + multiSelected.size() + " modules", anyUnpinned);
        KothUiSounds.click();
    }

    // ---- reset every module ----

    private long resetAllArmedAt;

    /** True for four seconds after the first click on "Reset all modules" (the second click does it). */
    protected boolean resetAllArmed() {
        return resetAllArmedAt != 0 && System.nanoTime() - resetAllArmedAt < 4_000_000_000L;
    }

    /** First click asks for a second one; the second turns every module off and resets every setting. */
    protected void resetAllModulesClick() {
        if (!resetAllArmed()) {
            resetAllArmedAt = System.nanoTime();
            settings.notices.add("reset-all", "Click again to turn every module off and reset all settings", false);
            KothUiSounds.click();
            return;
        }
        resetAllArmedAt = 0;
        resetAllModules();
    }

    /**
     * Every module off and every module setting back to its default, as one Ctrl+Z step. Saved configs are never
     * touched: the loaded config is unloaded first, so autosave cannot write the reset into it. Keybinds are cleared too.
     */
    protected void resetAllModules() {
        var backup = settings.snapshot();
        String loaded = settings.preferences.loadedConfig;
        Map<String, Integer> keys = new java.util.LinkedHashMap<>();
        for (var item : catalog.modules()) {
            String name = item.name();
            if (KothRuntimeModules.hasModuleKey(name) && KothRuntimeModules.moduleKeyCode(name) > 0) keys.put(name, KothRuntimeModules.moduleKeyCode(name));
        }
        if (!settings.resetAllModules()) {
            settings.notices.add("reset-all", "Reset failed, nothing changed", false);
            KothUiSounds.reject();
            return;
        }
        keys.keySet().forEach(name -> KothRuntimeModules.setModuleKey(name, -1));
        settings.save();
        softPanicRestore = null;
        multiSelected.clear();
        long now = System.nanoTime();
        for (var item : catalog.modules()) switchChanged.put(item.name(), now);
        riskChanged();
        remember("Reset every module", "", null, () -> {
            boolean autosave = settings.preferences.configAutosave;
            settings.preferences.configAutosave = false;
            try {
                settings.apply(backup);
                keys.forEach(KothRuntimeModules::setModuleKey);
                if (loaded != null && settings.preferences.profiles.containsKey(loaded)) settings.preferences.loadedConfig = loaded;
            } finally {
                settings.preferences.configAutosave = autosave;
                settings.save();
            }
            riskChanged();
        }, this::resetAllModules);
        settings.notices.add("reset-all", "Every module off, default settings, no keybinds · your configs are untouched · Ctrl+Z undoes", false);
        KothUiSounds.panelClose();
    }

    protected void bulkReset() {
        for (var item : catalog.modules()) {
            if (multiSelected.contains(item.name())) resetModule(item);
        }
        multiSelected.clear();
    }

    protected void cloakAllToLegit() {
        List<Runnable> restores = new ArrayList<>();
        List<Runnable> redos = new ArrayList<>();
        int tuned = 0;
        boolean wasUndoing = undoing;
        undoing = true;
        try {
            for (var item : catalog.modules()) {
                String name = item.name();
                if (!enabled(name) || !KothPresets.available(name, item.settings())) continue;
                var values = KothPresets.values(name, item.settings(), KothPresets.Preset.LEGIT);
                boolean changed = false;
                for (var option : item.settings()) {
                    String key = label(option);
                    JsonElement next = values.get(key);
                    if (next == null || !KothRuntimeModules.settingEditable(name, key)) continue;
                    JsonElement fallback = option.get(2), old = currentOption(item, key);
                    if (old == null || old.equals(next)) continue;
                    JsonElement before = old.deepCopy(), after = next.deepCopy();
                    if (saveOption(name, key, fallback, after)) {
                        restores.add(() -> saveOption(name, key, fallback, before));
                        redos.add(() -> saveOption(name, key, fallback, after));
                        changed = true;
                    }
                }
                if (changed) tuned++;
            }
        } finally {
            undoing = wasUndoing;
        }
        riskChanged();
        if (restores.isEmpty()) {
            settings.notices.add("cloak", "Active modules are already at Legit presets", true);
            KothUiSounds.click();
            return;
        }
        remember("Cloak Legit (" + tuned + " modules)", "", null,
            () -> { restores.forEach(Runnable::run); riskChanged(); },
            () -> { redos.forEach(Runnable::run); riskChanged(); });
        settings.notices.add("cloak", "Cloaked " + tuned + (tuned == 1 ? " module" : " modules") + " to Legit · Ctrl+Z undoes", true);
        KothUiSounds.sparkle();
    }

    protected void disableRiskyModules() {
        List<String> turnedOff = new ArrayList<>();
        for (var item : catalog.modules()) {
            String name = item.name();
            if (!enabled(name)) continue;
            if (KothBlatancy.score(name).level() >= 6 && KothRuntimeModules.setEnabled(name, false)) {
                switchChanged.put(name, System.nanoTime());
                turnedOff.add(name);
            }
        }
        riskChanged();
        if (turnedOff.isEmpty()) {
            settings.notices.add("safe-off", "No ≥6/10 modules active", true);
            KothUiSounds.click();
            return;
        }
        remember("Safe Off (" + turnedOff.size() + " modules)", "", null,
            () -> { turnedOff.forEach(n -> { KothRuntimeModules.setEnabled(n, true); switchChanged.put(n, System.nanoTime()); }); riskChanged(); },
            () -> { turnedOff.forEach(n -> { KothRuntimeModules.setEnabled(n, false); switchChanged.put(n, System.nanoTime()); }); riskChanged(); });
        settings.notices.add("safe-off", "Disabled " + turnedOff.size() + " modules ≥6/10 · Ctrl+Z undoes", true);
        KothUiSounds.panelClose();
    }

    /** Copies this module's current settings to the clipboard as a KOTH-MOD-... share code. */
    protected void copyModuleShareCode(KothCatalog.Entry item) {
        String name = item.name();
        var map = new java.util.LinkedHashMap<String, JsonElement>();
        for (var opt : item.settings()) {
            String key = label(opt);
            JsonElement cur = currentOption(item, key);
            if (cur != null && !cur.isJsonNull()) map.put(key, cur);
        }
        String code = dev.koth.config.KothShareCodes.module(name, map);
        client.keyboard.setClipboard(code);
        settings.notices.add("mod-copy:" + name, "Copied " + KothCatalog.displayName(name) + " settings code", true);
        KothUiSounds.sparkle();
    }

    /** Pastes a KOTH-MOD-... clipboard code into this module (one Ctrl+Z undo step!). */
    protected void pasteModuleShareCode(KothCatalog.Entry item) {
        String name = item.name();
        var share = dev.koth.config.KothShareCodes.readModule(client.keyboard.getClipboard());
        if (share == null || !share.module().equals(name)) {
            settings.notices.add("mod-paste:" + name, share == null ? "No module code on clipboard" : "Clipboard code is for " + KothCatalog.displayName(share.module()), false);
            KothUiSounds.reject();
            return;
        }
        List<Runnable> restores = new ArrayList<>();
        List<Runnable> redos = new ArrayList<>();
        boolean was = undoing;
        undoing = true;
        try {
            for (var opt : item.settings()) {
                String key = label(opt);
                String kind = opt.get(1).getAsString();
                JsonElement incoming = share.options().get(key);
                if (incoming == null || !KothRuntimeModules.settingEditable(name, key)) continue;
                JsonElement fb = opt.get(2);
                JsonElement valid = validOptionValue(kind, incoming, null);
                if (valid == null) continue;
                JsonElement old = currentOption(item, key);
                if (old != null && old.equals(valid)) continue;
                JsonElement before = old == null ? fb.deepCopy() : old.deepCopy();
                JsonElement after = valid.deepCopy();
                if (saveOption(name, key, fb, after)) {
                    restores.add(() -> saveOption(name, key, fb, before));
                    redos.add(() -> saveOption(name, key, fb, after));
                }
            }
        } finally {
            undoing = was;
        }
        if (restores.isEmpty()) {
            settings.notices.add("mod-paste:" + name, KothCatalog.displayName(name) + " already matches clipboard", true);
            KothUiSounds.click();
            return;
        }
        remember("Paste " + KothCatalog.displayName(name), name, null,
            () -> restores.forEach(Runnable::run), () -> redos.forEach(Runnable::run));
        settings.notices.add("mod-paste:" + name, "Pasted " + restores.size() + " settings · Ctrl+Z undoes", true);
        KothUiSounds.sparkle();
    }

    // ---- hover marquee ----

    private final Map<String, Long> marqueeSince = new HashMap<>();

    /**
     * Text in a fixed width: when it does not fit it is cut with "…", and while {@code hovered} it glides back and forth
     * instead (soft edges, short pauses at both ends), so a long name can be read without opening anything.
     */
    protected void marqueeText(String key, String value, int x, int y, int width, int size, int color, boolean bold, boolean hovered) {
        int full = textWidth(value, size, bold);
        if (full <= width || width < 28 || !hovered || !settings.preferences.motion) {
            marqueeSince.remove(key);
            text(fit(value, width, size, bold), x, y, size, color, bold);
            return;
        }
        long since = marqueeSince.computeIfAbsent(key, ignored -> frameTime);
        double seconds = (frameTime - since) / 1_000_000_000.0;
        int travel = full - width + 6;
        double speed = 32, move = travel / speed, rest = .85, cycle = (rest + move) * 2;
        double t = seconds % cycle;
        double eased;
        if (t < rest) eased = 0;
        else if (t < rest + move) eased = smooth((t - rest) / move);
        else if (t < rest * 2 + move) eased = 1;
        else eased = 1 - smooth((t - rest * 2 - move) / move);
        int shift = (int)Math.round(travel * eased);
        int start = x - shift, end = x + width, fade = Math.max(4, Math.min(12, width / 6));
        int alphaMax = color >>> 24, rgb = color & 0xFFFFFF;
        boolean leftCut = shift > 0, rightCut = start + full > end;
        typography.drawShaded(graphics, value, start, y, size, bold, column -> {
            int px = start + column;
            if (px < x || px >= end) return 0;
            float edge = 1;
            if (leftCut) edge = Math.min(edge, (px - x + 1) / (float)fade);
            if (rightCut) edge = Math.min(edge, (end - px) / (float)fade);
            return Math.round(alphaMax * Math.clamp(edge, 0f, 1f)) << 24 | rgb;
        });
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // ---- Ctrl+K command mode ----

    /**
     * One entry of the ">" command mode in Ctrl+K. When {@code fill} is set, choosing it types that text after the
     * ">" instead of running anything (for "theme …", "cfg …" and "cat …").
     */
    protected record PaletteCommand(String label, String detail, Runnable run, String fill) {
        PaletteCommand(String label, String detail, Runnable run) { this(label, detail, run, null); }
    }

    /** Typed after ">" in Ctrl+K: actions, categories, themes and configs, best match first. */
    protected List<PaletteCommand> paletteCommands(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        var prefs = settings.preferences;
        List<PaletteCommand> actions = new ArrayList<>();
        actions.add(new PaletteCommand("panic", softPanicRestore != null ? "Soft Panic is on · switch your blatant modules back on"
            : "Soft Panic: blatant (7/10+) modules off until you run it again", this::toggleSoftPanic));
        actions.add(new PaletteCommand("streamer", "Streamer Mode on or off", this::toggleStreamerMode));
        actions.add(new PaletteCommand("disable risky", "Switch off every module rated 6/10 or more", this::disableRiskyModules));
        actions.add(new PaletteCommand("reset all", resetAllArmed() ? "Run it again now to confirm"
            : "Every module off, every setting and keybind to default (asks twice)", this::resetAllModulesClick));
        actions.add(new PaletteCommand("legit", "Legit preset on every enabled module", this::cloakAllToLegit));
        actions.add(new PaletteCommand("hud", "Open the HUD editor", this::paletteHud));
        actions.add(new PaletteCommand("dropdown", "Switch to the Dropdown GUI", () -> paletteSwitchGui(true)));
        actions.add(new PaletteCommand("sidedown", "Switch to the Dashboard GUI", () -> paletteSwitchGui(false)));
        actions.add(new PaletteCommand("sync hud", hudThemeSynced() ? "ArrayList follows the theme · turn it off"
            : "ArrayList colours follow the GUI theme", this::toggleHudThemeSync));
        actions.add(new PaletteCommand("reset layout", "Put the window and panels back in place", this::paletteResetLayout));
        actions.add(new PaletteCommand("copy theme", "Copy the Dashboard theme as a share code", () -> {
            client.keyboard.setClipboard(dev.koth.config.KothShareCodes.theme(prefs));
            settings.notices.add("theme-code", "Theme code copied", true);
        }));
        actions.add(new PaletteCommand("copy hud", "Copy the HUD layout as a share code", () -> {
            client.keyboard.setClipboard(dev.koth.config.KothShareCodes.hud(prefs));
            settings.notices.add("hud-code", "HUD layout code copied", true);
        }));
        actions.add(new PaletteCommand("export prefs", "Copy every GUI preference as a code (and save a file)", this::exportGuiPreferences));
        actions.add(new PaletteCommand("import prefs", "Load GUI preferences from the clipboard", this::importGuiPreferences));
        actions.add(new PaletteCommand("motion", prefs.motion ? "Reduced motion: switch the animations off" : "Switch the animations back on",
            this::toggleReducedMotion));
        actions.add(new PaletteCommand("colorblind", prefs.colorblindRisk ? "Back to green-to-red risk colours"
            : "Risk colours a colour-blind player can tell apart", this::toggleColorblindRisk));
        actions.add(new PaletteCommand("shortcuts", "Every keyboard shortcut (or press ?)", this::openShortcutSheet));
        actions.add(new PaletteCommand("undo", undo.isEmpty() ? "Nothing to undo" : "Undo: " + undo.peekFirst().label(), this::undoLast));
        actions.add(new PaletteCommand("redo", redo.isEmpty() ? "Nothing to redo" : "Redo: " + redo.peekFirst().label(), this::redoLast));
        List<PaletteCommand> named = new ArrayList<>();
        for (String category : catalog.categories()) {
            named.add(new PaletteCommand("cat " + category.toLowerCase(Locale.ROOT), "Open " + category, () -> paletteCategory(category)));
        }
        for (var theme : catalog.themes().entrySet()) {
            String name = theme.getValue().getFirst().getAsString();
            named.add(new PaletteCommand("theme " + name.toLowerCase(Locale.ROOT), "Switch to " + name, () -> paletteTheme(theme.getKey())));
        }
        for (String config : prefs.profiles.keySet()) {
            named.add(new PaletteCommand("cfg " + config, config.equals(prefs.loadedConfig) ? "Loaded now · load it again" : "Load this config",
                () -> paletteConfig(config)));
        }
        if (q.isEmpty()) {
            actions.add(new PaletteCommand("theme …", "Pick a theme by name", null, "theme "));
            actions.add(new PaletteCommand("cfg …", "Pick a config by name", null, "cfg "));
            actions.add(new PaletteCommand("cat …", "Pick a category", null, "cat "));
            return actions;
        }
        List<Map.Entry<PaletteCommand, Integer>> scored = new ArrayList<>();
        for (var command : actions) {
            int score = KothDashboard.fuzzyScore(q, command.label());
            if (score > 0) scored.add(Map.entry(command, score + 50));
        }
        for (var command : named) {
            int score = KothDashboard.fuzzyScore(q, command.label());
            if (score > 0) scored.add(Map.entry(command, score));
        }
        scored.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        List<PaletteCommand> out = new ArrayList<>();
        for (var entry : scored.subList(0, Math.min(scored.size(), 40))) out.add(entry.getKey());
        return out;
    }

    /** ">theme name": switch this GUI's theme. */
    protected void paletteTheme(String key) {}
    /** ">cfg name": load a config. */
    protected void paletteConfig(String name) {}
    /** ">cat name": show one category. */
    protected void paletteCategory(String category) {}
    /** ">hud": the HUD editor. */
    protected void paletteHud() {}
    /** ">dropdown" / ">sidedown". */
    protected void paletteSwitchGui(boolean dropdown) {}
    /** ">reset layout". */
    protected void paletteResetLayout() {}

    protected boolean hudThemeSynced() {
        JsonElement value = KothRuntimeModules.settingValue(KothArrayList.NAME, "Color", new JsonPrimitive("Aqua"));
        return value != null && value.isJsonPrimitive() && "Theme".equals(value.getAsString());
    }

    /** ArrayList colours follow the GUI theme, or go back to the default colours. */
    protected void toggleHudThemeSync() {
        var entry = catalog.modules().stream().filter(item -> item.name().equals(KothArrayList.NAME)).findFirst().orElse(null);
        var option = entry == null ? null : entry.settings().stream().filter(o -> label(o).equals("Color")).findFirst().orElse(null);
        if (option == null) {
            settings.notices.add("hud-sync", "The ArrayList module is not available", false);
            KothUiSounds.reject();
            return;
        }
        boolean synced = hudThemeSynced();
        saveOption(KothArrayList.NAME, "Color", option.get(2), new JsonPrimitive(synced ? "Aqua" : "Theme"));
        settings.save();
        settings.notices.add("hud-sync", synced ? "ArrayList uses its own colours again" : "ArrayList now follows the GUI theme", !synced);
        KothUiSounds.click();
    }

    protected void toggleReducedMotion() {
        var prefs = settings.preferences;
        prefs.motion = !prefs.motion;
        settings.save();
        settings.notices.add("motion", prefs.motion ? "Animations on" : "Reduced motion on · animations off", true);
    }

    protected void toggleColorblindRisk() {
        var prefs = settings.preferences;
        prefs.colorblindRisk = !prefs.colorblindRisk;
        KothBlatancy.colorblind = prefs.colorblindRisk;
        settings.save();
        settings.notices.add("colorblind", prefs.colorblindRisk ? "Colour-blind risk colours on (blue · yellow · orange)"
            : "Risk colours back to green-to-red", true);
    }

    // ---- GUI preference export / import ----

    /** Copies every GUI preference as a KOTH-GUI code and saves the same preferences to config/koth-exports. */
    protected void exportGuiPreferences() {
        client.keyboard.setClipboard(dev.koth.config.KothShareCodes.gui(settings));
        String where;
        try {
            where = " · also saved as config/koth-exports/" + settings.exportGuiPreferencesFile().getFileName();
        } catch (java.io.IOException error) {
            where = " (the backup file could not be written)";
        }
        settings.notices.add("prefs-export", "GUI preferences copied" + where, true);
        KothUiSounds.sparkle();
    }

    /** Loads GUI preferences from a KOTH-GUI code (or an exported file's text) on the clipboard; Ctrl+Z goes back. */
    protected void importGuiPreferences() {
        var incoming = dev.koth.config.KothShareCodes.readGui(client.keyboard.getClipboard());
        if (incoming == null) {
            settings.notices.add("prefs-import", "Copy a KOTH-GUI code or an exported preferences file first", false);
            KothUiSounds.reject();
            return;
        }
        var before = settings.guiPreferences();
        int used = settings.applyGuiPreferences(incoming);
        if (used < 0) {
            settings.notices.add("prefs-import", "That clipboard text holds no GUI preferences", false);
            KothUiSounds.reject();
            return;
        }
        themeChanged = System.nanoTime();
        guiPreferencesImported();
        remember("Import GUI preferences", "", null,
            () -> { settings.applyGuiPreferences(before); themeChanged = System.nanoTime(); guiPreferencesImported(); },
            () -> { settings.applyGuiPreferences(incoming); themeChanged = System.nanoTime(); guiPreferencesImported(); });
        settings.notices.add("prefs-import", "GUI preferences imported (" + used + " settings) · Ctrl+Z undoes", true);
        KothUiSounds.sparkle();
    }

    /** After the preferences change all at once (import, undo): the Dropdown re-reads its panels. */
    protected void guiPreferencesImported() {}

    // ---- "?" shortcut sheet ----

    protected boolean shortcutSheet;
    protected long shortcutSheetOpened;
    private int shortcutScroll;

    protected void openShortcutSheet() {
        shortcutSheet = true;
        shortcutSheetOpened = System.nanoTime();
        shortcutScroll = 0;
        popup = null;
        edit = null;
        KothUiSounds.panelOpen();
    }

    protected void closeShortcutSheet() {
        shortcutSheet = false;
        KothUiSounds.panelClose();
    }

    /** The sheet's rows: {key, what it does}; a row with a null key is a section heading. */
    protected List<String[]> shortcutRows() { return List.of(); }

    /** The "?" sheet over {@code frame}: every shortcut in two columns of keycaps; any click or Esc closes it. */
    protected void drawShortcutSheet(Box frame) {
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        float open = (float)progress(shortcutSheetOpened, 220);
        fill(frame.x, frame.y, frame.w, frame.h, alpha(0xFF05040A, .58f * open));
        tap(frame, this::closeShortcutSheet, this::closeShortcutSheet);
        var rows = shortcutRows();
        int rowH = 21, headH = 30;
        // Split into two columns at the section heading closest to the middle.
        int total = 0;
        for (var row : rows) total += row[0] == null ? headH : rowH;
        int split = rows.size(), run = 0;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i)[0] == null && i > 0 && run >= total / 2) { split = i; break; }
            run += rows.get(i)[0] == null ? headH : rowH;
        }
        boolean two = frame.w >= 700;
        int colW = two ? Math.min(360, (frame.w - 120) / 2) : Math.min(420, frame.w - 60);
        int leftH = 0, rightH = 0;
        for (int i = 0; i < rows.size(); i++) {
            int h = rows.get(i)[0] == null ? headH : rowH;
            if (!two || i < split) leftH += h; else rightH += h;
        }
        int contentH = Math.max(leftH, rightH);
        int w = two ? colW * 2 + 60 : colW + 36;
        int h = Math.min(frame.h - 40, contentH + 78);
        Box dialog = new Box(frame.x + (frame.w - w) / 2, frame.y + (frame.h - h) / 2, w, h);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1) pose.translate(0, 10 * (1 - open));
            paint.dialogShadow(graphics, dialog.x, dialog.y, dialog.w, dialog.h);
            elevated(dialog, 14, LEVEL_3 | 0xFF000000, alpha(accent, .45f));
            tap(dialog, () -> {}, () -> {});
            typography.heading(graphics, "Keyboard shortcuts", dialog.x + 18, dialog.y + 16, 18, INK);
            right("Esc or click outside to close", dialog.right() - 18, dialog.y + 21, 10, MUTED);
            Box body = new Box(dialog.x + 18, dialog.y + 54, dialog.w - 36, dialog.h - 66);
            int max = Math.max(0, contentH - body.h);
            shortcutScroll = Math.clamp(shortcutScroll, 0, max);
            if (max > 0) scrollers.add(new Scroll(body, delta -> shortcutScroll = Math.clamp(shortcutScroll + delta, 0, max)));
            clip(body);
            int x = body.x, y = body.y - shortcutScroll;
            for (int i = 0; i < rows.size(); i++) {
                if (two && i == split) { x = body.x + colW + 24; y = body.y - shortcutScroll; }
                var row = rows.get(i);
                if (row[0] == null) {
                    text(row[1].toUpperCase(Locale.ROOT), x, y + 10, 9, mix(accent, INK, .25f), true);
                    fill(x, y + 24, colW, 1, 0x14FFFFFF);
                    y += headH;
                    continue;
                }
                int capX = x;
                String[] parts = row[0].split(" \\+ ");
                for (int p = 0; p < parts.length; p++) {
                    if (p > 0) { text("+", capX + 1, y + 4, 9, MUTED, false); capX += 10; }
                    int cw = textWidth(parts[p], 9, true) + 10;
                    plate(new Box(capX, y + 1, cw, 16), 4, 0x1CFFFFFF, 0x10FFFFFF, alpha(accent, .38f));
                    text(parts[p], capX + 5, y + 4, 9, INK, true);
                    capX += cw + 3;
                }
                int descX = x + Math.max(118, capX - x + 8);
                text(fit(row[1], x + colW - descX, 10, false), descX, y + 4, 10, mix(MUTED, INK, .55f), false);
                y += rowH;
            }
            unclip();
            if (max > 0) scrollBar(body, shortcutScroll, max, contentH);
        } finally {
            pose.popMatrix();
        }
    }

}
