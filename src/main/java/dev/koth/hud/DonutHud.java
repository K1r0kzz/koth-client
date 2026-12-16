package dev.koth.hud;

import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/**
 * The DonutSMP modules' HUD as KOTH liquid-glass cards: Stalker's hunt (state, bases, best match), the staff online
 * and the players Anti Vanish caught. The modules do all the work; these cards only read what they found.
 */
public final class DonutHud {
    public static final int STALKER_W = 150, STALKER_H = 54, LIST_W = 132;
    private static final int TOP = 19, ROW = 12, MAX_ROWS = 8;
    private static final int INK = 0xFFF6F3F9;
    private static final long REFRESH_NANOS = 250_000_000L;

    /** One row of a list card: a coloured dot, a name and a value on the right. */
    private record Row(String name, String value, int color) {}

    public record Hunt(String state, String detail, int bases, int best, int color) {}

    /** A player Anti Vanish caught and why. */
    public record Caught(String name, String reason) {}

    private static Hunt hunt;
    private static List<Row> staff, vanish;
    private static long huntAt, staffAt, vanishAt;

    private DonutHud() {}

    public static boolean handles(KothHud.Widget widget) {
        return widget == KothHud.Widget.BLOODHOUND || widget == KothHud.Widget.STAFF || widget == KothHud.Widget.VANISH;
    }

    private static String module(KothHud.Widget widget) {
        return switch (widget) {
            case BLOODHOUND -> "Bloodhound";
            case STAFF -> "Staff List";
            default -> "AntiVanish";
        };
    }

    /** Hidden in game while its module is off (Stalker also hides when its Status Card setting is off). */
    public static boolean empty(KothHud.Widget widget) {
        if (!KothRuntimeModules.enabled(module(widget))) return true;
        return widget == KothHud.Widget.BLOODHOUND && !KothRuntimeModules.flag("Bloodhound", "Status Card", true);
    }

    /** Stalker's hunt for the pill card, or null while it is off (or its Status Card setting is). */
    public static Hunt stalker() { return empty(KothHud.Widget.BLOODHOUND) ? null : hunt(); }

    /** The players Anti Vanish caught, for the pill card. */
    public static List<Caught> vanished() {
        if (empty(KothHud.Widget.VANISH)) return List.of();
        return vanish().stream().map(row -> new Caught(row.name, row.value)).toList();
    }

    public static int height(KothHud.Widget widget) {
        if (widget == KothHud.Widget.BLOODHOUND) return STALKER_H;
        return listHeight(Math.max(1, (widget == KothHud.Widget.STAFF ? staff() : vanish()).size()));
    }

    public static int listHeight(int rows) { return TOP + rows * ROW + 2; }

    public static void draw(DrawContext g, KothPaint paint, KothTypography type, KothHud.Widget widget, int accent, int opacity,
                            boolean selected, boolean preview) {
        int w = widget == KothHud.Widget.BLOODHOUND ? STALKER_W : LIST_W;
        int h = preview ? widget.height : height(widget);
        paint.hudPlate(g, 0, 0, w, h, 8, KothHudCards.surface(accent, opacity), selected ? accent : 0x16FFFFFF, 255);
        switch (widget) {
            case BLOODHOUND -> stalker(g, paint, type, accent, preview ? new Hunt("Hunting", "Scanning chunks around you", 2, 86, 0xFF5BE08A) : hunt());
            case STAFF -> list(g, type, accent, "STAFF ONLINE", preview ? List.of(new Row("Moderator", "Mod", 0xFF6E8BFF),
                new Row("Helper", "Helper", 0xFF5EF2C6)) : staff(), "No staff online", 0xFF5BE08A);
            default -> list(g, type, accent, "ANTI VANISH", preview ? List.of(new Row("Someone", "Vanished", 0xFFFF6B7A)) : vanish(),
                "Nobody hidden", 0xFF5BE08A);
        }
    }

    // ---- Stalker -----------------------------------------------------------------------------
    private static void stalker(DrawContext g, KothPaint paint, KothTypography type, int accent, Hunt h) {
        int w = STALKER_W;
        KothHudCards.ink(g, type, "STALKER", 6, 4, 6, INK, true);
        // State pill on the right, in the state's colour, with a breathing dot.
        int pillW = type.width(h.state, 5, true) + 13;
        int pillX = w - 5 - pillW;
        paint.fadingPanel(g, pillX, 3, pillW, 9, 4, (0x40 << 24) | (h.color & 0xFFFFFF), 0, 255);
        float breathe = .55f + .45f * (float) Math.sin(System.nanoTime() / 2.4e8);
        g.fill(pillX + 4, 6, pillX + 7, 9, ((int) (255 * breathe) << 24) | (h.color & 0xFFFFFF));
        type.draw(g, h.state, pillX + 9, 4, 5, KothHudCards.mix(0xFFFFFFFF, h.color, .25f), true);
        g.fill(5, 14, w - 5, 15, 0x30FFFFFF);
        // What it is doing right now.
        type.draw(g, type.fit(h.detail, w - 12, 6, false), 6, 18, 6, KothHudCards.mix(0xFFB6ADB9, accent, .25f), false);
        // Two stats: bases found and the best match, with a confidence bar.
        int labelColor = KothHudCards.mix(0xFF8E8A98, accent, .2f);
        type.draw(g, "BASES", 6, 29, 5, labelColor, true);
        KothHudCards.ink(g, type, Integer.toString(h.bases), 6, 36, 11, INK, true);
        int sx = 46;
        g.fill(sx - 6, 29, sx - 5, 49, 0x22FFFFFF);
        type.draw(g, "BEST MATCH", sx, 29, 5, labelColor, true);
        String best = h.bases > 0 ? h.best + "%" : "—";
        KothHudCards.ink(g, type, best, sx, 36, 11, INK, true);
        int barX = sx + Math.max(28, type.width(best, 11, true) + 6), barW = w - 6 - barX, barY = 41;
        paint.fadingPanel(g, barX, barY, barW, 4, 2, 0x50080A10, 0, 255);
        float ratio = h.bases > 0 ? Math.clamp(h.best / 100f, 0, 1) : 0;
        int barColor = ratio > .7f ? 0xFF5BE08A : ratio > .4f ? 0xFFFFB547 : 0xFFFF6B7A;
        if (ratio > 0) paint.hudFill(g, barX, barY, Math.max(2, Math.round(barW * ratio)), 4, 2, barColor);
    }

    // ---- staff / anti vanish lists ---------------------------------------------------------
    private static void list(DrawContext g, KothTypography type, int accent, String title, List<Row> rows, String none, int noneColor) {
        KothHudCards.ink(g, type, title, 6, 4, 6, INK, true);
        if (!rows.isEmpty()) {
            String count = "(" + rows.size() + ")";
            type.draw(g, count, 9 + type.width(title, 6, true), 5, 5, KothHudCards.mix(0xFFB6ADB9, accent, .3f), false);
        }
        g.fill(5, 14, LIST_W - 5, 15, 0x30FFFFFF);
        if (rows.isEmpty()) {
            g.fill(7, TOP + 2, 10, TOP + 5, noneColor);
            type.draw(g, none, 14, TOP, 6, KothHudCards.mix(0xFFB6ADB9, accent, .25f), false);
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int y = TOP + i * ROW;
            if (i > 0) g.fill(14, y - 2, LIST_W - 6, y - 1, 0x10FFFFFF);
            g.fill(7, y + 2, 10, y + 5, row.color);
            String value = type.fit(row.value, 46, 5, true);
            int valueW = type.width(value, 5, true);
            KothHudCards.ink(g, type, type.fit(row.name, LIST_W - 22 - valueW - 6, 6, true), 14, y, 6, INK, true);
            type.draw(g, value, LIST_W - 6 - valueW, y + 1, 5, KothHudCards.mix(row.color, 0xFFFFFFFF, .3f), true);
        }
    }

    // ---- reading the engine modules (a few times a second) --------------------------------
    private static Hunt hunt() {
        long now = System.nanoTime();
        if (hunt != null && now - huntAt < REFRESH_NANOS) return hunt;
        huntAt = now;
        try {
            Object hound = KothRuntimeModules.runtimeSource("Bloodhound");
            if (hound == null) return hunt = new Hunt("Idle", "Starting", 0, 0, 0xFF8E8A98);
            Object tone = field(hound, "statusTone");
            String text = clean((String) field(hound, "statusCardText")).replace("Bloodhound", "Stalker");
            int bases = (Integer) field(hound, "baseCount");
            int best = (Integer) field(hound, "bestBaseConfidence");
            String name = tone == null ? "IDLE" : tone.toString();
            return hunt = switch (name) {
                case "ACTIVE" -> new Hunt("Hunting", text.isEmpty() ? "Scanning chunks around you" : text, bases, best, 0xFF5BE08A);
                case "PAUSED" -> new Hunt("Paused", text.isEmpty() ? "Paused" : text, bases, best, 0xFFFFB547);
                case "DANGER" -> new Hunt("Danger", text.isEmpty() ? "Someone is close" : text, bases, best, 0xFFFF6B7A);
                default -> new Hunt("Idle", text.isEmpty() ? "Waiting" : text, bases, best, 0xFF8E8A98);
            };
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            return hunt = new Hunt("Idle", "Waiting for data", 0, 0, 0xFF8E8A98);
        }
    }

    private static List<Row> staff() {
        long now = System.nanoTime();
        if (staff != null && now - staffAt < REFRESH_NANOS) return staff;
        staffAt = now;
        List<Row> rows = new ArrayList<>();
        try {
            Object list = KothRuntimeModules.runtimeSource("Staff List");
            if (list != null) {
                for (Object member : (List<?>) list.getClass().getMethod("getStaffMembers").invoke(list)) {
                    Object tier = field(member, "tier2TierUid");
                    int rgb = (Integer) field(member, "displayColorRgb") & 0xFFFFFF;
                    rows.add(new Row(clean(String.valueOf(field(member, "memberText"))), tier == null ? "Staff" : pretty(tier.toString()),
                        0xFF000000 | (rgb == 0 ? 0x6E8BFF : rgb)));
                    if (rows.size() == MAX_ROWS) break;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            // Show what was read so far.
        }
        return staff = rows;
    }

    private static List<Row> vanish() {
        long now = System.nanoTime();
        if (vanish != null && now - vanishAt < REFRESH_NANOS) return vanish;
        vanishAt = now;
        List<Row> rows = new ArrayList<>();
        try {
            Object anti = KothRuntimeModules.runtimeSource("AntiVanish");
            if (anti != null) {
                for (Object entry : (List<?>) anti.getClass().getMethod("getHudEntries").invoke(anti)) {
                    String name = clean(String.valueOf(entry.getClass().getMethod("name").invoke(entry)));
                    String reason = clean(String.valueOf(entry.getClass().getMethod("reason").invoke(entry)));
                    rows.add(new Row(name, reason.isEmpty() ? "Vanished" : reason, 0xFFFF6B7A));
                    if (rows.size() == MAX_ROWS) break;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            // Show what was read so far.
        }
        return vanish = rows;
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(owner);
            } catch (NoSuchFieldException next) {
                // look in the parent class
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static String clean(String text) {
        return text == null || text.equals("null") ? "" : text.replaceAll("§.", "").trim();
    }

    private static String pretty(String word) {
        String lower = word.replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
        return lower.isEmpty() ? lower : Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
