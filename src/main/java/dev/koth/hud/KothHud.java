package dev.koth.hud;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import dev.koth.hud.pill.PillHotbar;
import dev.koth.hud.pill.PillHud;
import dev.koth.hud.pill.PillMusic;
import dev.koth.hud.pill.PillStats;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

public final class KothHud implements AutoCloseable {
    public enum Widget {
        EFFECTS("Potions", 80, KothHudCards.effectsHeight(3), .44f, .73f),
        FPS("Frame rate", 48, 15, .77f, .19f),
        ARMOR("Armor", 84, 24, .72f, .99f),
        INVENTORY("Inventory", 164, 58, .84f, 1f),
        KEYS("Keybinds", KothHudCards.CARD_WIDTH, KothHudCards.height(3), .89f, .87f),
        STATUS("Status", KothHudCards.STATUS_WIDTH, KothHudCards.STATUS_HEIGHT, .5f, .123f),
        TOTEMS("Totems", 91, 24, .49f, .30f),
        COORDINATES("Coordinates", 176, 20, .5f, .071f),
        RESOURCES("Resources", 148, 25, .13f, .49f),
        MEDIA("Spotify",160,54,.5f,.192f),
        NEARBY("Nearby players",120,92,.0054f,.373f),
        TARGET("Target",120,32,.5f,.45f),
        SPEED("Speed",60,28,.39f,.67f),
        GPU("GPU Usage",80,32,.84f,0f),
        VITALS("Status bars",274,34,.5f,.93f),
        NETWORK("Connection",98,30,.02f,.02f),
        LYRICS("Lyrics",160,44,.5f,.34f),
        BLOODHOUND("Stalker",DonutHud.STALKER_W,DonutHud.STALKER_H,0f,.70f),
        STAFF("Staff online",DonutHud.LIST_W,DonutHud.listHeight(2),1f,.30f),
        VANISH("Anti Vanish",DonutHud.LIST_W,DonutHud.listHeight(1),1f,.52f),
        ISLAND("Island",106,15,.5f,0f),
        RADAR("Radar",120,120,.9f,.15f),
        KEYSTROKES("Keystrokes",61,72,.8f,.65f),
        COOLDOWNS("Cooldowns",93,38,.3f,.4f),
        NOTIFICATIONS("Notifications",175,26,.5f,.012f),
        BOTS("Bots",144,57,0f,.6f),
        PACKETS("Blink & Fake Lag",104,56,.35f,.5f),
        TASKS("Tasks",132,47,.8f,.8f),
        ZOOM("Zoom & Freelook",104,34,.5f,.62f),
        ESP("ESP",118,56,0f,.42f);

        public final String title;
        public final int width, height;
        public final float startX, startY;

        Widget(String title, int width, int height, float x, float y) {
            this.title = title;
            this.width = width;
            this.height = height;
            this.startX = x;
            this.startY = y;
        }

        public Placement defaultPlacement() {
            if (PillHud.enabled()) return PillHud.defaultPlacement(this);
            var placement = new Placement(startX, startY);
            placement.hidden = this == FPS || this == KEYS || this == TOTEMS || this == RESOURCES || this == NETWORK;
            placement.scale=this==INVENTORY?.65f:this==ARMOR?.9f:this==STATUS?1.35f:this==COORDINATES?1.25f:1f;
            return placement;
        }
    }

    public static final class Placement {
        public float x, y, scale = 1f;
        public boolean hidden;
        public Placement(float x, float y) { this.x = x; this.y = y; }
    }

    private record Bounds(float x, float y, float w, float h) {
        public boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }

        public boolean intersects(Bounds other) {
            return x < other.x + other.w + 3 && x + w + 3 > other.x
                && y < other.y + other.h + 3 && y + h + 3 > other.y;
        }
    }

    private static final EquipmentSlot[] ARMOR = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final Widget[] WIDGETS = Widget.values();
    private static final class Resources {
        public static final Item[] ITEMS = { Items.GOLDEN_APPLE, Items.TOTEM_OF_UNDYING, Items.END_CRYSTAL, Items.EXPERIENCE_BOTTLE };
        public static final ItemStack[] ICONS = Arrays.stream(ITEMS).map(Item::getDefaultStack).toArray(ItemStack[]::new);
    }

    private final KothSettings settings;
    private final KothReferenceHud reference;
    private final EnumMap<Widget, Bounds> bounds = new EnumMap<>(Widget.class);
    private final EnumMap<Widget, Long> appeared = new EnumMap<>(Widget.class);
    private final int[] resourceCounts = new int[4];
    private record EditorControl(Bounds box, Runnable action) {}
    private final List<EditorControl> controls = new ArrayList<>();
    private Bounds editorArea;
    private boolean editorOpen;
    private long editorChanged;
    private Widget grabbed;
    private double offsetX, offsetY;
    // Chat editor state: drag start (to revert an overlapping drop), snap guides, smoothed positions.
    private Placement dragStart;
    private boolean dragOverlap;
    private float guideX = Float.NaN, guideY = Float.NaN;
    private static boolean snapping = true;
    private double mouseX = -1, mouseY = -1;
    private final EnumMap<Widget, float[]> shown = new EnumMap<>(Widget.class);
    private long lastFrame;
    /** Per-frame share of the way a live value moves to its new reading (1 with motion off). */
    private float valueFollow = 1;
    /** Totem counter: last count, the count it changed from, when, and whether it went down (a pop). */
    private int totemLast = -1, totemFrom;
    private long totemChanged;
    private boolean totemPopped;
    /** Armor durability as drawn (0..1 per worn piece), gliding to the real value. */
    private float[] armorShown = new float[0];
    private int width, height;
    private KothPaint paint;
    private KothTypography type;
    private List<KothHudCards.Entry> effects = List.of();
    private List<KothHudCards.Entry> keys = List.of();
    private List<ItemStack> equippedArmor = List.of();
    private KothHudCards.Status status = KothHudCards.previewStatus();
    private long clockSecond = Long.MIN_VALUE;
    private String localTime;
    private String statusPerformance="";
    private int shownFps = -1;
    private String fpsLabel = "";

    public KothHud(KothSettings settings) {
        this.settings = settings;
        reference=new KothReferenceHud(settings);
    }

    public void register() {
        for(var layer:List.of(VanillaHudElements.ARMOR_BAR,VanillaHudElements.HEALTH_BAR,VanillaHudElements.FOOD_BAR,VanillaHudElements.INFO_BAR,VanillaHudElements.EXPERIENCE_LEVEL))
            HudElementRegistry.replaceElement(layer,original->(g,t)->{if(KothCapture.publicPass()||!settings.preferences.showHud||placement(Widget.VITALS).hidden)original.render(g,t);});

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PillHotbar.enabled = PillHud.enabled() && settings.preferences.showHud
                && KothRuntimeModules.flag(KothRuntimeModules.SHOW_HUD, "Hotbar", true);
            PillStats.tick(client);
            reference.tick(client);
            updateCards(client);
            updateResources(client);
            if (client.player != null && settings.preferences.showHud && !placement(Widget.STATUS).hidden) {
                updateStatus(client);
            }
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.of("kothclient", "widgets"), (graphics, tick) -> {
                if (!dev.koth.render.KothAwt.images() || KothCapture.publicPass()) return;
                render(graphics);
            });

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof ChatScreen)) return;
            if (!KothRuntimeModules.flag(KothRuntimeModules.SHOW_HUD, "Drag Editor", true)) return;
            ScreenEvents.afterRender(screen).register((ignored, g, mx, my, delta) -> { mouseX = mx; mouseY = my; });
            ScreenMouseEvents.allowMouseClick(screen).register((ignored, click) -> {
                if (click.button() == 1 && settings.preferences.showHud && !overEditor(click.x(), click.y())) {
                    Widget target = at(click.x(), click.y());
                    if (target == null) return true;
                    toggleWidget(target);
                    settings.save();
                    KothUiSounds.toggle("HUD", false);
                    return false;
                }
                if (click.button() != 0) return true;
                for (EditorControl control : controls) {
                    if (control.box.contains(click.x(), click.y())) {
                        control.action.run();
                        return false;
                    }
                }
                if (overEditor(click.x(), click.y())) return false;
                if (!settings.preferences.showHud) return true;
                grabbed = at(click.x(), click.y());
                if (grabbed == null) return true;
                Bounds box = bounds.get(grabbed);
                if (grabbed == Widget.MEDIA && PillHud.enabled() && musicClick((click.x() - box.x) / (box.w / PillMusic.width()), (click.y() - box.y) / (box.h / PillMusic.height()))) { grabbed = null; return false; }
                if(grabbed==Widget.MEDIA && !PillHud.enabled() && reference.mediaClick((click.x()-box.x)/(box.w/Widget.MEDIA.width),(click.y()-box.y)/(box.w/Widget.MEDIA.width))){grabbed=null;return false;}
                if (lyricsAttached(grabbed)) {
                    // Dragging the lyrics unhooks them from the Spotify card; they stay where they are.
                    settings.preferences.lyricsAttached = false;
                    var lyrics = placement(Widget.LYRICS);
                    lyrics.x = travelX(box.w) == 0 ? 0 : (box.x - edge()) / travelX(box.w);
                    lyrics.y = travelY(box.h) == 0 ? 0 : (box.y - edge()) / travelY(box.h);
                }
                offsetX = click.x() - box.x;
                offsetY = click.y() - box.y;
                var start = placement(grabbed);
                dragStart = new Placement(start.x, start.y);
                dragStart.scale = start.scale;
                dragOverlap = false;
                KothUiSounds.panelOpen();
                return false;
            });
            ScreenMouseEvents.allowMouseDrag(screen).register((ignored, click, dx, dy) -> {
                if (grabbed == null || click.button() != 0) return true;
                move(grabbed, click.x() - offsetX, click.y() - offsetY);
                return false;
            });
            ScreenMouseEvents.allowMouseRelease(screen).register((ignored, click) -> {
                if (grabbed == null || click.button() != 0) return true;
                finishDrag();
                return false;
            });
            ScreenMouseEvents.allowMouseScroll(screen).register((ignored, x, y, horizontal, vertical) -> {
                if (overEditor(x, y)) return false;
                Widget widget = settings.preferences.showHud ? at(x, y) : null;
                if (widget == null || vertical == 0) return true;
                Bounds box = bounds.get(widget);
                if (widget == Widget.MEDIA && !PillHud.enabled() && reference.mediaScroll((x - box.x) / (box.w / Widget.MEDIA.width),
                    (y - box.y) / (box.h / Widget.MEDIA.height), vertical)) return false;
                if (widget == Widget.MEDIA && PillHud.enabled() && PillMusic.sample() != null
                    && PillMusic.scroll((x - box.x) / (box.w / PillMusic.width()), (y - box.y) / (box.h / PillMusic.height()), vertical)) return false;
                float requested = placement(widget).scale + (float)Math.copySign(.08, vertical);
                float ratio = scale(widget, requested) * contentWidth(widget) / box.w;
                boolean changed = place(widget, x - (x - box.x) * ratio, y - (y - box.y) * ratio, requested)
                    || place(widget, box.x, box.y, requested);
                if (changed && grabbed == null) settings.save();
                return false;
            });
            ScreenEvents.remove(screen).register(ignored -> {
                finishDrag();
                controls.clear();
                editorArea = null;
                editorOpen = false;
            });
        });
    }

    private boolean overEditor(double x, double y) {
        return editorArea != null && editorArea.contains(x, y);
    }

    /**
     * Free drag with magnetic guides: the widget's left, centre and right (top, middle, bottom) snap to the
     * screen edges, the screen centre and the edges of the other widgets. Overlaps are allowed while
     * dragging (shown in red) and the widget springs back to where it started if it is dropped on one.
     */
    private void move(Widget widget, double x, double y) {
        if (bounds.get(widget) == null) return;
        float size = scale(widget, placement(widget).scale);
        float w = contentWidth(widget) * size, h = contentHeight(widget) * size;
        float oldX = guideX, oldY = guideY;
        guideX = guideY = Float.NaN;
        if (snapping) {
            float threshold = 5;
            List<Float> linesX = new ArrayList<>(List.of(edge(), width / 2f, width - edge()));
            List<Float> linesY = new ArrayList<>(List.of(edge(), height / 2f, height - edge()));
            for (var entry : bounds.entrySet()) {
                if (entry.getKey() == widget) continue;
                Bounds b = entry.getValue();
                linesX.add(b.x); linesX.add(b.x + b.w); linesX.add(b.x + b.w / 2);
                linesY.add(b.y); linesY.add(b.y + b.h); linesY.add(b.y + b.h / 2);
            }
            float bestX = threshold, bestY = threshold;
            double snappedX = x, snappedY = y;
            for (float line : linesX) for (float anchor : new float[]{0, w / 2, w}) {
                float distance = (float)Math.abs(x + anchor - line);
                if (distance < bestX) { bestX = distance; snappedX = line - anchor; guideX = line; }
            }
            for (float line : linesY) for (float anchor : new float[]{0, h / 2, h}) {
                float distance = (float)Math.abs(y + anchor - line);
                if (distance < bestY) { bestY = distance; snappedY = line - anchor; guideY = line; }
            }
            x = snappedX;
            y = snappedY;
            boolean newGuide = !Float.isNaN(guideX) && guideX != oldX || !Float.isNaN(guideY) && guideY != oldY;
            if (newGuide) KothUiSounds.hover();
        }
        float left = (float)Math.clamp(x, edge(), edge() + travelX(w));
        float top = (float)Math.clamp(y, edge(), edge() + travelY(h));
        Bounds next = new Bounds(left, top, w, h);
        dragOverlap = false;
        for (var entry : bounds.entrySet()) {
            if (entry.getKey() != widget && !mayOverlap(widget, entry.getKey()) && next.intersects(entry.getValue())) { dragOverlap = true; break; }
        }
        Placement p = placement(widget);
        p.x = travelX(w) == 0 ? 0 : (left - edge()) / travelX(w);
        p.y = storedY(widget, size, h, top);
        bounds.put(widget, next);
    }

    private void finishDrag() {
        if (grabbed == null) return;
        if (dragOverlap && dragStart != null) {
            Placement p = placement(grabbed);
            p.x = dragStart.x;
            p.y = dragStart.y;
            KothUiSounds.reject();
        } else {
            KothUiSounds.click();
        }
        grabbed = null;
        dragStart = null;
        dragOverlap = false;
        guideX = guideY = Float.NaN;
        settings.save();
    }

    private Placement placement(Widget widget) { return settings.preferences.hud.get(widget); }

    private float scale(Widget widget, float requested) {
        float fit = Math.min((width-edge()*2) / contentWidth(widget), (height-edge()*2) / contentHeight(widget));
        // Same size on screen at every GUI scale, growing with the window (KothUiScale).
        float referenceScale=dev.koth.ui.KothUiScale.gui();
        return Math.min(Math.max(.05f, fit), Math.clamp(requested, .60f, 1.65f)*referenceScale);
    }

    private int contentWidth(Widget widget) {
        if (type != null && PillHud.handles(widget)) return PillHud.width(widget, type, PillHud.live());
        return switch (widget) {
            case STATUS -> type == null ? widget.width : status.width(type);
            case COORDINATES -> {
                var player=MinecraftClient.getInstance().player;
                yield type==null || player==null ? widget.width : coordinateWidth(type,player.getBlockX(),player.getBlockY(),player.getBlockZ());
            }
            case ARMOR -> equippedArmor.isEmpty() ? 52 : 8 + equippedArmor.size() * 19;
            default -> widget.width;
        };
    }

    private int contentHeight(Widget widget) {
        if (type != null && PillHud.handles(widget)) return PillHud.height(widget, PillHud.live());
        return switch (widget) {
            case LYRICS -> KothReferenceHud.lyricsHeight();
            case MEDIA -> reference.mediaHeight(false);
            case EFFECTS -> KothHudCards.effectsHeight(effects.size());
            case KEYS -> KothHudCards.height(keys.size());
            case BLOODHOUND, STAFF, VANISH -> DonutHud.height(widget);
            default -> widget.height;
        };
    }

    private Bounds box(Widget widget) {
        Placement p = placement(widget);
        float size = scale(widget, p.scale);
        float w = contentWidth(widget) * size, h = contentHeight(widget) * size;
        if (lyricsAttached(widget)) {
            // Lyrics stuck to the Spotify card: centred under it, or above it when there is no room below.
            Bounds media = bounds.containsKey(Widget.MEDIA) && grabbed == Widget.MEDIA ? bounds.get(Widget.MEDIA) : box(Widget.MEDIA);
            float gap = 3 * size;
            float y = media.y + media.h + gap;
            if (y + h > height - edge()) y = media.y - gap - h;
            return new Bounds(Math.clamp(media.x + (media.w - w) / 2, edge(), edge() + travelX(w)),
                Math.clamp(y, edge(), edge() + travelY(h)), w, h);
        }
        return new Bounds(edge() + Math.clamp(p.x, 0f, 1f) * travelX(w),
            edge() + Math.min(Math.clamp(p.y, 0f, 1f) * travelY(restingHeight(widget, size, h)), travelY(h)), w, h);
    }

    private float edge(){return 8f*Math.max(1,width)/MinecraftClient.getInstance().getWindow().getFramebufferWidth()*dev.koth.ui.KothUiScale.resolution();}
    /** Notices come and go over everything else (the island by default), so they never block a widget or are blocked. */
    private static boolean mayOverlap(Widget a, Widget b) { return a == Widget.NOTIFICATIONS || b == Widget.NOTIFICATIONS; }
    /** The height a place is stored for: without its lyrics for the music card, so it grows downwards from a fixed top. */
    private static float restingHeight(Widget widget, float size, float h) {
        return widget == Widget.MEDIA && PillHud.enabled() ? PillMusic.HEIGHT * size : h;
    }
    private float storedY(Widget widget, float size, float h, float top) {
        float travel = travelY(restingHeight(widget, size, h));
        return travel == 0 ? 0 : Math.clamp((top - edge()) / travel, 0, 1);
    }
    private float travelX(float w) { return Math.max(0, width - w - edge()*2); }
    private float travelY(float h) { return Math.max(0, height - h - edge()*2); }

    private Widget at(double x, double y) {
        for (Widget widget : WIDGETS) {
            Bounds box = bounds.get(widget);
            if (box != null && box.contains(x, y)) return widget;
        }
        return null;
    }

    private boolean place(Widget widget, double x, double y, float requestedScale) {
        float requested = Math.clamp(requestedScale, .60f, 1.65f);
        float size = scale(widget, requested);
        float w = contentWidth(widget) * size, h = contentHeight(widget) * size;
        float left = (float)Math.clamp(x, edge(), edge() + travelX(w));
        float top = (float)Math.clamp(y, edge(), edge() + travelY(h));
        Bounds next = new Bounds(left, top, w, h);
        for (var entry : bounds.entrySet()) {
            // Attached lyrics move with the Spotify card, so they never block it.
            if (widget == Widget.MEDIA && entry.getKey() == Widget.LYRICS && lyricsAttached(Widget.LYRICS)) continue;
            if (entry.getKey() != widget && !mayOverlap(widget, entry.getKey()) && next.intersects(entry.getValue())) return false;
        }
        Placement p = placement(widget);
        p.x = travelX(w) == 0 ? 0 : (left - edge()) / travelX(w);
        p.y = storedY(widget, size, h, top);
        p.scale = requested;
        bounds.put(widget, next);
        return true;
    }

    private void render(DrawContext graphics) {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.player == null) {
            bounds.clear();
            return;
        }
        width = graphics.getScaledWindowWidth();
        height = graphics.getScaledWindowHeight();
        boolean chat = client.currentScreen instanceof ChatScreen;
        boolean editing = chat && KothRuntimeModules.flag(KothRuntimeModules.SHOW_HUD, "Drag Editor", true);
        if (!chat && client.currentScreen != null) { bounds.clear(); return; }
        if (paint == null) {
            paint = new KothPaint(client.getTextureManager(), 3).atlased();
            type = new KothTypography(client.getTextureManager(), 3).atlased();
        }
        paint.beginFrame();
        type.family(settings.preferences.uiFont);
        type.beginFrame();
        if(settings.preferences.showHud||settings.notices.pending())KothLiquidGlass.begin();
        if (PillHud.enabled() && settings.preferences.showHud) PillHud.live(client, settings.preferences.motion, !placement(Widget.MEDIA).hidden);
        float notificationFloor=Float.POSITIVE_INFINITY;
        if(settings.preferences.showHud&&!placement(Widget.INVENTORY).hidden){
            Bounds inventory=box(Widget.INVENTORY);
            if(inventory.x+inventory.w>width*.8f&&inventory.y>height*.5f)notificationFloor=inventory.y*client.getWindow().getFramebufferWidth()/width-8;
        }
        // The pill toast sits over the top island, so it is drawn after the widgets.
        boolean toastLast = PillHud.enabled();
        if (!toastLast || !settings.preferences.showHud) settings.notices.draw(graphics,notificationFloor);
        if (!settings.preferences.showHud) {
            bounds.clear();
            appeared.clear();
            if (editing) drawEditor(graphics, client);
            KothLiquidGlass.end();
            return;
        }
        long frameNow = System.nanoTime();
        float frameSeconds = lastFrame == 0 ? 1 : Math.min(.1f, (frameNow - lastFrame) / 1e9f);
        lastFrame = frameNow;
        // Spring toward the target: fast enough to feel direct, soft enough to glide on release.
        float follow = settings.preferences.motion ? 1 - (float)Math.exp(-frameSeconds * 26) : 1;
        valueFollow = settings.preferences.motion ? 1 - (float)Math.exp(-frameSeconds * 12) : 1;
        if (editing) drawGuides(graphics);
        for (Widget widget : WIDGETS) {
            if (placement(widget).hidden || !available(widget) || !editing && emptyInGame(widget)
                    || !editing && widget == Widget.COORDINATES && dev.koth.module.KothStreamer.hideCoordinates()) {
                bounds.remove(widget);
                appeared.remove(widget);
                shown.remove(widget);
                continue;
            }
            Bounds box = grabbed == widget && bounds.get(widget) != null ? bounds.get(widget) : box(widget);
            bounds.put(widget, box);
            float[] at = shown.computeIfAbsent(widget, ignored -> new float[]{box.x, box.y});
            at[0] += (box.x - at[0]) * follow;
            at[1] += (box.y - at[1]) * follow;
            if (Math.abs(box.x - at[0]) < .05f) at[0] = box.x;
            if (Math.abs(box.y - at[1]) < .05f) at[1] = box.y;
            graphics.createNewRootLayer();
            var pose = graphics.getMatrices();
            pose.pushMatrix();
            try {
                long now=System.nanoTime();
                long start=appeared.computeIfAbsent(widget,ignored->now);
                float age=settings.preferences.motion ? Math.clamp((now-start)/260_000_000f,0,1) : 1;
                float remaining=(float)Math.pow(1-age,4);
                pose.translate(at[0], at[1]+4*remaining);
                float widgetScale = box.w / contentWidth(widget);
                float settle=1-.025f*remaining;
                pose.scale(widgetScale*settle, widgetScale*settle);
                if (widget == Widget.MEDIA) reference.mediaHover(chat ? (mouseX - box.x) / (box.w / Widget.MEDIA.width) : -1,
                    chat ? (mouseY - box.y) / (box.h / Widget.MEDIA.height) : -1);
                if (widget == Widget.MEDIA && PillHud.enabled()) PillMusic.hover(chat ? (mouseX - box.x) / widgetScale : -1, chat ? (mouseY - box.y) / widgetScale : -1);
                draw(graphics, client, widget, editing && grabbed == widget);
            } finally {
                pose.popMatrix();
            }
        }
        if (toastLast) settings.notices.draw(graphics, notificationFloor);
        if (editing) {
            drawOutlines(graphics);
            drawEditor(graphics, client);
        }
        KothLiquidGlass.end();
    }

    /** Faint centre cross while dragging, plus the accent guide the widget is snapped to. */
    private void drawGuides(DrawContext g) {
        if (grabbed == null) return;
        int accent = settings.accent();
        int cx = width / 2, cy = height / 2;
        g.fill(cx, 0, cx + 1, height, 0x14FFFFFF);
        g.fill(0, cy, width, cy + 1, 0x14FFFFFF);
        if (!Float.isNaN(guideX)) { int gx = Math.round(guideX); g.fill(gx, 0, gx + 1, height, 0xB0000000 | accent & 0xFFFFFF); }
        if (!Float.isNaN(guideY)) { int gy = Math.round(guideY); g.fill(0, gy, width, gy + 1, 0xB0000000 | accent & 0xFFFFFF); }
    }

    /** Hover and selection frames: corner brackets, plus a name tag with the widget's size. */
    private void drawOutlines(DrawContext g) {
        int accent = settings.accent() | 0xFF000000;
        Widget hover = grabbed != null ? grabbed : overEditor(mouseX, mouseY) ? null : at(mouseX, mouseY);
        for (var entry : bounds.entrySet()) {
            float[] at = shown.get(entry.getKey());
            if (at == null) continue;
            Bounds b = entry.getValue();
            int x = Math.round(at[0]) - 2, y = Math.round(at[1]) - 2, w = Math.round(b.w) + 4, h = Math.round(b.h) + 4;
            boolean active = entry.getKey() == hover;
            int color = active ? (entry.getKey() == grabbed && dragOverlap ? 0xFFFF6B7A : accent) : 0x2EFFFFFF;
            corners(g, x, y, w, h, active ? 6 : 4, color);
            if (!active) continue;
            String label = entry.getKey().title + "  " + Math.round(placement(entry.getKey()).scale * 100) + "%";
            int tagW = type.width(label, 7, false) + 10;
            int tagY = y - 14 < 2 ? y + h + 3 : y - 14;
            g.fill(x, tagY, x + tagW, tagY + 11, 0xE6101016);
            g.fill(x, tagY, x + 1, tagY + 11, color);
            type.draw(g, label, x + 5, tagY + 2, 7, 0xFFF4F1F4, false);
        }
        if (grabbed == null && hover == null && !editorOpen) {
            String hint = "Drag to move  \u00b7  Scroll to resize  \u00b7  Right-click to hide";
            int w = type.width(hint, 7, false);
            type.draw(g, hint, width / 2 - w / 2, 6, 7, 0x8CFFFFFF, false);
        }
    }

    private static void corners(DrawContext g, int x, int y, int w, int h, int length, int color) {
        int r = x + w, b = y + h;
        g.fill(x, y, x + length, y + 1, color); g.fill(x, y, x + 1, y + length, color);
        g.fill(r - length, y, r, y + 1, color); g.fill(r - 1, y, r, y + length, color);
        g.fill(x, b - 1, x + length, b, color); g.fill(x, b - length, x + 1, b, color);
        g.fill(r - length, b - 1, r, b, color); g.fill(r - 1, b - length, r, b, color);
    }

    private boolean emptyInGame(Widget widget) {
        if (PillHud.handles(widget)) return PillHud.empty(widget);
        if(KothReferenceHud.handles(widget))return reference.empty(widget);
        if(DonutHud.handles(widget))return DonutHud.empty(widget);
        return switch (widget) {
            case EFFECTS -> effects.isEmpty();
            case KEYS -> keys.isEmpty();
            case ARMOR -> equippedArmor.isEmpty();
            default -> false;
        };
    }

    /**
     * HUD Studio panel in the chat: a glass card that fades in under the toggle, with on/off chips for each
     * widget, style and snap switches, opacity and reset. Width and height never animate; only opacity does.
     */
    private void drawEditor(DrawContext g, MinecraftClient client) {
        controls.clear();
        int accent = settings.accent() | 0xFF000000;
        int right = width - 6;
        List<Widget> listed = new ArrayList<>();
        for (Widget widget : WIDGETS) if (available(widget)) listed.add(widget);
        int rows = (listed.size() + 1) / 2;
        int panelW = 176, panelH = 132 + rows * 17;
        long now = System.nanoTime();
        float shownFor = (now - editorChanged) / 1e9f;
        float appear = settings.preferences.motion ? Math.clamp(shownFor / .22f, 0, 1) : 1;
        appear = 1 - (1 - appear) * (1 - appear) * (1 - appear);
        float visible = editorOpen ? appear : 1 - appear;

        String label = editorOpen ? "Close" : "HUD Studio";
        int toggleW = type.width(label, 7, true) + 16;
        editorArea = editorOpen || visible > 0 ? new Bounds(right - panelW, 6, panelW, panelH + 22) : new Bounds(right - toggleW, 6, toggleW, 16);
        chip(g, right - toggleW, 6, toggleW, 16, label, editorOpen, true, () -> { editorOpen = !editorOpen; editorChanged = System.nanoTime(); });
        if (visible <= .01f) { if (!editorOpen) editorArea = new Bounds(right - toggleW, 6, toggleW, 16); return; }

        int left = right - panelW, top = 26 + Math.round(6 * (1 - visible));
        int alpha = Math.round(255 * visible);
        paint.hudPlate(g, left, top, panelW, panelH, 9, 0xF0121118, 0x22FFFFFF, alpha);
        g.fill(left + 10, top, left + panelW - 10, top + 1, fade(accent, visible * .8f));
        type.draw(g, "HUD Studio", left + 10, top + 8, 9, fade(0xFFF4F1F4, visible), true);
        type.draw(g, "Drag, snap and resize your widgets", left + 10, top + 20, 6, fade(0xFF9C97A6, visible), false);
        if (!editorOpen) return;

        int y = top + 34;
        int half = (panelW - 24) / 2;
        chip(g, left + 8, y, half, 15, settings.preferences.showHud ? "HUD on" : "HUD off", settings.preferences.showHud, false,
            () -> KothRuntimeModules.setEnabled(KothRuntimeModules.SHOW_HUD, !settings.preferences.showHud));
        chip(g, left + 16 + half, y, half, 15, settings.preferences.compactHud ? "Compact" : "Glass", settings.preferences.compactHud, false,
            () -> settings.preferences.compactHud = !settings.preferences.compactHud);
        y += 20;
        g.fill(left + 10, y, left + panelW - 10, y + 1, 0x14FFFFFF);
        y += 5;
        int index = 0;
        for (Widget widget : listed) {
            int x = left + 8 + index % 2 * (half + 8);
            int rowY = y + index++ / 2 * 17;
            chip(g, x, rowY, half, 15, widget.title, !placement(widget).hidden, false, () -> toggleWidget(widget));
        }
        y += rows * 17 + 3;
        g.fill(left + 10, y, left + panelW - 10, y + 1, 0x14FFFFFF);
        y += 6;
        type.draw(g, "Opacity", left + 10, y + 4, 7, 0xFFD8D3DE, false);
        String value = settings.preferences.hudOpacity + "%";
        type.draw(g, value, left + panelW - 56 - type.width(value, 7, true), y + 4, 7, accent, true);
        chip(g, left + panelW - 50, y, 19, 15, "-", false, false, () -> adjustOpacity(-5));
        chip(g, left + panelW - 27, y, 19, 15, "+", false, false, () -> adjustOpacity(5));
        y += 20;
        chip(g, left + 8, y, half, 15, snapping ? "Snap on" : "Snap off", snapping, false, () -> snapping = !snapping);
        chip(g, left + 16 + half, y, half, 15, "Reset layout", false, false, () -> {
            settings.resetHudPositions();
            shown.clear();
        });
        y += 20;
        chip(g, left + 8, y, panelW - 16, 15, "Style: " + (PillHud.enabled() ? PillHud.PILL : PillHud.CLASSIC), PillHud.enabled(), false, () -> {
            PillHud.style(settings.preferences, PillHud.enabled() ? PillHud.CLASSIC : PillHud.PILL);
            bounds.clear();
            shown.clear();
            appeared.clear();
        });
    }

    private static int fade(int color, float amount) {
        int a = Math.round((color >>> 24) * Math.clamp(amount, 0, 1));
        return a << 24 | color & 0xFFFFFF;
    }

    /** A compact pill: accent tint and a status dot when on, a lighter surface under the cursor. */
    private void chip(DrawContext g, int x, int y, int w, int h, String label, boolean active, boolean header, Runnable action) {
        int accent = settings.accent();
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int fill = active ? 0x40000000 | accent & 0xFFFFFF : hover ? 0xFF2A2932 : header ? 0xE6141319 : 0xFF1C1B22;
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y + h - 1, x + w, y + h, active ? 0xFF000000 | accent : hover ? 0x40FFFFFF : 0x12FFFFFF);
        int textX = x + 6;
        if (!header && label.length() > 1) {
            int dot = active ? 0xFF000000 | accent : 0xFF4A4752;
            g.fill(x + 5, y + h / 2 - 1, x + 8, y + h / 2 + 2, dot);
            textX = x + 12;
        }
        if (label.length() == 1) textX = x + w / 2 - type.width(label, 8, true) / 2;
        String fitted = type.fit(label, w - (textX - x) - 3, 7, false);
        type.draw(g, fitted, textX, y + (h - 9) / 2 + 1, label.length() == 1 ? 8 : 7, active || hover ? 0xFFFFFFFF : 0xFFCFCAD6, label.length() == 1);
        controls.add(new EditorControl(new Bounds(x, y, w, h), () -> {
            action.run();
            KothUiSounds.click();
            settings.save();
        }));
    }

    private void adjustOpacity(int delta) {
        settings.preferences.hudOpacity = Math.clamp(settings.preferences.hudOpacity + delta, 45, 100);
    }

    private void toggleWidget(Widget widget) {
        Placement position = placement(widget);
        if (!position.hidden) {
            position.hidden = true;
            bounds.remove(widget);
            return;
        }
        Bounds candidate = box(widget);
        if (!settings.preferences.showHud || place(widget, candidate.x, candidate.y, position.scale)) {
            position.hidden = false;
        }
    }

    /** A click on the pill music card (card units): the buttons, or the progress bar to jump in the song. */
    private boolean musicClick(double x, double y) {
        var song = PillMusic.sample();
        if (song == null) return false;
        switch (PillMusic.hitTest(x, y)) {
            case PREVIOUS -> dev.koth.module.KothSpotifyBridge.control(dev.koth.module.KothSpotifyBridge.Control.PREVIOUS);
            case TOGGLE -> dev.koth.module.KothSpotifyBridge.control(dev.koth.module.KothSpotifyBridge.Control.TOGGLE);
            case NEXT -> dev.koth.module.KothSpotifyBridge.control(dev.koth.module.KothSpotifyBridge.Control.NEXT);
            case REPEAT -> dev.koth.module.KothSpotifyBridge.control(dev.koth.module.KothSpotifyBridge.Control.REPEAT);
            case SEEK -> dev.koth.module.KothSpotifyBridge.seek(PillMusic.seekPosition(song, x));
            default -> { return false; }
        }
        return true;
    }

    private void draw(DrawContext g, MinecraftClient client, Widget widget, boolean selected) {
        if (PillHud.handles(widget)) {
            PillHud.draw(g, paint, type, client, widget, PillHud.live(), settings.preferences.motion);
            return;
        }
        int accent = settings.accent();
        int opacity = settings.preferences.hudOpacity;
        if(KothReferenceHud.handles(widget)){reference.draw(g,paint,type,widget,accent,opacity,selected,false);return;}
        if (widget == Widget.EFFECTS || widget == Widget.KEYS) {
            List<KothHudCards.Entry> rows = widget == Widget.EFFECTS ? effects : keys;
            if (rows.isEmpty()) rows = List.of(new KothHudCards.Entry(null,
                widget == Widget.EFFECTS ? "No active effects" : "No module keybinds", ""));
            KothHudCards.list(g, paint, type, widget.title, rows, accent, opacity, selected);
            return;
        }
        if (widget == Widget.STATUS) {
            KothHudCards.status(g, paint, type, status, accent, opacity, selected);
            return;
        }
        if (DonutHud.handles(widget)) {
            DonutHud.draw(g, paint, type, widget, accent, opacity, selected, false);
            return;
        }
        int surface = PillHud.enabled() && widget == Widget.TOTEMS ? dev.koth.hud.pill.PillKit.FILL : KothHudCards.surface(accent, opacity);
        int radius = widget==Widget.COORDINATES?8:widget==Widget.TOTEMS&&pillTotems() ? widget.height/2 : widget==Widget.INVENTORY?12:8;
        int border = selected ? accent : 0x1FFFFFFF;
        boolean punched = false;
        if (widget == Widget.TOTEMS) {
            // A totem pop is the one moment the HUD speaks up: the card's edge lights in the warning colour and
            // fades over 600 ms while the card gives one soft punch (up and back in 360 ms).
            trackTotems(totemCount(client));
            float since = (System.nanoTime() - totemChanged) / 1e9f;
            if (totemPopped && settings.preferences.motion && since < .6f) {
                float glow = (float)Math.pow(1 - since / .6f, 3);
                border = blend(border, 0xFFFF8791, glow);
                if (since < .36f) {
                    float punch = 1 + .05f * (float)Math.sin(Math.PI * since / .36f);
                    var pose = g.getMatrices();
                    pose.pushMatrix();
                    pose.translate(contentWidth(widget) / 2f, widget.height / 2f);
                    pose.scale(punch, punch);
                    pose.translate(-contentWidth(widget) / 2f, -widget.height / 2f);
                    punched = true;
                }
            }
        }
        try {
            paint.hudPlate(g, 0, 0, contentWidth(widget), widget.height, radius, surface, border, 255);
            if (widget == Widget.TOTEMS) {
                drawTotems(g, client, accent);
                return;
            }
        } finally {
            if (punched) g.getMatrices().popMatrix();
        }
        if (widget == Widget.COORDINATES) {
            var player = client.player;
            drawCoordinates(g, type, player.getBlockX(), player.getBlockY(), player.getBlockZ(), accent);
            return;
        }
        if (widget == Widget.RESOURCES) {
            drawResources(g, client, type, resourceCounts, accent);
            return;
        }
        switch (widget) {
            case FPS -> {
                int fps = client.getCurrentFps();
                if (fps != shownFps) {
                    shownFps = fps;
                    fpsLabel = fps + " FPS";
                }
                KothHudCards.fps(g, type, fpsLabel, accent);
            }
            case ARMOR -> {
                if (equippedArmor.isEmpty()) type.draw(g, "No armor", 7, 6, 7, 0xFFDCE3E5, false);
                // Durability bars glide to the new value as a piece takes damage, and turn the warning colour
                // under 20%, so a breaking piece reads at a glance.
                if (armorShown.length != equippedArmor.size()) armorShown = new float[equippedArmor.size()];
                for (int i = 0; i < equippedArmor.size(); i++) {
                    ItemStack stack = equippedArmor.get(i);
                    int x = 6 + i * 19;
                    g.drawItem(stack, x, 3);
                    if (stack.getMaxDamage() > 0) {
                        float left = Math.clamp(1f - (float)stack.getDamage() / stack.getMaxDamage(), 0f, 1f);
                        armorShown[i] = armorShown[i] <= 0 ? left : armorShown[i] + (left - armorShown[i]) * valueFollow;
                        if (Math.abs(left - armorShown[i]) < .002f) armorShown[i] = left;
                        float bar = 16f * armorShown[i];
                        int whole = (int)bar;
                        int color = left < .2f ? 0xFFFF8791 : 0xFF000000 | accent;
                        if (whole > 0) g.fill(x, 20, x + whole, 21, color);
                        // The last partial pixel fades in, so the bar shrinks smoothly instead of in 1px steps.
                        float part = bar - whole;
                        if (part > .05f && whole < 16) g.fill(x + whole, 20, x + whole + 1, 21, fade(color, part));
                    }
                }
            }
            case INVENTORY -> {
                KothHudCards.inventoryGrid(g);
                for (int i = 0; i < 27; i++) {
                    slot(g, client, client.player.getInventory().getStack(i + 9), 5 + i % 9 * 17, 4 + i / 9 * 17);
                }
            }
            case EFFECTS, KEYS, STATUS, TOTEMS, COORDINATES, RESOURCES,MEDIA,NEARBY,TARGET,SPEED,GPU,VITALS -> throw new AssertionError(widget);
        }
    }

    private void updateCards(MinecraftClient client) {
        if (client.player == null || !settings.preferences.showHud) {
            effects = List.of();
            keys = List.of();
            equippedArmor = List.of();
            return;
        }
        var armor = new ArrayList<ItemStack>(ARMOR.length);
        for (var equipment : ARMOR) {
            var stack = client.player.getEquippedStack(equipment);
            if (!stack.isEmpty()) armor.add(stack);
        }
        equippedArmor = List.copyOf(armor);
        var potionRows = new ArrayList<KothHudCards.Entry>();
        for (var effect : client.player.getStatusEffects()) {
            if (potionRows.size() == 3) break;
            String name = effect.getEffectType().value().getName().getString();
            String id = effect.getTranslationKey();
            KothHudCards.Icon icon = id.endsWith(".regeneration") ? KothHudCards.Icon.REGENERATION
                : id.endsWith(".poison") ? KothHudCards.Icon.POISON : KothHudCards.Icon.STRENGTH;
            int amplifier = effect.getAmplifier() + 1;
            int seconds = Math.max(0, effect.getDuration()) / 20;
            int rest = seconds % 60;
            String time = effect.isInfinite() ? "∞" : seconds>=60 ? seconds/60+"m "+rest+"s" : seconds+"s";
            Identifier effectTexture=id.startsWith("effect.minecraft.")?Identifier.of("minecraft","textures/mob_effect/"+id.substring("effect.minecraft.".length())+".png"):null;
            potionRows.add(new KothHudCards.Entry(icon, amplifier > 1 ? name + " " + amplifier : name, time,effectTexture));
        }
        effects = List.copyOf(potionRows);
        var bindings = KothRuntimeModules.hudBindings();
        keys = bindings.stream().limit(3).map(binding -> {
            String name = KothCatalog.displayName(binding.getKey());
            String lower = name.toLowerCase(Locale.ROOT);
            KothHudCards.Icon icon = lower.contains("speed") || lower.contains("walk") || lower.contains("sprint")
                ? KothHudCards.Icon.MOVEMENT : lower.contains("aura") || lower.contains("attack")
                    ? KothHudCards.Icon.COMBAT : KothHudCards.Icon.MODULE;
            return new KothHudCards.Entry(icon, name, KothHudCards.shortKey(binding.getValue()));
        }).toList();
    }

    private void updateResources(MinecraftClient client) {
        if (client.player == null || !settings.preferences.showHud || placement(Widget.RESOURCES).hidden) return;
        Arrays.fill(resourceCounts, 0);
        for (var stack : client.player.getInventory().getMainStacks()) countResource(stack);
        countResource(client.player.getOffHandStack());
    }

    private void countResource(ItemStack stack) {
        if (stack.isEmpty()) return;
        if (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) {
            resourceCounts[0] += stack.getCount();
            return;
        }
        for (int i = 0; i < Resources.ITEMS.length; i++) {
            if (stack.isOf(Resources.ITEMS[i])) {
                resourceCounts[i] += stack.getCount();
                return;
            }
        }
    }

    public static int coordinateWidth(KothTypography type,int x,int y,int z) {
        int width=22;
        for(int value:new int[]{x,y,z})width+=16+type.width(type.fit(Integer.toString(value),35,8,true),8,true);
        return width;
    }

    public static void drawCoordinates(DrawContext g, KothTypography type, int x, int y, int z, int accent) {
        KothHudSymbols.draw(g,KothHudSymbols.Symbol.NAVIGATION,5,5,10,accent|0xFF000000);
        int left=21;
        int[] values={x,y,z};String[] labels={"x","y","z"};
        for(int i=0;i<3;i++){
            type.draw(g,labels[i],left,5,8,accent|0xFF000000,true);
            String value=type.fit(Integer.toString(values[i]),35,8,true);
            KothHudCards.ink(g,type,value,left+10,5,8,0xFFF8F6FC,true);
            left+=10+type.width(value,8,true)+6;
        }
    }

    public static void drawResources(DrawContext g, MinecraftClient client, KothTypography type, int[] counts, int accent) {
        for (int i = 0; i < Resources.ITEMS.length; i++) {
            int x = 4 + 36 * i;
            g.drawItem(Resources.ICONS[i], x, 4);
            String count = type.fit(Integer.toString(counts[i]), 18, 7, false);
            type.draw(g, count, x + 32 - type.width(count, 7, false), 7, 7, counts[i] == 0 ? 0xFFB6ADBD : accent, false);
        }
    }

    private boolean available(Widget widget) {
        if (widget == Widget.LYRICS) return false; // drawn inside the Spotify card
        if (PillHud.pillOnly(widget) && !PillHud.enabled()) return false;
        return widget != Widget.TOTEMS || KothRuntimeModules.nativeEnabled(KothRuntimeModules.TOTEM_COUNTER);
    }

    /** The lyrics card follows the Spotify card (until it is dragged somewhere else). */
    private boolean lyricsAttached(Widget widget) {
        return false; // the lyrics live inside the Spotify card
    }

    private boolean pillTotems() {
        String style = KothRuntimeModules.choice(KothRuntimeModules.TOTEM_COUNTER, "Style", "Auto");
        return "Native".equals(style) || "Auto".equals(style) && !settings.preferences.compactHud;
    }

    private static int totemCount(MinecraftClient client) {
        var totem = net.minecraft.item.Items.TOTEM_OF_UNDYING;
        int count = 0;
        for (var stack : client.player.getInventory().getMainStacks()) if (stack.isOf(totem)) count += stack.getCount();
        var offhand = client.player.getOffHandStack();
        if (offhand.isOf(totem)) count += offhand.getCount();
        return count;
    }

    private void trackTotems(int count) {
        if (totemLast == -1) { totemLast = count; return; }
        if (count == totemLast) return;
        totemFrom = totemLast;
        totemPopped = count < totemLast;
        totemLast = count;
        totemChanged = System.nanoTime();
    }

    private static int blend(int from, int to, float amount) {
        float t = Math.clamp(amount, 0f, 1f);
        int a = Math.round((from >>> 24) + ((to >>> 24) - (from >>> 24)) * t);
        int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * t);
        int gr = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * t);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return a << 24 | r << 16 | gr << 8 | b;
    }

    private void drawTotems(DrawContext g, MinecraftClient client, int accent) {
        var totem = net.minecraft.item.Items.TOTEM_OF_UNDYING;
        int count = totemLast < 0 ? totemCount(client) : totemLast;
        g.drawItem(totem.getDefaultStack(), 5, 4);
        if (KothRuntimeModules.flag(KothRuntimeModules.TOTEM_COUNTER, "Show Label", true)) {
            type.draw(g, "Totems", 24, 6, 8, 0xFFF4F1F4, false);
        }
        int numberColor = accent;
        if (KothRuntimeModules.flag(KothRuntimeModules.TOTEM_COUNTER, "Warn Colors", true)) {
            if (count == 0) numberColor = 0xFFFF8791;
            if (count == 1) numberColor = 0xFFFFC078;
        }
        String label = Integer.toString(count);
        int right = Widget.TOTEMS.width - 8;
        // The count rolls like an odometer: the old number leaves (up on a pop, down on a pickup) as the new one
        // arrives from the other side, 220 ms.
        float since = (System.nanoTime() - totemChanged) / 1e9f;
        if (settings.preferences.motion && totemChanged != 0 && since < .22f) {
            float e = 1 - (float)Math.pow(1 - since / .22f, 3);
            int dir = totemPopped ? -1 : 1;
            String old = Integer.toString(totemFrom);
            type.draw(g, old, right - type.width(old, 8, false), Math.round(6 + dir * 5 * e), 8, fade(numberColor, 1 - e), false);
            type.draw(g, label, right - type.width(label, 8, false), Math.round(6 - dir * 5 * (1 - e)), 8, fade(numberColor, e), false);
            return;
        }
        type.draw(g, label, right - type.width(label, 8, false), 6, 8, numberColor, false);
    }

    private void updateStatus(MinecraftClient client) {
        String module = KothRuntimeModules.SHOW_HUD;
        long second = System.currentTimeMillis() / 1000;
        if (second != clockSecond) {
            clockSecond = second;
            localTime = LocalTime.now().format(CLOCK);
            statusPerformance=client.getCurrentFps()+" FPS";
        }
        var server = client.getCurrentServerEntry();
        String address = server == null ? "Singleplayer" : dev.koth.module.KothStreamer.address(server.address);
        String name = dev.koth.module.KothStreamer.hideName() ? dev.koth.module.KothStreamer.alias() : client.getSession().getUsername();
        status = new KothHudCards.Status(name,
            KothRuntimeModules.flag(module, "Show Address", true) ? address : "",
            KothRuntimeModules.flag(module, "Clock", true) ? localTime : "",
            KothRuntimeModules.flag(module, "Brand", false),statusPerformance);
    }

    @Override public void close() {
        reference.close();
        KothHudSymbols.close();
        KothLiquidGlass.close();
        if (paint != null) paint.close();
        if (type != null) type.close();
    }

    private void slot(DrawContext g, MinecraftClient client, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        g.drawItem(stack, x, y);
        if (stack.getCount() > 1) {
            String label = Integer.toString(stack.getCount());
            int left = x + 16 - type.width(label, 6, true);
            type.draw(g, label, left + 1, y + 10, 6, 0xC0000000, true);
            type.draw(g, label, left, y + 9, 6, 0xFFF2F4F5, true);
        }
    }

}
