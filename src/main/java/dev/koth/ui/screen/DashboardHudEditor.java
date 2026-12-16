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
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** HUD editor: preview stage, widget layout, dragging and resizing. */
public abstract class DashboardHudEditor extends DashboardPages {
    protected DashboardHudEditor(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
    }

    protected void drawHudEditor(Box area) {
        int width = Math.min(1140, area.w - 2);
        boolean columns = screenWidth > 1050;
        int layoutHeight = 450 + 49 * (KothHud.Widget.values().length - 6) + INSPECTOR_HEIGHT + 84;
        // Leave room under the stage for its hint line and Expand button, so they are never cut by the page edge.
        int stageHeight = Math.max(260, Math.min(Math.clamp((int)Math.round(screenHeight * .58), 355, 530), area.h - 38));
        int totalHeight = columns ? Math.max(stageHeight + 36, layoutHeight) : stageHeight + 49 + layoutHeight;
        int maxScroll = Math.max(0, totalHeight - area.h);
        scroll = Math.clamp(scroll, 0, maxScroll);
        if (maxScroll > 0) scrollers.add(new Scroll(area, amount -> scroll = Math.clamp(scroll + amount, 0, maxScroll)));
        int offset = animatedPageScroll(maxScroll);
        var stage = new Box(area.x, area.y - offset, columns ? width - 243 : width, stageHeight);
        drawHudPreview(stage);
        Box layout = columns
            ? new Box(stage.right() + 13, stage.y, 230, layoutHeight)
            : new Box(stage.x, stage.bottom() + 49, width, layoutHeight);
        drawHudLayout(layout);
        scrollBar(area, offset, maxScroll, totalHeight);
    }

    protected void drawHudPreview(Box stage) {
        hudStage = stage;
        if (previewPaint == null) {
            previewPaint = new KothPaint(client.getTextureManager(), 3);
            previewTypography = new KothTypography(client.getTextureManager(), 3);
        }
        previewPaint.beginFrame();
        previewTypography.family(settings.preferences.uiFont);
        previewTypography.beginFrame();
        hudWheelArea = hudFullscreen || hitClip == null ? stage : intersection(stage, hitClip);
        paint.hudStage(graphics, stage.x, stage.y, stage.w, stage.h, line);
        boolean dragging = hudDrag != null;
        if (settings.preferences.hudEditorGrid) drawHudGrid(stage, dragging);
        if (dragging) {
            // Centre cross, then the guide the widget is snapped to.
            fill(stage.x + stage.w / 2, stage.y + 4, 1, stage.h - 8, 0x18FFFFFF);
            fill(stage.x + 4, stage.y + stage.h / 2, stage.w - 8, 1, 0x18FFFFFF);
            if (!Double.isNaN(hudGuideX)) fill(stage.x + (int)Math.round(hudGuideX), stage.y + 4, 1, stage.h - 8, alpha(accent, .75f));
            if (!Double.isNaN(hudGuideY)) fill(stage.x + 4, stage.y + (int)Math.round(hudGuideY), stage.w - 8, 1, alpha(accent, .75f));
        }
        KothHud.Widget hovered = null;
        for (var widget : KothHud.Widget.values()) {
            var position = settings.preferences.hud.get(widget);
            if (!previewShown(widget, position)) continue;
            Box target = widgetBox(stage, widget, position);
            // Widgets glide to their place (relative to the stage, so scrolling never animates them).
            int gx = stage.x + (int)Math.round(glide("hud.x." + widget, target.x - stage.x, 24));
            int gy = stage.y + (int)Math.round(glide("hud.y." + widget, target.y - stage.y, 24));
            Box box = new Box(gx, gy, target.w, target.h);
            drawPreviewWidget(widget, box);
            if (target.has(mouseX, mouseY) && popup == null) hovered = widget;
            tap(target, () -> {
                selectedHud = widget;
                hudOverlap = false;
                hudDrag = new HudDrag(stage, widget, mouseX - target.x, mouseY - target.y, position.x, position.y);
                KothUiSounds.panelOpen();
            }, () -> {
                toggleHudVisibility(widget);
                KothUiSounds.toggle("HUD", false);
            });
        }
        for (var widget : KothHud.Widget.values()) {
            var position = settings.preferences.hud.get(widget);
            if (!previewShown(widget, position)) continue;
            Box box = widgetBox(stage, widget, position);
            boolean active = dragging ? hudDrag.widget == widget : widget == hovered || widget == selectedHud;
            int color = !active ? 0x26FFFFFF : dragging && hudDrag.widget == widget && hudOverlap ? 0xFFFF6B7A : accent;
            hudCorners(new Box(box.x - 3, box.y - 3, box.w + 6, box.h + 6), active ? 7 : 4, color);
            if (active && (widget == hovered || dragging)) {
                String tag = widget.title + "  " + Math.round(position.scale * 100) + "%"
                    + (dragging ? "  ·  " + Math.round(position.x * 100) + ", " + Math.round(position.y * 100) : "");
                int tagW = textWidth(tag, 10, false) + 12;
                int tagY = box.y - 21 < stage.y + 4 ? box.bottom() + 5 : box.y - 21;
                fill(box.x - 3, tagY, tagW, 16, alpha(mix(base, 0xFF000000, .45f), .92f));
                fill(box.x - 3, tagY, 2, 16, color);
                text(tag, box.x + 4, tagY + 2, 10, INK, false);
            }
        }
        Box tag = new Box(stage.x + 12, stage.bottom() - 28, 126, 20);
        int tagFill = alpha(mix(base, 0xFF000000, .3f), .92f);
        plate(tag, 4, tagFill, tagFill, 0);
        text("Preview · sample data", tag.x + 6, tag.y + 3, 11, INK, false);
        String toggle = hudFullscreen ? "Exit fullscreen" : "Expand preview";
        Box action = new Box(stage.right() - 101, stage.bottom() + 8, 99, 27);
        button(action, toggle, false, () -> {
            hudFullscreen = !hudFullscreen;
            hudDrag = null;
        });
        if (stage.w >= 350) text(fit("Drag to move (Shift = free) · Arrows nudge · Wheel to resize · Right-click to hide · T in-game edits live",
            stage.w - 210, 11, false), stage.x + 2, stage.bottom() + 15, 11, MUTED, false);
        if (stage.w >= 480 && selectedHud != null) {
            var selected = settings.preferences.hud.get(selectedHud);
            if (!selected.hidden) right(selectedHud.title + " " + Math.round(selected.scale * 100) + "%",
                action.x - 7, stage.bottom() + 15, 11, accent);
        }
    }

    protected void drawHudLayout(Box box) {
        plate(box, 10, PANEL_FILL, PANEL_FILL, HAIRLINE);
        int x = box.x + 14, right = box.right() - 14;
        text("Layout", x, box.y + 15, 13, INK, true);
        button(new Box(right - 73, box.y + 14, 73, 22), "Reset layout", false, this::resetHud);
        Box layouts = new Box(right - 149, box.y + 14, 70, 22);
        button(layouts, "Layouts ⌄", false, () -> showHudLayouts(layouts));
        drawHudInspector(new Box(x, box.y + 44, right - x, INSPECTOR_HEIGHT - 8));
        int y = box.y + 44 + INSPECTOR_HEIGHT;
        for (var widget : KothHud.Widget.values()) {
            if (widget == KothHud.Widget.LYRICS) continue; // part of the Spotify card
            if (dev.koth.hud.pill.PillHud.pillOnly(widget) && !dev.koth.hud.pill.PillHud.enabled()) continue;
            var placement = settings.preferences.hud.get(widget);
            fill(x, y, right - x, 1, HAIRLINE);
            checkbox(new Box(x + 3, y + 18, 13, 13), !placement.hidden, () -> toggleHudVisibility(widget));
            text(widget.title, x + 23, y + 17, 12, INK, false);
            int sizeX = right - Math.min(96, (right - x) / 2);
            text("Size", sizeX, y + 8, 11, MUTED, false);
            right(Math.round(placement.scale * 100) + "%", right, y + 8, 11, MUTED);
            hudSlider(new Box(sizeX, y + 23, right - sizeX, 18), Math.round(placement.scale * 100), 60, 165, 5,
                value -> resizeHud(hudStage, widget, (float)(value / 100)));
            y += 49;
        }
        y += 8;
        fill(x, y, right - x, 1, HAIRLINE);
        text("Appearance", x, y + 8, 13, INK, true);
        fill(x, y + 32, right - x, 1, HAIRLINE);
        text("Widget style", x, y + 49, 12, INK, true);
        Box style = new Box(right - 94, y + 41, 94, 35);
        panel(style, mix(base, surface, style.has(mouseX, mouseY) ? .8f : .6f), HAIRLINE);
        text(settings.preferences.compactHud ? "Compact" : "Glass", style.x + 13, style.y + 10, 12, INK, false);
        right("⌄", style.right() - 6, style.y + 7, 13, INK);
        tap(style, () -> showPopup(style, List.of("Glass", "Compact"), mode -> settings.preferences.compactHud = mode.equals("Compact")), null);
        text("Opacity", x, y + 92, 12, INK, false);
        right(settings.preferences.hudOpacity + "%", right, y + 92, 12, INK);
        hudSlider(new Box(x, y + 115, right - x, 22), settings.preferences.hudOpacity, 45, 100, 1,
            value -> settings.preferences.hudOpacity = value.intValue());
        // Snap grid: on/off and how fine it is.
        var prefs = settings.preferences;
        int gy = y + 150;
        fill(x, gy - 6, right - x, 1, HAIRLINE);
        checkbox(new Box(x + 1, gy + 3, 13, 13), prefs.hudEditorGrid, () -> {
            prefs.hudEditorGrid = !prefs.hudEditorGrid;
            settings.save();
        });
        text("Snap to grid", x + 21, gy + 2, 12, INK, false);
        Box grid = new Box(right - 82, gy - 2, 82, 24);
        button(grid, gridName(prefs.hudGridDivisions) + "  ⌄", false, () ->
            showPopup(grid, gridName(prefs.hudGridDivisions), List.of("Fine", "Normal", "Coarse"), choice -> {
                prefs.hudGridDivisions = switch (choice) { case "Fine" -> 48; case "Coarse" -> 20; default -> 32; };
                settings.save();
            }));
        // ArrayList colours follow the theme (accent plus the theme's glow colour).
        int ay = gy + 34;
        String colorMode = arrayListColorMode();
        boolean synced = "Theme".equals(colorMode);
        text("ArrayList colours", x, ay + 2, 12, INK, false);
        text(synced ? "Following your theme" : "Using " + colorMode, x, ay + 18, 10, synced ? mix(accent, INK, .4f) : MUTED, false);
        Box sync = new Box(right - 82, ay, 82, 24);
        button(sync, synced ? "✓ Theme" : "Match theme", synced, () -> {
            var entry = catalog.modules().stream().filter(item -> item.name().equals(KothArrayList.NAME)).findFirst().orElse(null);
            if (entry == null) return;
            var option = entry.settings().stream().filter(o -> label(o).equals("Color")).findFirst().orElse(null);
            if (option == null) return;
            saveOption(KothArrayList.NAME, "Color", option.get(2), new JsonPrimitive(synced ? "Aqua" : "Theme"));
            settings.save();
            KothUiSounds.click();
        });
    }

    protected static final int INSPECTOR_HEIGHT = 100;

    private static String gridName(int divisions) {
        return divisions >= 44 ? "Fine" : divisions <= 24 ? "Coarse" : "Normal";
    }

    private String arrayListColorMode() {
        JsonElement value = KothRuntimeModules.settingValue(KothArrayList.NAME, "Color", new JsonPrimitive("Aqua"));
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "Aqua";
    }

    /** Grid cell on the preview stage, in stage pixels. */
    protected int hudGridCell(Box stage) {
        int divisions = Math.clamp(settings.preferences.hudGridDivisions, 12, 64);
        return Math.max(6, Math.round((stage.w - 12) / (float)divisions));
    }

    /** Faint snap grid on the preview stage; every fourth line is a little stronger, all brighter while dragging. */
    protected void drawHudGrid(Box stage, boolean dragging) {
        int cell = hudGridCell(stage);
        int minor = alpha(INK, dragging ? .055f : .03f), major = alpha(accent, dragging ? .16f : .08f);
        int index = 0;
        for (int gx = stage.x + 6; gx <= stage.right() - 6; gx += cell, index++)
            fill(gx, stage.y + 6, 1, stage.h - 12, index % 4 == 0 ? major : minor);
        index = 0;
        for (int gy = stage.y + 6; gy <= stage.bottom() - 6; gy += cell, index++)
            fill(stage.x + 6, gy, stage.w - 12, 1, index % 4 == 0 ? major : minor);
    }

    /** Inspector for the selected widget: where it sits, and one-click alignment to the stage edges or centre. */
    protected void drawHudInspector(Box card) {
        plate(card, 8, alpha(mix(surface, accent, .12f), .55f), alpha(base, .55f), HAIRLINE);
        var widget = selectedHud;
        var placement = widget == null ? null : settings.preferences.hud.get(widget);
        if (placement == null || placement.hidden) {
            text("Inspector", card.x + 11, card.y + 10, 12, INK, true);
            text(fit("Click a widget to align it.", card.w - 22, 10, false), card.x + 11, card.y + 30, 10, MUTED, false);
            text(fit("Arrows: 1 px · Shift: one cell", card.w - 22, 10, false), card.x + 11, card.y + 46, 10, MUTED, false);
            text(fit("Hold Shift to drag freely", card.w - 22, 10, false), card.x + 11, card.y + 62, 10, MUTED, false);
            return;
        }
        text(fit(widget.title, card.w - 110, 12, true), card.x + 11, card.y + 10, 12, INK, true);
        if (widget == KothHud.Widget.LYRICS && !settings.preferences.hud.get(KothHud.Widget.MEDIA).hidden) {
            boolean attached = settings.preferences.lyricsAttached;
            String label = attached ? "✓ Under player" : "Stick under player";
            Box stick = new Box(card.right() - 11 - textWidth(label, 10, false) - 16, card.y + 6, textWidth(label, 10, false) + 16, 20);
            button(stick, label, attached, () -> {
                settings.preferences.lyricsAttached = !attached;
                if (attached && hudStage != null) {
                    // Unhooking keeps it where it is.
                    settings.preferences.lyricsAttached = true;
                    detachLyrics(hudStage);
                }
                settings.save();
                KothUiSounds.click();
            });
        } else right(Math.round(placement.x * 100) + ", " + Math.round(placement.y * 100) + "  ·  " + Math.round(placement.scale * 100) + "%",
            card.right() - 11, card.y + 11, 10, mix(accent, INK, .45f));
        int cellW = (card.w - 22 - 8) / 3;
        String[] horizontal = {"⇤ Left", "Center", "Right ⇥"}, vertical = {"↑ Top", "Middle", "Bottom ↓"};
        float[] stops = {0f, .5f, 1f};
        for (int i = 0; i < 3; i++) {
            float to = stops[i];
            Box h = new Box(card.x + 11 + i * (cellW + 4), card.y + 34, cellW, 24);
            button(h, horizontal[i], Math.abs(placement.x - to) < .004f, () -> alignHud(widget, to, Float.NaN));
            Box v = new Box(card.x + 11 + i * (cellW + 4), card.y + 63, cellW, 24);
            button(v, vertical[i], Math.abs(placement.y - to) < .004f, () -> alignHud(widget, Float.NaN, to));
        }
    }

    /** Moves a widget to a stage edge or the centre (NaN keeps that axis); refuses a spot taken by another widget. */
    protected void alignHud(KothHud.Widget widget, float x, float y) {
        if (widget == KothHud.Widget.LYRICS && hudStage != null) detachLyrics(hudStage);
        var placement = settings.preferences.hud.get(widget);
        var candidate = new KothHud.Placement(Float.isNaN(x) ? placement.x : x, Float.isNaN(y) ? placement.y : y);
        candidate.scale = placement.scale;
        if (hudStage != null && !acceptHudBox(hudStage, widget, candidate)) {
            KothUiSounds.reject();
            settings.notices.add("hud-align", widget.title + " would cover another widget there", false);
            return;
        }
        float fromX = placement.x, fromY = placement.y, toX = candidate.x, toY = candidate.y;
        placement.x = toX;
        placement.y = toY;
        remember("Align " + widget.title, "", "hud:" + widget,
            () -> { var p = settings.preferences.hud.get(widget); p.x = fromX; p.y = fromY; },
            () -> { var p = settings.preferences.hud.get(widget); p.x = toX; p.y = toY; });
        settings.save();
        KothUiSounds.click();
    }

    /** Arrow keys move the selected preview widget 1 px (Shift: one grid cell). Returns true when it handled the key. */
    protected boolean nudgeHud(int key, boolean shift) {
        if (!view.equals("HUD editor") || selectedHud == null || hudStage == null || hudDrag != null || edit != null) return false;
        int dx = key == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT ? -1 : key == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT ? 1 : 0;
        int dy = key == org.lwjgl.glfw.GLFW.GLFW_KEY_UP ? -1 : key == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN ? 1 : 0;
        if (dx == 0 && dy == 0) return false;
        var widget = selectedHud;
        var placement = settings.preferences.hud.get(widget);
        if (placement.hidden) return false;
        if (widget == KothHud.Widget.LYRICS) detachLyrics(hudStage);
        int step = shift ? hudGridCell(hudStage) : 1;
        Box box = widgetBox(hudStage, widget, placement);
        var candidate = hudPosition(hudStage, widget, placement.scale, box.x + dx * step, box.y + dy * step);
        if (!acceptHudBox(hudStage, widget, candidate)) {
            KothUiSounds.reject();
            return true;
        }
        float fromX = placement.x, fromY = placement.y, toX = candidate.x, toY = candidate.y;
        placement.x = toX;
        placement.y = toY;
        remember("Move " + widget.title, "", "hud:" + widget,
            () -> { var p = settings.preferences.hud.get(widget); p.x = fromX; p.y = fromY; },
            () -> { var p = settings.preferences.hud.get(widget); p.x = toX; p.y = toY; });
        return true;
    }

    protected void hudSlider(Box box, int value, int min, int max, int step, Consumer<Double> change) {
        int middle = box.y + box.h / 2;
        int knob = box.x + 6 + (int)Math.round((box.w - 12) * Math.clamp((double)(value - min) / (max - min), 0, 1));
        int track = mix(base, surface, .55f);
        plate(new Box(box.x, middle - 4, box.w, 8), 4, track, track, alpha(MUTED, .45f));
        plate(new Box(box.x + 1, middle - 3, Math.max(2, knob - box.x), 6), 3, accent, accent, 0);
        plate(new Box(knob - 7, middle - 7, 14, 14), 7, accent, accent, 0);
        tap(box, () -> {
            drag = new Slider(new Box(box.x + 6, box.y, Math.max(1, box.w - 12), box.h), min, max, step, change);
            drag.set(mouseX);
        }, null);
    }

    protected void resetHud() {
        for (var widget : KothHud.Widget.values()) settings.preferences.hud.put(widget, widget.defaultPlacement());
        settings.preferences.lyricsAttached = true;
        settings.preferences.hudOpacity = 88;
        settings.preferences.compactHud = false;
        selectedHud = null;
    }

    protected void toggleHudVisibility(KothHud.Widget widget) {
        var placement = settings.preferences.hud.get(widget);
        if (placement.hidden && hudStage != null && !acceptHudBox(hudStage, widget, placement)) return;
        placement.hidden = !placement.hidden;
        if (placement.hidden && selectedHud == widget) selectedHud = null;
    }

    protected void drawTexture(Identifier texture, Box box, int textureWidth, int textureHeight) {
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, texture, box.x, box.y, 0, 0,
            box.w, box.h, textureWidth, textureHeight, textureWidth, textureHeight);
    }

    protected void drawPreviewWidget(KothHud.Widget widget, Box box) {
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            KothLiquidGlass.usePreview();
            int width = previewWidth(widget);
            pose.translate(box.x, box.y);
            pose.scale((float)box.w / width, (float)box.h / previewHeight(widget));
            if (dev.koth.hud.pill.PillHud.handles(widget)) {
                dev.koth.hud.pill.PillHud.draw(graphics, previewPaint, previewTypography, client, widget, dev.koth.hud.pill.PillHud.preview(client), false);
                return;
            }
            if(KothReferenceHud.handles(widget)){
                if(referencePreview==null)referencePreview=new KothReferenceHud(settings);
                referencePreview.draw(graphics,previewPaint,previewTypography,widget,accent,settings.preferences.hudOpacity,selectedHud==widget,true);return;
            }
            if (widget == KothHud.Widget.STATUS) {
                KothHudCards.status(graphics, previewPaint, previewTypography, KothHudCards.previewStatus(),
                    accent, settings.preferences.hudOpacity, selectedHud == widget);
                return;
            }
            if (dev.koth.hud.DonutHud.handles(widget)) {
                dev.koth.hud.DonutHud.draw(graphics, previewPaint, previewTypography, widget, accent, settings.preferences.hudOpacity,
                    selectedHud == widget, true);
                return;
            }
            if (widget == KothHud.Widget.EFFECTS || widget == KothHud.Widget.KEYS) {
                var rows = widget == KothHud.Widget.EFFECTS ? KothHudCards.PREVIEW_POTIONS : KothHudCards.PREVIEW_KEYS;
                KothHudCards.list(graphics, previewPaint, previewTypography, widget.title, rows,
                    accent, settings.preferences.hudOpacity, selectedHud == widget);
                return;
            }
            previewPaint.hudPlate(graphics, 0, 0, width, widget.height, 5,
                KothHudCards.surface(accent, settings.preferences.hudOpacity), selectedHud == widget ? accent : 0x1FFFFFFF, 255);
            if (widget == KothHud.Widget.TOTEMS) {
                graphics.drawItem(net.minecraft.item.Items.TOTEM_OF_UNDYING.getDefaultStack(), 5, 4);
                if (KothRuntimeModules.flag(KothRuntimeModules.TOTEM_COUNTER, "Show Label", true)) {
                    text("Totems", 24, 6, 11, INK, false);
                }
                right("4", width - 8, 6, 11, accent);
                return;
            }
            if (widget == KothHud.Widget.COORDINATES) {
                KothHud.drawCoordinates(graphics, previewTypography, 138, 74, -206, accent);
                return;
            }
            if (widget == KothHud.Widget.RESOURCES) {
                KothHud.drawResources(graphics, client, previewTypography, PREVIEW_STACKS, accent);
                return;
            }
            switch (widget) {
                case FPS -> KothHudCards.fps(graphics, previewTypography, "144 FPS", accent);
                case ARMOR -> {
                    for (int i = 0; i < PREVIEW_ARMOR.length; i++) {
                        int x = 6 + i * 19;
                        drawTexture(id("textures/hud/" + PREVIEW_ARMOR[i] + ".png"), new Box(x + 1, 4, 14, 13), 12, 10);
                        fill(x, 20, PREVIEW_DURABILITY[i] * 16 / 100, 1, accent);
                    }
                }
                case INVENTORY -> {
                    KothHudCards.inventoryGrid(graphics);
                    for (int i = 0; i < PREVIEW_INVENTORY.length; i++) {
                        int x = 5 + i % 9 * 17, y = 4 + i / 9 * 17;
                        drawTexture(id("textures/hud/" + PREVIEW_INVENTORY[i] + ".png"), new Box(x + 2, y + 2, 12, 10), 12, 10);
                        if (i != 0) {
                            String count = Integer.toString(PREVIEW_STACKS[i % 4]);
                            previewTypography.draw(graphics, count, x + 16 - previewTypography.width(count, 6, true), y + 9, 6, 0xFFF2F4F5, true);
                        }
                    }
                }
                case EFFECTS, KEYS, STATUS, TOTEMS, COORDINATES, RESOURCES,MEDIA,NEARBY,TARGET,SPEED,GPU,VITALS -> throw new AssertionError(widget);
            }
        } finally {
            KothLiquidGlass.end();
            pose.popMatrix();
        }
    }

    protected int previewWidth(KothHud.Widget widget) {
        if (dev.koth.hud.pill.PillHud.handles(widget)) return dev.koth.hud.pill.PillHud.width(widget, previewTypography, dev.koth.hud.pill.PillHud.preview(client));
        if(widget==KothHud.Widget.COORDINATES)return KothHud.coordinateWidth(previewTypography,138,74,-206);
        return widget == KothHud.Widget.STATUS ? KothHudCards.previewStatus().width(previewTypography) : widget.width;
    }

    protected int previewHeight(KothHud.Widget widget) {
        if (dev.koth.hud.pill.PillHud.handles(widget)) return dev.koth.hud.pill.PillHud.height(widget, dev.koth.hud.pill.PillHud.preview(client));
        if (widget == KothHud.Widget.MEDIA) return KothReferenceHud.previewMediaHeight(settings);
        return widget == KothHud.Widget.LYRICS ? KothReferenceHud.lyricsHeight() : widget.height;
    }

    /** Drawn on the preview: not hidden, and for the lyrics card, lyrics on and the Spotify card shown. */
    protected boolean previewShown(KothHud.Widget widget, KothHud.Placement position) {
        return !position.hidden && (dev.koth.hud.pill.PillHud.enabled() || !dev.koth.hud.pill.PillHud.pillOnly(widget)) && widget != KothHud.Widget.LYRICS; // lyrics are drawn inside the Spotify card
    }

    private boolean lyricsAttached() {
        return false; // the lyrics live inside the Spotify card
    }

    /** Unhooks the lyrics card from the Spotify card, keeping it exactly where it is now. */
    protected void detachLyrics(Box stage) {
        if (!lyricsAttached()) return;
        var position = settings.preferences.hud.get(KothHud.Widget.LYRICS);
        Box box = widgetBox(stage, KothHud.Widget.LYRICS, position);
        settings.preferences.lyricsAttached = false;
        var free = hudPosition(stage, KothHud.Widget.LYRICS, position.scale, box.x, box.y);
        position.x = free.x;
        position.y = free.y;
    }

    private boolean lyricsDetachedByDrag;

    protected Box widgetBox(Box stage, KothHud.Widget widget, KothHud.Placement position) {
        int w = previewWidth(widget), h = previewHeight(widget);
        // The HUD is laid out on the window at GUI scale 2 and 1080p size (KothUiScale): the preview uses the same frame.
        float hudUi=dev.koth.ui.KothUiScale.resolution();
        float previewScale=Math.min(stage.w/(client.getWindow().getFramebufferWidth()/2f/hudUi),stage.h/(client.getWindow().getFramebufferHeight()/2f/hudUi));
        float scale = Math.min(position.scale*previewScale, Math.min((stage.w - 12f) / w, (stage.h - 12f) / h));
        int width = Math.max(1, Math.round(w * scale)), height = Math.max(1, Math.round(h * scale));
        if (widget == KothHud.Widget.LYRICS && lyricsAttached()) {
            // Stuck under the Spotify card (above it when there is no room below), centred.
            Box media = widgetBox(stage, KothHud.Widget.MEDIA, settings.preferences.hud.get(KothHud.Widget.MEDIA));
            int gap = Math.max(2, Math.round(3 * scale));
            int below = media.bottom() + gap;
            int ay = below + height > stage.bottom() - 6 ? media.y - gap - height : below;
            return new Box(Math.clamp(media.x + (media.w - width) / 2, stage.x + 6, Math.max(stage.x + 6, stage.right() - 6 - width)),
                Math.clamp(ay, stage.y + 6, Math.max(stage.y + 6, stage.bottom() - 6 - height)), width, height);
        }
        int x = stage.x + 6 + Math.round(position.x * Math.max(0, stage.w - width - 12));
        int y = stage.y + 6 + Math.round(position.y * Math.max(0, stage.h - height - 12));
        return new Box(x, y, width, height);
    }

    protected KothHud.Placement hudPosition(Box stage, KothHud.Widget widget, float scale, double x, double y) {
        var candidate = new KothHud.Placement(0, 0);
        candidate.scale = Math.clamp(scale, .60f, 1.65f);
        Box box = widgetBox(stage, widget, candidate);
        candidate.x = (float)Math.clamp((x - stage.x - 6) / Math.max(1, stage.w - box.w - 12), 0, 1);
        candidate.y = (float)Math.clamp((y - stage.y - 6) / Math.max(1, stage.h - box.h - 12), 0, 1);
        return candidate;
    }

    protected double hudGuideX = Double.NaN, hudGuideY = Double.NaN;
    protected boolean hudOverlap;

    /** Free drag with magnetic guides (stage edges, stage centre, other widgets); overlaps show red. */
    protected void moveHud(Box stage, KothHud.Widget widget, double x, double y) {
        if (widget == KothHud.Widget.LYRICS && lyricsAttached()) {
            detachLyrics(stage);
            lyricsDetachedByDrag = true;
        }
        var position = settings.preferences.hud.get(widget);
        Box size = widgetBox(stage, widget, position);
        double oldX = hudGuideX, oldY = hudGuideY;
        hudGuideX = hudGuideY = Double.NaN;
        double localX = x - stage.x, localY = y - stage.y, bestX = 6, bestY = 6;
        List<Double> linesX = new ArrayList<>(List.of(6.0, stage.w / 2.0, stage.w - 6.0));
        List<Double> linesY = new ArrayList<>(List.of(6.0, stage.h / 2.0, stage.h - 6.0));
        for (var other : KothHud.Widget.values()) {
            var placement = settings.preferences.hud.get(other);
            if (other == widget || !previewShown(other, placement)) continue;
            if (widget == KothHud.Widget.MEDIA && other == KothHud.Widget.LYRICS && lyricsAttached()) continue;
            Box b = widgetBox(stage, other, placement);
            linesX.add((double)(b.x - stage.x)); linesX.add((double)(b.right() - stage.x)); linesX.add(b.x - stage.x + b.w / 2.0);
            linesY.add((double)(b.y - stage.y)); linesY.add((double)(b.bottom() - stage.y)); linesY.add(b.y - stage.y + b.h / 2.0);
        }
        double snappedX = localX, snappedY = localY;
        if (shiftHeld()) {
            // Shift: free placement, no guides and no grid.
            var free = hudPosition(stage, widget, position.scale, x, y);
            hudOverlap = !acceptHudBox(stage, widget, free);
            position.x = free.x;
            position.y = free.y;
            return;
        }
        for (double line : linesX) for (double anchor : new double[]{0, size.w / 2.0, size.w}) {
            double distance = Math.abs(localX + anchor - line);
            if (distance < bestX) { bestX = distance; snappedX = line - anchor; hudGuideX = line; }
        }
        for (double line : linesY) for (double anchor : new double[]{0, size.h / 2.0, size.h}) {
            double distance = Math.abs(localY + anchor - line);
            if (distance < bestY) { bestY = distance; snappedY = line - anchor; hudGuideY = line; }
        }
        if (settings.preferences.hudEditorGrid) {
            // Axes that no guide caught snap to the grid.
            int cell = hudGridCell(stage);
            if (Double.isNaN(hudGuideX)) snappedX = 6 + Math.round((localX - 6) / cell) * (double)cell;
            if (Double.isNaN(hudGuideY)) snappedY = 6 + Math.round((localY - 6) / cell) * (double)cell;
        }
        if (!Double.isNaN(hudGuideX) && hudGuideX != oldX || !Double.isNaN(hudGuideY) && hudGuideY != oldY) KothUiSounds.hover();
        var candidate = hudPosition(stage, widget, position.scale, stage.x + snappedX, stage.y + snappedY);
        hudOverlap = !acceptHudBox(stage, widget, candidate);
        position.x = candidate.x;
        position.y = candidate.y;
    }

    private boolean shiftHeld() {
        var window = client.getWindow();
        return window != null && (net.minecraft.client.util.InputUtil.isKeyPressed(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT)
            || net.minecraft.client.util.InputUtil.isKeyPressed(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT));
    }

    /** Ends a preview drag: a drop on another widget springs back to where the drag started. */
    protected void finishHudDrag() {
        if (hudDrag == null) return;
        if (hudOverlap) {
            var placement = settings.preferences.hud.get(hudDrag.widget);
            placement.x = hudDrag.startX;
            placement.y = hudDrag.startY;
            if (hudDrag.widget == KothHud.Widget.LYRICS && lyricsDetachedByDrag) settings.preferences.lyricsAttached = true;
            KothUiSounds.reject();
        } else {
            KothUiSounds.click();
            var placement = settings.preferences.hud.get(hudDrag.widget);
            float fromX = hudDrag.startX, fromY = hudDrag.startY, toX = placement.x, toY = placement.y;
            var widget = hudDrag.widget;
            if (fromX != toX || fromY != toY) remember("Move " + widget.title, "", "hud:" + widget,
                () -> { var p = settings.preferences.hud.get(widget); p.x = fromX; p.y = fromY; },
                () -> { var p = settings.preferences.hud.get(widget); p.x = toX; p.y = toY; });
        }
        hudOverlap = false;
        lyricsDetachedByDrag = false;
        hudGuideX = hudGuideY = Double.NaN;
        hudDrag = null;
    }

    // ---- HUD layouts: presets, your saved layouts and layout codes ---------------------------------------

    protected static final String SAVE_LAYOUT = "Save current layout", COPY_LAYOUT = "Copy layout code",
        PASTE_LAYOUT = "Paste layout code", DELETE_LAYOUT = "Delete a saved layout…";
    /** Built-in layouts only change which widgets show; your positions and sizes stay. */
    protected static final Map<String, Set<KothHud.Widget>> HUD_PRESETS = new LinkedHashMap<>();
    static {
        HUD_PRESETS.put("PvP Minimal", Set.of(KothHud.Widget.ARMOR, KothHud.Widget.TOTEMS, KothHud.Widget.EFFECTS,
            KothHud.Widget.TARGET, KothHud.Widget.VITALS, KothHud.Widget.FPS));
        var full = new HashSet<>(List.of(KothHud.Widget.values()));
        full.remove(KothHud.Widget.GPU);
        full.remove(KothHud.Widget.SPEED);
        HUD_PRESETS.put("SMP Full", Set.copyOf(full));
        HUD_PRESETS.put("Recording", Set.of(KothHud.Widget.KEYS, KothHud.Widget.ARMOR, KothHud.Widget.EFFECTS,
            KothHud.Widget.TOTEMS, KothHud.Widget.TARGET, KothHud.Widget.VITALS, KothHud.Widget.MEDIA));
    }

    protected void showHudLayouts(Box origin) {
        var options = new ArrayList<String>(HUD_PRESETS.keySet());
        options.addAll(settings.preferences.hudLayouts.keySet());
        options.add(SAVE_LAYOUT);
        options.add(COPY_LAYOUT);
        options.add(PASTE_LAYOUT);
        if (!settings.preferences.hudLayouts.isEmpty()) options.add(DELETE_LAYOUT);
        showPopup(origin, options, choice -> {
            switch (choice) {
                case SAVE_LAYOUT -> {
                    int n = 1;
                    while (settings.preferences.hudLayouts.containsKey("My layout " + n)) n++;
                    var saved = new LinkedHashMap<String, KothHud.Placement>();
                    settings.preferences.hud.forEach((widget, placement) -> saved.put(widget.name(), KothShareCodes.copy(placement)));
                    settings.preferences.hudLayouts.put("My layout " + n, saved);
                    settings.save();
                    settings.notices.add("hud-layout", "Saved as My layout " + n, true);
                }
                case COPY_LAYOUT -> {
                    client.keyboard.setClipboard(KothShareCodes.hud(settings.preferences));
                    settings.notices.add("hud-layout", "Layout code copied to the clipboard", true);
                }
                case PASTE_LAYOUT -> {
                    int[] opacity = {settings.preferences.hudOpacity};
                    boolean[] compact = {settings.preferences.compactHud};
                    var read = KothShareCodes.readHud(client.keyboard.getClipboard(), opacity, compact);
                    if (read == null) { settings.notices.add("hud-layout", "No layout code on the clipboard", false); return; }
                    applyHudLayout("Pasted layout", read, opacity[0], compact[0]);
                }
                case DELETE_LAYOUT -> showPopup(origin, List.copyOf(settings.preferences.hudLayouts.keySet()), name -> {
                    settings.preferences.hudLayouts.remove(name);
                    settings.save();
                    settings.notices.add("hud-layout", "Deleted " + name, true);
                });
                default -> {
                    var preset = HUD_PRESETS.get(choice);
                    var next = new java.util.EnumMap<KothHud.Widget, KothHud.Placement>(KothHud.Widget.class);
                    if (preset != null) {
                        for (var widget : KothHud.Widget.values()) {
                            var current = settings.preferences.hud.get(widget);
                            var placement = KothShareCodes.copy(current == null ? widget.defaultPlacement() : current);
                            placement.hidden = !preset.contains(widget);
                            next.put(widget, placement);
                        }
                    } else {
                        var saved = settings.preferences.hudLayouts.get(choice);
                        if (saved == null) return;
                        saved.forEach((name, placement) -> {
                            try { if (placement != null) next.put(KothHud.Widget.valueOf(name), KothShareCodes.copy(placement)); }
                            catch (IllegalArgumentException unknown) { /* a widget this version no longer has */ }
                        });
                    }
                    applyHudLayout(choice, next, settings.preferences.hudOpacity, settings.preferences.compactHud);
                }
            }
        });
    }

    /** Puts a whole layout in place (widgets it does not list keep theirs); Ctrl+Z puts the previous one back. */
    protected void applyHudLayout(String label, Map<KothHud.Widget, KothHud.Placement> layout, int opacity, boolean compact) {
        var prefs = settings.preferences;
        var before = new java.util.EnumMap<KothHud.Widget, KothHud.Placement>(KothHud.Widget.class);
        prefs.hud.forEach((widget, placement) -> before.put(widget, KothShareCodes.copy(placement)));
        int beforeOpacity = prefs.hudOpacity;
        boolean beforeCompact = prefs.compactHud;
        Runnable apply = () -> {
            layout.forEach((widget, placement) -> prefs.hud.put(widget, KothShareCodes.copy(placement)));
            prefs.hudOpacity = opacity;
            prefs.compactHud = compact;
        };
        apply.run();
        selectedHud = null;
        settings.save();
        remember("Layout " + label, "", "hud-layout", () -> {
            before.forEach((widget, placement) -> prefs.hud.put(widget, KothShareCodes.copy(placement)));
            prefs.hudOpacity = beforeOpacity;
            prefs.compactHud = beforeCompact;
        }, apply);
        settings.notices.add("hud-layout", label + " applied · Ctrl+Z undoes it", true);
        KothUiSounds.panelOpen();
    }

    protected void hudCorners(Box box, int length, int color) {
        fill(box.x, box.y, length, 1, color); fill(box.x, box.y, 1, length, color);
        fill(box.right() - length, box.y, length, 1, color); fill(box.right() - 1, box.y, 1, length, color);
        fill(box.x, box.bottom() - 1, length, 1, color); fill(box.x, box.bottom() - length, 1, length, color);
        fill(box.right() - length, box.bottom() - 1, length, 1, color); fill(box.right() - 1, box.bottom() - length, 1, length, color);
    }

    protected void resizeHud(Box stage, KothHud.Widget widget, float scale) {
        if (stage == null) return;
        var position = settings.preferences.hud.get(widget);
        Box box = widgetBox(stage, widget, position);
        var candidate = hudPosition(stage, widget, scale, box.x, box.y);
        if (position.hidden || acceptHudBox(stage, widget, candidate)) {
            position.x = candidate.x;
            position.y = candidate.y;
            position.scale = candidate.scale;
        }
        selectedHud = widget;
    }

    protected boolean acceptHudBox(Box stage, KothHud.Widget widget, KothHud.Placement candidate) {
        Box next = widgetBox(stage, widget, candidate);
        Box padded = new Box(next.x - 3, next.y - 3, next.w + 6, next.h + 6);
        for (var other : settings.preferences.hud.entrySet()) {
            if (widget == KothHud.Widget.MEDIA && other.getKey() == KothHud.Widget.LYRICS && lyricsAttached()) continue;
            if (other.getKey() == KothHud.Widget.NOTIFICATIONS || widget == KothHud.Widget.NOTIFICATIONS) continue; // notices may lie over anything
            if (other.getKey() != widget && previewShown(other.getKey(), other.getValue())
                && padded.overlaps(widgetBox(stage, other.getKey(), other.getValue()))) return false;
        }
        return true;
    }
}
