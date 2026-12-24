package dev.koth.hud.pill;

import dev.koth.bots.BotSuite;
import dev.koth.bots.Peek;
import dev.koth.engine.utils.ConnectionTimeUtils;
import dev.koth.hud.DonutHud;
import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Cards for the modules whose work cannot be seen otherwise: Stalker, Anti Vanish, the bots, the packets Blink and Fake
 * Lag are holding, and the DonutSMP chores. A card is empty (and hidden in game) while its modules are off.
 */
public final class PillModules {
    private PillModules() {}

    public static final int WORKING = 0, WAITING = 1, DONE = 2, ALERT = 3;

    /** {@code detail} and {@code stats} are optional second and third lines; {@code progress} below 0 draws no bar. */
    public record Row(String name, String value, int tone, String detail, String note, String stats, float progress) {
        static Row of(String name, String value, int tone) { return new Row(name, value, tone, "", "", "", -1); }

        int height() {
            if (detail.isEmpty() && stats.isEmpty()) return PillCards.ROW;
            return 17 + (detail.isEmpty() ? 0 : LINE) + (stats.isEmpty() ? 0 : LINE) + (progress < 0 ? 0 : 3);
        }
    }

    public enum Card {
        STALKER("Stalker", PillCards.Glyph.RADAR, 132, 132),
        VANISH("Anti Vanish", PillCards.Glyph.EYE_OFF, 93, 150),
        BOTS("Bots", PillCards.Glyph.BOT, 144, 144),
        PACKETS("Packets", PillCards.Glyph.ACTIVITY, 104, 132),
        TASKS("Tasks", PillCards.Glyph.CHECKLIST, 132, 132),
        ZOOM("Camera", PillCards.Glyph.SEARCH, 104, 104),
        ESP("ESP", PillCards.Glyph.RADAR, 118, 150);

        private final String title;
        private final PillCards.Glyph glyph;
        private final int min, max;
        private List<Row> rows = List.of();
        private long at = System.nanoTime() - REFRESH_NANOS;

        Card(String title, PillCards.Glyph glyph, int min, int max) {
            this.title = title;
            this.glyph = glyph;
            this.min = min;
            this.max = max;
        }
    }

    private static final long REFRESH_NANOS = 100_000_000L;
    private static final int LINE = 8, DOT = 4, SMALL = 6;

    // ---- data -----------------------------------------------------------------------------------------------------

    /** The card's rows, read again at most ten times a second. */
    public static List<Row> rows(Card card, MinecraftClient mc) {
        long now = System.nanoTime();
        // The zoom moves smoothly, so its number has to follow it every frame.
        if (card != Card.ZOOM && now - card.at < REFRESH_NANOS) return card.rows;
        card.at = now;
        if (mc.player == null || mc.world == null) return card.rows = List.of();
        try {
            return card.rows = switch (card) {
                case STALKER -> stalker();
                case VANISH -> vanish();
                case BOTS -> BotSuite.rows();
                case PACKETS -> packets();
                case TASKS -> tasks();
                case ZOOM -> zoom();
                case ESP -> esp(mc);
            };
        } catch (RuntimeException | LinkageError error) {
            return card.rows = List.of();
        }
    }

    private static List<Row> stalker() {
        var hunt = DonutHud.stalker();
        if (hunt == null) return List.of();
        int tone = switch (hunt.state()) {
            case "Hunting" -> WORKING;
            case "Danger" -> ALERT;
            default -> WAITING;
        };
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(hunt.state(), hunt.bases() + (hunt.bases() == 1 ? " base" : " bases"), tone, hunt.detail(), "", "", -1));
        if (hunt.bases() > 0) rows.add(new Row("Best match", hunt.best() + "%", DONE, "", "", "", hunt.best() / 100f));
        return rows;
    }

    private static List<Row> vanish() {
        List<Row> rows = new ArrayList<>();
        for (var caught : DonutHud.vanished()) rows.add(new Row(caught.name(), "", ALERT, caught.reason(), "", "", -1));
        return rows;
    }

    private static List<Row> packets() {
        List<Row> rows = new ArrayList<>();
        Object blink = on("Blink");
        if (blink != null) {
            int held = Peek.integer(blink, "activeTickCount", 0);
            long age = ConnectionTimeUtils.Outbound.canFlag(blink) ? ConnectionTimeUtils.Outbound.getTime() : 0;
            // Blink lets go after 10 seconds, or sooner at Auto Send's threshold: the bar fills up to whichever is first.
            float full = age / 10_000f;
            double limit = Peek.settingOn(blink, "booleanBase", false) ? Peek.setting(blink, "integerHelper", 0) : 0;
            if (limit > 0) full = Math.max(full, (float)(held / limit));
            rows.add(new Row("Blink", held + " · " + seconds(age), full > .8f ? ALERT : WORKING, "", "", "", Math.clamp(full, 0f, 1f)));
        }
        Object lag = on("Fake Lag");
        if (lag != null) {
            boolean holding = ConnectionTimeUtils.Outbound.canFlag(lag);
            double delay = Math.max(1, Peek.setting(lag, "integerHelper", 100));
            long age = holding ? ConnectionTimeUtils.Outbound.getTime() : 0;
            rows.add(new Row("Fake Lag", holding ? age + " ms" : "Ready", holding ? WORKING : WAITING, "", "", "",
                holding ? Math.clamp((float)(age / delay), 0f, 1f) : 0));
        }
        return rows;
    }

    /** The magnification while Zoom + is zoomed in, or for a moment the distance Freelook + was scrolled to. */
    private static List<Row> zoom() {
        var zoom = dev.koth.visuals.module.ModuleManager.ZOOM;
        if (zoom.enabled() && zoom.indicator.enabled() && zoom.presence() >= .05f) return List.of(zoomRow(zoom.magnification()));
        var look = dev.koth.visuals.module.ModuleManager.FREELOOK;
        if (!look.enabled() || !look.engaged() || look.sinceScroll() > 1.1f) return List.of();
        double blocks = look.wantedDistance();
        return List.of(new Row("Distance", String.format(Locale.ROOT, "%.1f m", blocks), WORKING, "", "", "",
            (float)Math.clamp(Math.log(blocks / 1.5) / Math.log(8), 0, 1)));
    }

    private static Row zoomRow(double times) {
        return new Row("Magnification", String.format(Locale.ROOT, "%.1f×", times), WORKING, "", "", "",
            (float)Math.clamp(Math.log(times) / Math.log(32), 0, 1));
    }

    /** One line for every ESP that is on: how many it shows right now. */
    private static List<Row> esp(MinecraftClient mc) {
        List<Row> rows = new ArrayList<>();
        var counts = dev.koth.visuals.render.esp.EspCounts.read(mc);
        for (var count : counts) {
            rows.add(new Row(count.name(), Integer.toString(count.shown()), count.shown() > 0 ? WORKING : WAITING,
                count.nearest() < 0 ? "" : "Nearest " + Math.round(count.nearest()) + " m", "", "", -1));
        }
        return rows;
    }

    private static List<Row> tasks() {
        List<Row> rows = new ArrayList<>();
        Object chest = on("Auto Sell Chest");
        if (chest != null) {
            Object flow = Peek.get(chest, "sellChestFlow");
            int sold = flow != null && Peek.call(flow, "getTotalStacksSold") instanceof Number n ? n.intValue() : 0;
            String phase = flow == null ? null : String.valueOf(Peek.call(flow, "getPhase"));
            rows.add(task("Auto Sell Chest", plural(sold, "stack"), phase == null ? WAITING : WORKING, phase == null ? "Starting" : switch (phase) {
                case "OPEN_CHEST", "WAIT_CHEST" -> "Opening the chest";
                case "TAKE" -> "Taking items";
                case "OPEN_SELL", "WAIT_SELL" -> "Opening /sell";
                case "DEPOSIT" -> "Putting items in /sell";
                case "CONFIRM", "AFTER_SELL" -> "Selling";
                case "DONE" -> "Done";
                default -> "Working";
            }));
        }
        Object bones = on("BoneDropper");
        if (bones != null) {
            String state = String.valueOf(Peek.get(bones, "order"));
            int pages = Peek.integer(bones, "droppedPageCount", 0);
            boolean waiting = state.endsWith("_OPEN") || state.endsWith("WAIT") || state.endsWith("START");
            String detail = state.startsWith("OR_") ? waiting ? "Opening /order" : "Filling bone orders"
                : state.equals("SP_DONE") ? "Done" : waiting ? "Waiting for the spawner menu" : "Dropping bones, " + plural(pages, "page") + " done";
            rows.add(task("Bone Dropper", state.startsWith("OR_") ? "" : plural(Peek.integer(bones, "totalBonesDropped", 0), "bone"),
                state.equals("SP_DONE") ? DONE : waiting ? WAITING : WORKING, detail));
        }
        Object buyer = KothRuntimeModules.runtimeSource("SpecialItemBuyer");
        boolean buying = buyer != null && Peek.call(buyer, "isRunning") instanceof Boolean running && running;
        if (buying || on("SpecialItemBuyer") != null) {
            String status = Peek.call(buyer, "getBoardStatusText") instanceof String text ? clean(text) : "";
            rows.add(task("Special Item Buyer", Peek.integer(buyer, "boughtItemCount", 0) + " bought", buying ? WORKING : WAITING,
                status.isEmpty() ? "Waiting" : status));
        }
        Object home = on("Silent Home");
        if (home != null) {
            Object hop = Peek.get(home, "homeHop");
            String phase = hop == null ? "" : String.valueOf(Peek.get(hop, "phase"));
            rows.add(task("Silent Home", "", hop == null ? WAITING : WORKING, switch (phase) {
                case "SET_HOME", "WAIT_SET", "CLEAR_HOME", "WAIT_CLEAR" -> "Setting the home";
                case "RTP", "WAIT_RTP" -> "Waiting for /rtp";
                case "LANDING" -> "Landing";
                case "GO_HOME", "WAIT_HOME" -> "Going back home";
                case "DONE" -> "Back home";
                default -> "Waiting";
            }));
        }
        return rows;
    }

    private static Row task(String name, String value, int tone, String detail) { return new Row(name, value, tone, detail, "", "", -1); }

    /** The module's live object while it is on, else null. */
    private static Object on(String name) {
        return KothRuntimeModules.enabled(name) ? KothRuntimeModules.runtimeSource(name) : null;
    }

    private static String plural(int count, String word) {
        return (count >= 10_000 ? String.format(Locale.ROOT, "%.1fk", count / 1000f) : Integer.toString(count)) + " " + word + (count == 1 ? "" : "s");
    }

    private static String seconds(long millis) { return String.format(Locale.ROOT, "%.1fs", millis / 1000f); }

    private static String clean(String text) { return text.replaceAll("§.", "").trim(); }

    public static List<Row> preview(Card card) {
        return switch (card) {
            case STALKER -> List.of(new Row("Hunting", "2 bases", WORKING, "Scanning chunks around you", "", "", -1),
                new Row("Best match", "86%", DONE, "", "", "", .86f));
            case VANISH -> List.of(new Row("Moderator", "", ALERT, "Left the player list", "", "", -1));
            case BOTS -> List.of(new Row("Elytra Pilot", "Cruise", WORKING, "Flying to the destination", "ETA 4:12",
                "Left 8.4 km  ·  Speed 33 b/s", .42f));
            case PACKETS -> List.of(new Row("Blink", "34 · 1.7s", WORKING, "", "", "", .34f),
                new Row("Fake Lag", "82 ms", WORKING, "", "", "", .8f));
            case TASKS -> List.of(task("Auto Sell Chest", "12 stacks", WORKING, "Taking items"));
            case ZOOM -> List.of(zoomRow(4));
            case ESP -> List.of(new Row("Players", "3", WORKING, "Nearest 42 m", "", "", -1), new Row("Storage", "18", WORKING, "Nearest 9 m", "", "", -1));
        };
    }

    // ---- drawing --------------------------------------------------------------------------------------------------

    public static int width(Card card, KothTypography type, List<Row> rows) {
        int w = card.min;
        for (Row row : rows) {
            w = Math.max(w, PillCards.rowWidth(type, row.name, row.value));
            if (!row.detail.isEmpty()) w = Math.max(w, PillCards.LABEL_X + type.width(row.detail, SMALL, false) + PillCards.RIGHT);
        }
        return Math.min(card.max, w);
    }

    public static int height(List<Row> rows) {
        int h = PillCards.HEADER;
        for (Row row : rows) h += PillCards.GAP + row.height();
        return h;
    }

    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent, Card card, List<Row> rows) {
        int w = width(card, type, rows), y = PillCards.HEADER + PillCards.GAP;
        PillCards.header(g, paint, type, card.title, card.glyph, w);
        for (Row row : rows) {
            int h = row.height();
            int tone = tone(row.tone, accent);
            boolean single = h == PillCards.ROW;
            PillKit.card(g, paint, 0, y, w, h, 8, PillCards.FILL);
            float cy = y + (!single ? 8 : row.progress >= 0 ? 6.5f : h / 2f);
            PillKit.dot(g, paint, 11, cy, DOT, tone);
            PillCards.line(g, type, row.name, row.value, w, cy);
            float next = cy + LINE;
            if (!row.detail.isEmpty()) {
                second(g, type, row.detail, row.note, w, next);
                next += LINE;
            }
            if (!row.stats.isEmpty()) second(g, type, row.stats, "", w, next);
            if (row.progress >= 0) PillCards.bar(g, PillCards.LABEL_X, y + h - 4, w - PillCards.LABEL_X - PillCards.RIGHT, row.progress, tone);
            y += h + PillCards.GAP;
        }
    }

    private static void second(DrawContext g, KothTypography type, String text, String note, int w, float cy) {
        int right = w - PillCards.RIGHT, y = Math.round(cy - type.capMiddle(SMALL, false));
        if (!note.isEmpty()) {
            right -= type.width(note, SMALL, false);
            type.draw(g, note, right, y, SMALL, PillKit.INK, false);
            right -= 5;
        }
        type.draw(g, type.fit(text, right - PillCards.LABEL_X, SMALL, false), PillCards.LABEL_X, y, SMALL, PillKit.MUTED, false);
    }

    private static int tone(int tone, int accent) {
        return switch (tone) {
            case WAITING -> 0xFFFFC15E;
            case DONE -> 0xFF6EF0A0;
            case ALERT -> PillCards.WARNING;
            default -> 0xFF000000 | accent;
        };
    }
}
