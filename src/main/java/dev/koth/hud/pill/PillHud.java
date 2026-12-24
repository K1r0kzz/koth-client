package dev.koth.hud.pill;

import com.google.gson.JsonPrimitive;
import dev.koth.config.KothSettings;
import dev.koth.hud.KothHud.Placement;
import dev.koth.hud.KothHud.Widget;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * Joins the pill elements to the HUD widgets: which widget draws which element, its live data (sampled once per
 * frame), its size and its place in the reference layout.
 */
public final class PillHud {
    private PillHud() {}

    public static final String PILL = "Pill", CLASSIC = "Classic";
    /** Names the two layouts are kept under in the saved HUD layouts when the style changes. */
    private static final String PILL_LAYOUT = "Pill HUD", CLASSIC_LAYOUT = "Classic HUD";
    /** The violet of the reference (module names, health bar, radar arrow), corrected for thin strokes. */
    public static final int VIOLET = 0xFF9041F7;

    /** Mirrors preferences.hudStyle; static because widgets build their default places without the settings. */
    private static boolean enabled = true;

    public static boolean enabled() { return enabled; }

    /** Widgets that only exist in the pill style. */
    public static boolean pillOnly(Widget widget) {
        return switch (widget) {
            case ISLAND, RADAR, KEYSTROKES, COOLDOWNS, NOTIFICATIONS, BOTS, PACKETS, TASKS, ZOOM, ESP -> true;
            default -> false;
        };
    }

    public static boolean handles(Widget widget) {
        return enabled && switch (widget) {
            case ISLAND, RADAR, KEYSTROKES, COOLDOWNS, NOTIFICATIONS, FPS, STATUS, NETWORK, MEDIA, INVENTORY, KEYS, COORDINATES, ARMOR,
                EFFECTS, STAFF, TARGET, BLOODHOUND, VANISH, BOTS, PACKETS, TASKS, ZOOM, ESP -> true;
            default -> false;
        };
    }

    // ---- style and layout -----------------------------------------------------------------------------------------

    /** On start: applies the saved style and, the first time, the reference layout (the old one is kept as a saved layout). */
    public static void load(KothSettings.Preferences prefs) {
        enabled = !CLASSIC.equals(prefs.hudStyle);
        addModuleCards(prefs);
        if (!enabled || prefs.pillLayoutVersion >= 1) return;
        prefs.pillLayoutVersion = 2;
        if (!prefs.hud.isEmpty()) keep(prefs, CLASSIC_LAYOUT);
        for (Widget widget : Widget.values()) prefs.hud.put(widget, defaultPlacement(widget));
        prefs.showHud = true;
        var list = prefs.modules.computeIfAbsent(dev.koth.hud.KothArrayList.NAME, ignored -> new KothSettings.ModuleState());
        list.enabled = true;
        list.explicitlySet = true;
        list.options.put("Anchor X", new JsonPrimitive(1.0));
        list.options.put("Anchor Y", new JsonPrimitive(0.0));
    }

    /**
     * Version 2 of the pill layout has cards for Stalker, Anti Vanish and the totem counter. Version 1 could not draw
     * them and kept them hidden, so they are shown once, at their default place; nothing else in the layout changes.
     */
    private static void addModuleCards(KothSettings.Preferences prefs) {
        if (prefs.pillLayoutVersion != 1) return;
        prefs.pillLayoutVersion = 2;
        if (enabled) for (Widget widget : MODULE_CARDS) prefs.hud.put(widget, defaultPlacement(widget));
        var saved = prefs.hudLayouts.get(PILL_LAYOUT);
        if (saved != null) for (Widget widget : MODULE_CARDS) saved.put(widget.name(), defaultPlacement(widget));
    }

    private static final List<Widget> MODULE_CARDS = List.of(Widget.BLOODHOUND, Widget.VANISH, Widget.TOTEMS);

    /** Whether a config's place for this widget counts: layouts older than the module cards hid them all. */
    public static boolean fromConfig(Widget widget, java.util.Map<Widget, Placement> layout) {
        return !enabled || layout.containsKey(Widget.BOTS) || !MODULE_CARDS.contains(widget);
    }

    /** Switches style; each style gets its own layout back. */
    public static void style(KothSettings.Preferences prefs, String style) {
        boolean pill = !CLASSIC.equals(style);
        if (pill == enabled) return;
        keep(prefs, enabled ? PILL_LAYOUT : CLASSIC_LAYOUT);
        enabled = pill;
        prefs.hudStyle = pill ? PILL : CLASSIC;
        var saved = prefs.hudLayouts.get(pill ? PILL_LAYOUT : CLASSIC_LAYOUT);
        for (Widget widget : Widget.values()) {
            Placement place = saved == null ? null : saved.get(widget.name());
            prefs.hud.put(widget, place == null ? widget.defaultPlacement() : copy(place));
        }
    }

    private static void keep(KothSettings.Preferences prefs, String name) {
        var layout = new LinkedHashMap<String, Placement>();
        prefs.hud.forEach((widget, place) -> layout.put(widget.name(), copy(place)));
        prefs.hudLayouts.put(name, layout);
    }

    private static Placement copy(Placement from) {
        var to = new Placement(from.x, from.y);
        to.scale = from.scale;
        to.hidden = from.hidden;
        return to;
    }

    /** Where each widget sits in the reference (left, top, width and height in screenshot pixels, 1915x1078). */
    public static Placement defaultPlacement(Widget widget) {
        Placement place = switch (widget) {
            case ISLAND -> at(841, 14, 212, 30);
            case FPS -> at(1117, 80, 218, 36);
            case STATUS -> at(799, 259, 272, 36);
            case NETWORK -> at(816, 314, 222, 36);
            case MEDIA -> at(797, 363, 320, 150);
            case RADAR -> at(1481, 139, 240, 240);
            case INVENTORY -> at(39, 426, 284, 148);
            case KEYS -> at(432, 513, 142, 70);
            case KEYSTROKES -> at(1407, 648, 122, 144);
            case COORDINATES -> at(1504, 978, 286, 36);
            case ARMOR -> at(268, 92, 114, 84);
            case EFFECTS -> at(8, 202, 186, 76);
            case STAFF -> at(552, 60, 186, 76);
            case COOLDOWNS -> at(516, 406, 186, 76);
            case TARGET -> at(825, 810, 204, 60);
            case NOTIFICATIONS -> at(782.5f, 20, 350, 52);
            case VANISH -> at(552, 150, 186, 88);
            case BLOODHOUND -> at(1407, 420, 264, 128);
            case TASKS -> at(1407, 815, 264, 94);
            case BOTS -> at(8, 630, 288, 120);
            case PACKETS -> at(600, 513, 208, 112);
            case ZOOM -> at(853, 660, 208, 68);
            case ESP -> at(8, 440, 236, 112);
            case TOTEMS -> at(867, 930, 182, 48);
            default -> new Placement(widget.startX, widget.startY);
        };
        place.hidden = !switch (widget) {
            case ISLAND, FPS, STATUS, NETWORK, MEDIA, RADAR, INVENTORY, KEYS, KEYSTROKES, COORDINATES, ARMOR, EFFECTS,
                STAFF, COOLDOWNS, TARGET, NOTIFICATIONS, BLOODHOUND, VANISH, BOTS, PACKETS, TASKS, ZOOM, ESP, TOTEMS -> true;
            default -> false;
        };
        return place;
    }

    private static Placement at(float x, float y, float w, float h) {
        // The HUD keeps an 8 px margin and stores places as a fraction of the room left inside it.
        return new Placement(Math.clamp((x - 8) / (1915 - w - 16), 0, 1), Math.clamp((y - 8) / (1078 - h - 16), 0, 1));
    }

    // ---- data -----------------------------------------------------------------------------------------------------

    /** Everything the elements show, sampled once per frame so that sizes and drawing agree. */
    public static final class Frame {
        PillIsland.Data island;
        PillStats.Fps fps;
        PillStats.Coords coords;
        PillInfo.Watermark watermark;
        PillInfo.Server server;
        PillMusic.Data music;
        PillTarget.Data target;
        PillRadar.Data radar;
        PillKeystrokes.Data keys;
        PillCards.Armor armor;
        List<PillCards.Effect> effects;
        List<PillCards.Staff> staff;
        List<PillCards.Cooldown> cooldowns;
        List<PillPanels.Bind> binds;
        ItemStack[] inventory;
        final EnumMap<PillModules.Card, List<PillModules.Row>> modules = new EnumMap<>(PillModules.Card.class);
        /** False while music / target hold sample data (shown only in the chat editor). */
        boolean hasMusic, hasTarget;
    }

    private static final PillModules.Card[] MODULES = PillModules.Card.values();

    private static PillModules.Card card(Widget widget) {
        return switch (widget) {
            case BLOODHOUND -> PillModules.Card.STALKER;
            case VANISH -> PillModules.Card.VANISH;
            case BOTS -> PillModules.Card.BOTS;
            case PACKETS -> PillModules.Card.PACKETS;
            case ZOOM -> PillModules.Card.ZOOM;
            case ESP -> PillModules.Card.ESP;
            default -> PillModules.Card.TASKS;
        };
    }

    private static List<PillModules.Row> rows(Frame f, Widget widget) { return f.modules.getOrDefault(card(widget), List.of()); }

    private static final Frame LIVE = new Frame();
    private static Frame preview;

    public static Frame live(MinecraftClient mc, boolean motion, boolean music) {
        if (music) PillLyrics.update(motion);
        PillRadar.northUp = true;
        Frame f = LIVE;
        f.island = PillIsland.sample(mc);
        f.fps = PillStats.sampleFps(mc);
        f.coords = PillStats.sampleCoords(mc);
        f.watermark = PillInfo.watermark(mc);
        f.server = PillInfo.server(mc);
        f.music = PillMusic.sample();
        f.hasMusic = f.music != null;
        if (!f.hasMusic) f.music = PillMusic.preview();
        f.target = PillTarget.sample(mc);
        f.hasTarget = f.target != null;
        if (!f.hasTarget) f.target = PillTarget.preview(mc);
        f.radar = PillRadar.sample(mc);
        f.keys = PillKeystrokes.sample(mc);
        f.armor = PillCards.armor(mc);
        f.effects = PillCards.effects(mc);
        f.staff = PillCards.staff(mc);
        f.cooldowns = PillCards.cooldowns(mc);
        f.binds = PillPanels.keybinds();
        f.inventory = PillPanels.inventory(mc, f.inventory);
        for (var card : MODULES) f.modules.put(card, PillModules.rows(card, mc));
        return f;
    }

    public static Frame preview(MinecraftClient mc) {
        if (preview == null) {
            Frame f = new Frame();
            f.island = PillIsland.preview();
            f.fps = PillStats.previewFps();
            f.coords = PillStats.previewCoords();
            f.watermark = PillInfo.previewWatermark();
            f.server = PillInfo.previewServer();
            f.music = PillMusic.preview();
            f.target = PillTarget.preview(mc);
            f.keys = PillKeystrokes.preview();
            f.armor = PillCards.armorPreview();
            f.effects = PillCards.effectsPreview();
            f.staff = PillCards.staffPreview();
            f.cooldowns = PillCards.cooldownsPreview();
            f.binds = PillPanels.keybindsPreview();
            f.inventory = PillPanels.inventoryPreview();
            for (var card : MODULES) f.modules.put(card, PillModules.preview(card));
            preview = f;
        }
        preview.target = PillTarget.preview(mc);
        preview.radar = PillRadar.preview();
        return preview;
    }

    /** Nothing to show in game (the editor still shows the widget so it can be placed). */
    public static boolean empty(Widget widget) {
        Frame f = LIVE;
        return switch (widget) {
            case MEDIA -> !f.hasMusic;
            case NOTIFICATIONS -> true; // the notices draw themselves; this is their handle in the editor
            case TARGET -> !f.hasTarget;
            case ARMOR -> f.armor == null || f.armor.empty();
            case EFFECTS -> f.effects == null || f.effects.isEmpty();
            case STAFF -> f.staff == null || f.staff.isEmpty();
            case COOLDOWNS -> f.cooldowns == null || f.cooldowns.isEmpty();
            case KEYS -> f.binds == null || f.binds.isEmpty();
            case BLOODHOUND, VANISH, BOTS, PACKETS, TASKS, ZOOM, ESP -> rows(f, widget).isEmpty();
            default -> false;
        };
    }

    public static Frame live() { return LIVE; }

    // ---- size and drawing -----------------------------------------------------------------------------------------

    public static int width(Widget widget, KothTypography type, Frame f) {
        return switch (widget) {
            case ISLAND -> PillIsland.width(type, f.island);
            case FPS -> PillStats.fpsWidth(type, f.fps);
            case STATUS -> PillInfo.watermarkWidth(type, f.watermark);
            case NETWORK -> PillInfo.serverWidth(type, f.server);
            case MEDIA -> PillMusic.width();
            case RADAR -> PillRadar.width(type);
            case INVENTORY -> PillPanels.inventoryWidth(type);
            case KEYS -> PillPanels.keybindsWidth(type, f.binds);
            case KEYSTROKES -> PillKeystrokes.width(type);
            case COORDINATES -> PillStats.coordsWidth(type, f.coords);
            case ARMOR -> PillCards.armorWidth(type, f.armor);
            case EFFECTS -> PillCards.effectsWidth(type, f.effects);
            case STAFF -> PillCards.staffWidth(type, f.staff);
            case COOLDOWNS -> PillCards.cooldownsWidth(type, f.cooldowns);
            case TARGET -> PillTarget.width(type, f.target);
            case NOTIFICATIONS -> PillToast.MIN_WIDTH;
            case BLOODHOUND, VANISH, BOTS, PACKETS, TASKS, ZOOM, ESP -> PillModules.width(card(widget), type, rows(f, widget));
            default -> widget.width;
        };
    }

    public static int height(Widget widget, Frame f) {
        return switch (widget) {
            case ISLAND -> PillIsland.height(f.island);
            case FPS -> PillStats.fpsHeight();
            case STATUS -> PillInfo.watermarkHeight();
            case NETWORK -> PillInfo.serverHeight();
            case MEDIA -> PillMusic.height();
            case RADAR -> PillRadar.height();
            case INVENTORY -> PillPanels.inventoryHeight();
            case KEYS -> PillPanels.keybindsHeight(f.binds);
            case KEYSTROKES -> PillKeystrokes.height();
            case COORDINATES -> PillStats.coordsHeight();
            case ARMOR -> PillCards.armorHeight(f.armor);
            case EFFECTS -> PillCards.effectsHeight(f.effects);
            case STAFF -> PillCards.staffHeight(f.staff);
            case COOLDOWNS -> PillCards.cooldownsHeight(f.cooldowns);
            case TARGET -> PillTarget.height(f.target);
            case NOTIFICATIONS -> PillToast.HEIGHT;
            case BLOODHOUND, VANISH, BOTS, PACKETS, TASKS, ZOOM, ESP -> PillModules.height(rows(f, widget));
            default -> widget.height;
        };
    }

    public static void draw(DrawContext g, KothPaint paint, KothTypography type, MinecraftClient mc, Widget widget, Frame f, boolean motion) {
        int accent = VIOLET;
        switch (widget) {
            case ISLAND -> PillIsland.draw(g, paint, type, accent, f.island);
            case FPS -> PillStats.drawFps(g, paint, type, accent, f.fps);
            case STATUS -> PillInfo.drawWatermark(g, paint, type, accent, f.watermark);
            case NETWORK -> PillInfo.drawServer(g, paint, type, accent, f.server);
            case MEDIA -> PillMusic.draw(g, paint, type, accent, f.music);
            case RADAR -> PillRadar.draw(g, paint, type, accent, f.radar);
            case INVENTORY -> PillPanels.drawInventory(g, paint, type, accent, mc, f.inventory);
            case KEYS -> PillPanels.drawKeybinds(g, paint, type, accent, f.binds);
            case KEYSTROKES -> PillKeystrokes.draw(g, paint, type, accent, f.keys);
            case COORDINATES -> PillStats.drawCoords(g, paint, type, accent, f.coords);
            case ARMOR -> PillCards.drawArmor(g, paint, type, accent, f.armor);
            case EFFECTS -> PillCards.drawEffects(g, paint, type, accent, f.effects);
            case STAFF -> PillCards.drawStaff(g, paint, type, accent, f.staff);
            case COOLDOWNS -> PillCards.drawCooldowns(g, paint, type, accent, f.cooldowns);
            case TARGET -> PillTarget.draw(g, paint, type, accent, f.target, motion);
            case NOTIFICATIONS -> PillToast.draw(g, paint, type, accent, "Notifications", "They appear here", PillToast.now(), 1);
            case BLOODHOUND, VANISH, BOTS, PACKETS, TASKS, ZOOM, ESP -> PillModules.draw(g, paint, type, accent, card(widget), rows(f, widget));
            default -> throw new AssertionError(widget);
        }
    }
}
