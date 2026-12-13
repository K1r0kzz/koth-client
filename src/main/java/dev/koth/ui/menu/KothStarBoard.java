package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.koth.client.KothClient;
import dev.koth.config.KothCommunityConfigs;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.TextStyle;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Monthly star leaderboard: stars caught in the title-screen mini-game are sent to the KOTH server in small batches
 * (at most 60 points every 20 seconds, matching the server's limits). Whoever has the most points when the month ends
 * wins and gets to pick an idea for the client. Points that could not be sent wait in your settings and go out later.
 */
public final class KothStarBoard {
    private static final int MAX_PER_REPORT = 60;
    private static final long REPORT_EVERY_MS = 20_000L;
    private static long lastReport;
    private static boolean sending;

    private KothStarBoard() {}

    /** Called when stars are caught. */
    public static void add(int points) {
        var settings = KothClient.settings();
        if (settings == null || points <= 0 || !settings.preferences.starLeaderboard) return;
        settings.preferences.starPointsPending = Math.min(100_000, settings.preferences.starPointsPending + points);
        settings.save();
    }

    /** Client tick: sends waiting points now and then. */
    public static void tick() {
        var settings = KothClient.settings();
        if (settings == null || sending || !settings.preferences.starLeaderboard || settings.preferences.starPointsPending <= 0) return;
        long now = System.currentTimeMillis();
        if (now - lastReport < REPORT_EVERY_MS) return;
        lastReport = now;
        int points = Math.min(MAX_PER_REPORT, settings.preferences.starPointsPending);
        sending = true;
        KothCommunityConfigs.submitStars(settings, points).whenComplete((answer, failure) -> MinecraftClient.getInstance().execute(() -> {
            sending = false;
            if (failure != null) return;
            settings.preferences.starPointsPending = Math.max(0, settings.preferences.starPointsPending - points);
            settings.save();
        }));
    }

    /** The leaderboard screen. */
    public static final class BoardScreen extends Screen {
        private final Screen parent;
        private JsonObject board;
        private String status = "Loading...";
        private long opened;

        BoardScreen(Screen parent) {
            super(Text.literal("Star Leaderboard"));
            this.parent = parent;
        }

        @Override protected void init() {
            opened = System.nanoTime();
            if (board == null) refresh();
            var settings = KothClient.settings();
            int x = width / 2 - 150, by = height - 30;
            addDrawableChild(ButtonWidget.builder(Text.literal("Refresh"), b -> refresh()).dimensions(x, by, 96, 20).build());
            boolean joined = settings == null || settings.preferences.starLeaderboard;
            addDrawableChild(ButtonWidget.builder(Text.literal(joined ? "Leave leaderboard" : "Join leaderboard"), b -> {
                if (settings == null) return;
                settings.preferences.starLeaderboard = !settings.preferences.starLeaderboard;
                if (!settings.preferences.starLeaderboard) settings.preferences.starPointsPending = 0;
                settings.save();
                clearAndInit();
            }).dimensions(x + 102, by, 96, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(x + 204, by, 96, 20).build());
        }

        private void refresh() {
            var settings = KothClient.settings();
            if (settings == null) return;
            status = "Loading...";
            KothCommunityConfigs.starBoard(settings).whenComplete((answer, failure) -> MinecraftClient.getInstance().execute(() -> {
                if (failure != null || answer == null || !answer.isJsonObject()) {
                    status = "Couldn't load the leaderboard" + (failure != null && failure.getCause() != null ? ": " + failure.getCause().getMessage() : "");
                    return;
                }
                board = answer.getAsJsonObject();
                status = null;
            }));
        }

        @Override public void render(DrawContext g, int mouseX, int mouseY, float delta) {
            super.render(g, mouseX, mouseY, delta);
            var type = type();
            int accent = accent();
            float in = Math.min(1f, (System.nanoTime() - opened) / 1e9f / .3f);
            int w = 300, x = width / 2 - w / 2, top = 18, h = height - 56 - top;
            paint().fadingPanel(g, x - 10, top, w + 20, h, 10, 0xCC0E0A16, alpha(accent, .35f), Math.round(255 * in));
            type.draw(g, "★ Star Leaderboard", x, top + 10, 13, alpha(INK, in), true);
            var settings = KothClient.settings();
            String month = month(board);
            type.draw(g, month + "  ·  " + timeLeft(board), x, top + 27, 8, alpha(mix(MUTED, accent, .35f), in), false);
            int y = top + 44;
            if (board != null && board.has("lastWinner") && board.get("lastWinner").isJsonObject()) {
                var winner = board.getAsJsonObject("lastWinner");
                String line = "Last month's winner: " + text(winner.get("name"), "?") + " (" + text(winner.get("points"), "0") + " points) picks the next client idea";
                type.draw(g, type.fit(line, w, 8, false), x, y, 8, alpha(mix(accent, INK, .45f), in), false);
                y += 14;
            } else {
                type.draw(g, "Most points this month wins and picks an idea for the client", x, y, 8, alpha(MUTED, in), false);
                y += 14;
            }
            if (settings != null && !settings.preferences.starLeaderboard) {
                type.draw(g, "You are not on the leaderboard. Join to send your stars.", x, y, 8, alpha(MUTED, in), false);
                y += 14;
            } else if (settings != null && settings.preferences.starPointsPending > 0) {
                type.draw(g, settings.preferences.starPointsPending + " points waiting to upload", x, y, 8, alpha(MUTED, in), false);
                y += 14;
            }
            y += 4;
            if (status != null) { type.draw(g, status, x, y, 9, alpha(INK, in), false); return; }
            var top25 = board.getAsJsonArray("top");
            JsonObject you = board.has("you") && board.get("you").isJsonObject() ? board.getAsJsonObject("you") : null;
            int yourRank = you == null ? -1 : you.get("rank").getAsInt();
            if (top25 == null || top25.isEmpty()) {
                type.draw(g, "Nobody has caught a star this month yet. Be the first!", x, y, 9, alpha(INK, in), false);
                return;
            }
            int rowH = 13, maxRows = Math.max(1, (top + h - 30 - y) / rowH);
            for (int i = 0; i < Math.min(top25.size(), maxRows); i++) {
                var row = top25.get(i).getAsJsonObject();
                boolean mine = i + 1 == yourRank;
                int rankColor = i == 0 ? 0xFFFFD34D : i == 1 ? 0xFFD9DEE8 : i == 2 ? 0xFFE09A5A : MUTED;
                if (mine) paint().fadingPanel(g, x - 4, y - 2, w + 8, rowH, 4, alpha(accent, .22f), 0, Math.round(255 * in));
                type.draw(g, "#" + (i + 1), x, y, 9, alpha(rankColor, in), true);
                type.draw(g, type.fit(text(row.get("name"), "?"), 190, 9, mine), x + 34, y, 9, alpha(mine ? mix(accent, INK, .4f) : INK, in), mine);
                String points = text(row.get("points"), "0");
                type.draw(g, points, x + w - type.width(points, 9, true), y, 9, alpha(INK, in), true);
                y += rowH;
            }
            String footer = you == null ? board.get("players").getAsInt() + " players this month"
                : "You: #" + yourRank + " with " + you.get("points").getAsInt() + " points  ·  " + board.get("players").getAsInt() + " players";
            type.draw(g, footer, x, top + h - 16, 8, alpha(mix(MUTED, accent, .3f), in), true);
        }

        private static String text(JsonElement value, String fallback) {
            return value == null || value.isJsonNull() ? fallback : value.getAsString();
        }

        private static String month(JsonObject board) {
            try {
                YearMonth month = board != null ? YearMonth.parse(board.get("month").getAsString()) : YearMonth.now(ZoneOffset.UTC);
                return month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear();
            } catch (RuntimeException bad) {
                return "This month";
            }
        }

        private static String timeLeft(JsonObject board) {
            long end;
            if (board != null && board.has("endsAt") && !board.get("endsAt").isJsonNull()) end = board.get("endsAt").getAsLong();
            else end = YearMonth.now(ZoneOffset.UTC).plusMonths(1).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
            long left = end - Instant.now().toEpochMilli();
            if (left <= 0) return "ending now";
            long days = left / 86_400_000L, hours = left / 3_600_000L % 24;
            return days > 0 ? "ends in " + days + "d " + hours + "h" : "ends in " + hours + "h";
        }

        @Override public void close() { client.setScreen(parent); }
    }
}
