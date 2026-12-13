package dev.koth.bots;

import static dev.koth.ui.menu.KothMenuStyle.INK;
import static dev.koth.ui.menu.KothMenuStyle.MUTED;
import static dev.koth.ui.menu.KothMenuStyle.accent;
import static dev.koth.ui.menu.KothMenuStyle.alpha;
import static dev.koth.ui.menu.KothMenuStyle.background;
import static dev.koth.ui.menu.KothMenuStyle.beginFrame;
import static dev.koth.ui.menu.KothMenuStyle.button;
import static dev.koth.ui.menu.KothMenuStyle.hover;
import static dev.koth.ui.menu.KothMenuStyle.mix;
import static dev.koth.ui.menu.KothMenuStyle.paint;
import static dev.koth.ui.menu.KothMenuStyle.type;

import dev.koth.ui.KothUiSounds;
import dev.koth.ui.menu.KothMenuSprites;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * The Elytra Pilot's trip summary in KOTH's look, shown in place of the engine's when a trip ends and logs you off:
 * the result, where you are, the route flown towards the destination and the trip's numbers, over the menu sky.
 * "Title Screen" and "Server List" go where the engine's buttons went.
 */
public final class BotTripScreen extends Screen {
    private static final String ENGINE_SCREEN = "dev.koth.engine.gui.ArrivalScreen";
    private static final int GOOD = 0xFF5BE08A, WARN = 0xFFFFB547;
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(?:\\.\\d+)?");

    private record Stat(String label, String value) {}

    private final Screen parent;
    private final boolean success;
    private final String headline, reason, where, destination;
    private final float progress;
    private final String flownText;
    private final List<Stat> stats = new ArrayList<>();
    private long openedAt;
    private boolean leaving;

    // Laid out each frame (in unscaled screen space, after the fit-to-screen scale).
    private float scale = 1, originX, originY;
    private int cardW, cardH;

    /** The engine's trip summary becomes KOTH's; anything else (or a summary KOTH can't read) passes through. */
    public static Screen replace(Screen screen) {
        if (screen == null || !ENGINE_SCREEN.equals(screen.getClass().getName())) return screen;
        try {
            Object stats = Peek.call(screen, "getTripStats");
            if (stats == null) return screen;
            Object parent = Peek.get(screen, "currentScreen");
            return new BotTripScreen(parent instanceof Screen s ? s : null, stats);
        } catch (RuntimeException | LinkageError error) {
            return screen;
        }
    }

    private BotTripScreen(Screen parent, Object trip) {
        super(Text.literal("Trip"));
        this.parent = parent;
        success = Peek.flag(trip, "success");
        String head = Peek.text(trip, "headline");
        headline = head == null || head.isBlank() ? (success ? "Destination Reached" : "Trip Stopped") : head;
        String why = Peek.text(trip, "reason");
        reason = why == null ? "" : why.replaceAll("§.", "").trim();
        int lx = Peek.integer(trip, "landX", 0), ly = Peek.integer(trip, "landY", 0), lz = Peek.integer(trip, "landZ", 0);
        String dimension = Peek.text(trip, "dimension");
        double offBy = Peek.decimal(trip, "offBy", -1);
        String place = (success ? "Landed at " : "Stopped at ") + lx + ", " + ly + ", " + lz
            + (dimension == null || dimension.isBlank() ? "" : "  ·  " + dimension);
        if (success && offBy >= 0) place += "  ·  " + distance(offBy) + " from target";
        where = place;
        String dest = Peek.text(trip, "destination");
        destination = dest == null || dest.isBlank() ? "Destination" : dest.trim();

        double flown = Math.max(0, Peek.decimal(trip, "flownBlocks", 0));
        long seconds = Math.max(0, Peek.whole(trip, "seconds", 0));
        double left = success ? 0 : remaining(destination, lx, lz);
        progress = success ? 1 : (float) (flown + left <= 0 ? 0 : flown / (flown + left));
        flownText = distance(flown);

        stats.add(new Stat("Distance flown", distance(flown)));
        stats.add(new Stat("Flight time", time(seconds)));
        stats.add(new Stat("Average speed", speed(seconds <= 0 ? 0 : flown / seconds)));
        stats.add(new Stat("Top speed", speed(Peek.decimal(trip, "topSpeedBps", 0))));
        stats.add(new Stat("Rockets used", String.valueOf(Peek.integer(trip, "rocketsUsed", 0))));
        stats.add(new Stat("XP bottles used", String.valueOf(Peek.integer(trip, "xpUsed", 0))));
        stats.add(new Stat("Pit stops", String.valueOf(Peek.integer(trip, "pitStops", 0))));
        stats.add(new Stat("Spent", money(Peek.whole(trip, "spent", 0))));
    }

    @Override public boolean shouldPause() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        if (openedAt == 0) {
            openedAt = System.nanoTime();
            if (success) KothUiSounds.sparkle();
            else KothUiSounds.panelOpen();
        }
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        beginFrame();
        background(g, width, height, mouseX, mouseY);
    }

    private float intro(double delay) {
        double t = (System.nanoTime() - openedAt) / 1e9;
        return (float) (1 - Math.pow(1 - Math.clamp((t - delay) / .5, 0, 1), 4));
    }

    private int columns() { return cardW >= 380 ? 4 : 2; }

    private void layout() {
        cardW = Math.min(440, width - 24);
        int rows = (stats.size() + columns() - 1) / columns();
        cardH = 18 + 34 + 10 + 16 + 13 + (reason.isEmpty() || success ? 0 : 13) + 14 + 42 + 12 + rows * 36 + 6 + 26 + 18;
        scale = Math.min(1, (height - 16) / (float) cardH);
        originX = width / 2f - cardW * scale / 2;
        originY = height / 2f - cardH * scale / 2;
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        if (openedAt == 0) openedAt = System.nanoTime();
        layout();
        var type = type();
        var paint = paint();
        int accent = accent();
        int tone = success ? GOOD : WARN;
        int c1 = 0xFF000000 | BotSuite.Kind.ELYTRA_PILOT.color, c2 = 0xFF000000 | BotSuite.Kind.ELYTRA_PILOT.color2;
        double t = (System.nanoTime() - openedAt) / 1e9;
        float mx = (mouseX - originX) / scale, my = (mouseY - originY) / scale;

        g.fill(0, 0, width, height, alpha(0xFF05030A, .4f * intro(0)));
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(originX, originY + 10 * (1 - intro(0)) * scale);
        m.scale(scale, scale);

        float a = intro(0);
        int op = Math.round(255 * a);
        // Card: soft tone glow behind, the glass and a lit top edge.
        paint.softGlow(g, cardW / 2, 40, Math.min(cardW, 300), tone, Math.round(70 * a));
        paint.fadingPanel(g, 0, 0, cardW, cardH, 12, 0xD80E0A16, 0x2EFFFFFF, op);
        for (int i = 0; i < cardW - 40; i++) {
            float f = 1 - Math.abs(i / (float) (cardW - 40) - .5f) * 2;
            g.fill(20 + i, 0, 21 + i, 1, alpha(mix(accent, tone, i / (float) cardW), .7f * a * f));
        }

        // Status badge.
        int cx = cardW / 2, y = 18;
        float pulse = (float) (.5 + .5 * Math.sin(t * 2.4));
        float ring = (float) ((t * .6) % 1);
        paint.softGlow(g, cx, y + 17, 70, tone, Math.round((90 + 50 * pulse) * a));
        paint.softRing(g, cx, y + 17, Math.round(36 + ring * 34), tone, Math.round(140 * (1 - ring) * a));
        paint.fadingPanel(g, cx - 17, y, 34, 34, 17, tone, 0x55FFFFFF, op);
        if (success) {
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.SPARKLE, cx, y + 17, 20, alpha(0xFFFFFFFF, a));
        } else {
            type.draw(g, "!", cx - type.width("!", 18, true) / 2, y + 6, 18, alpha(0xFFFFFFFF, a), true);
        }
        y += 34 + 10;

        // Title, place and reason.
        float ta = intro(.08);
        centered(g, headline, cx, y, 16, alpha(INK, ta), true);
        y += 16 + 4;
        centered(g, type.fit(where, cardW - 40, 9, false), cx, y, 9, alpha(MUTED, ta), false);
        y += 13;
        if (!success && !reason.isEmpty()) {
            centered(g, type.fit(reason, cardW - 40, 9, true), cx, y, 9, alpha(mix(WARN, 0xFFFFFFFF, .15f), ta), true);
            y += 13;
        }
        y += 14;

        // Route: the part flown is lit in the pilot's colours, the rest waits dashed.
        float ra = intro(.16);
        int rx0 = 26, rx1 = cardW - 26, ry = y + 12;
        float shown = progress * ease(Math.clamp((t - .25) / 1.1, 0, 1));
        int px = Math.round(rx0 + (rx1 - rx0) * shown);
        for (int x = rx0; x <= rx1; x++) {
            float u = (x - rx0) / (float) (rx1 - rx0);
            int yy = Math.round(ry - (float) Math.sin(u * Math.PI) * 7);
            if (x <= px) {
                int col = mix(c1, c2, u);
                g.fill(x, yy - 1, x + 1, yy + 1, alpha(col, ra));
                g.fill(x, yy - 2, x + 1, yy + 2, alpha(col, .18f * ra));
            } else if ((x - rx0) % 7 < 3) {
                g.fill(x, yy, x + 1, yy + 1, alpha(0xFFFFFFFF, .28f * ra));
            }
        }
        // Light running along the flown part.
        if (px > rx0 + 4) {
            float run = (float) ((t * .45) % 1);
            int sx = Math.round(rx0 + (px - rx0) * run);
            int sy = Math.round(ry - (float) Math.sin((sx - rx0) / (float) (rx1 - rx0) * Math.PI) * 7);
            paint.softGlow(g, sx, sy, 16, 0xFFFFFFFF, Math.round(150 * ra * (float) Math.sin(run * Math.PI)));
        }
        int startY = ry;
        paint.fadingPanel(g, rx0 - 3, startY - 3, 6, 6, 3, mix(c1, 0xFFFFFFFF, .3f), 0, Math.round(255 * ra));
        int endY = ry;
        paint.softRing(g, rx1, endY, 18, success ? GOOD : c2, Math.round(200 * ra));
        paint.fadingPanel(g, rx1 - 3, endY - 3, 6, 6, 3, success ? GOOD : c2, 0, Math.round(255 * ra));
        int markY = Math.round(ry - (float) Math.sin((px - rx0) / (float) (rx1 - rx0) * Math.PI) * 7);
        paint.softGlow(g, px, markY, Math.round(26 + 8 * pulse), tone, Math.round(200 * ra));
        paint.fadingPanel(g, px - 4, markY - 4, 8, 8, 4, 0xFFFFFFFF, alpha(tone, .9f), Math.round(255 * ra));
        int ly = ry + 12;
        type.draw(g, "Start", rx0 - 4, ly, 8, alpha(MUTED, ra), false);
        centered(g, flownText + " flown", (rx0 + rx1) / 2, ly, 8, alpha(mix(MUTED, INK, .4f), ra), false);
        String dest = type.fit(destination, (rx1 - rx0) / 2 - 10, 8, true);
        type.draw(g, dest, rx1 + 4 - type.width(dest, 8, true), ly, 8, alpha(INK, ra), true);
        y += 42;
        g.fill(20, y, cardW - 20, y + 1, alpha(0xFFFFFFFF, .07f * ra));
        y += 12;

        // Stats.
        int cols = columns(), gap = 6;
        int tileW = (cardW - 40 - gap * (cols - 1)) / cols, tileH = 30;
        for (int i = 0; i < stats.size(); i++) {
            Stat stat = stats.get(i);
            float sa = intro(.22 + i * .04);
            int tx = 20 + (i % cols) * (tileW + gap), ty = y + (i / cols) * (tileH + gap);
            m.pushMatrix();
            m.translate(0, 6 * (1 - sa));
            paint.fadingPanel(g, tx, ty, tileW, tileH, 7, 0x9E171221, 0x1FFFFFFF, Math.round(255 * sa));
            int dot = mix(c1, c2, i / (float) Math.max(1, stats.size() - 1));
            paint.fadingPanel(g, tx + 7, ty + 9, 12, 12, 4, alpha(dot, .18f), alpha(dot, .45f), Math.round(255 * sa));
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.DOT, tx + 13, ty + 15, 4, alpha(dot, sa));
            type.draw(g, type.fit(stat.label(), tileW - 30, 7, false), tx + 25, ty + 6, 7, alpha(MUTED, sa), false);
            type.draw(g, type.fit(stat.value(), tileW - 30, 11, true), tx + 25, ty + 15, 11, alpha(INK, sa), true);
            m.popMatrix();
        }
        y += ((stats.size() + cols - 1) / cols) * (tileH + gap) + 6;

        // Buttons.
        float ba = intro(.4);
        int bw = (cardW - 40 - 8) / 2, bh = 26;
        int b1 = 20, b2 = 20 + bw + 8;
        boolean h1 = inside(mx, my, b1, y, bw, bh), h2 = inside(mx, my, b2, y, bw, bh);
        button(g, "trip.title", b1, y, bw, bh, h1, false, true, ba);
        centered(g, "Title Screen", b1 + bw / 2, y + 8, 10, alpha(INK, ba), true);
        float glow = hover("trip.servers", h2);
        if (glow > .01f) paint.fadingPanel(g, b2 - 4, y - 2, bw + 8, bh + 8, 10, alpha(accent, .2f), 0, Math.round(255 * ba * glow));
        paint.fadingPanel(g, b2, y, bw, bh, 7, accent, 0x40FFFFFF, Math.round(255 * ba));
        if (glow > .01f) paint.fadingPanel(g, b2, y, bw, bh, 7, mix(accent, 0xFFFFFFFF, .16f), 0x66FFFFFF, Math.round(255 * ba * glow));
        centered(g, "Server List", b2 + bw / 2, y + 8, 10, alpha(0xFFFFFFFF, ba), true);
        buttonsY = y;
        buttonW = bw;
        m.popMatrix();
    }

    private int buttonsY, buttonW;

    private void centered(DrawContext g, String text, int cx, int y, int size, int color, boolean bold) {
        type().draw(g, text, cx - type().width(text, size, bold) / 2, y, size, color, bold);
    }

    private static boolean inside(float x, float y, int bx, int by, int bw, int bh) {
        return x >= bx && x < bx + bw && y >= by && y < by + bh;
    }

    private static float ease(double t) {
        return (float) (1 - Math.pow(1 - Math.clamp(t, 0, 1), 3));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && buttonW > 0) {
            float x = (float) ((click.x() - originX) / scale), y = (float) ((click.y() - originY) / scale);
            if (inside(x, y, 20, buttonsY, buttonW, 26)) { KothUiSounds.click(); titleScreen(); return true; }
            if (inside(x, y, 28 + buttonW, buttonsY, buttonW, 26)) { KothUiSounds.click(); serverList(); return true; }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) { titleScreen(); return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { serverList(); return true; }
        return super.keyPressed(input);
    }

    private void titleScreen() {
        if (leaving || client == null) return;
        leaving = true;
        client.setScreen(new TitleScreen());
    }

    private void serverList() {
        if (leaving || client == null) return;
        leaving = true;
        client.setScreen(parent instanceof MultiplayerScreen ? parent : new MultiplayerScreen(new TitleScreen()));
    }

    // ------------------------------------------------------------------ numbers

    /** Blocks still to go: from where you stopped to the destination's X and Z (taken from its text). */
    private static double remaining(String destination, int x, int z) {
        List<Double> numbers = new ArrayList<>();
        Matcher match = NUMBER.matcher(destination);
        while (match.find()) numbers.add(Double.parseDouble(match.group()));
        if (numbers.size() < 2) return 0;
        double dx = numbers.get(0), dz = numbers.get(numbers.size() >= 3 ? 2 : 1);
        return Math.sqrt((dx - x) * (dx - x) + (dz - z) * (dz - z));
    }

    private static String distance(double blocks) {
        if (blocks >= 1000) return String.format(Locale.ROOT, "%.1f km", blocks / 1000);
        return Math.round(blocks) + " m";
    }

    private static String time(long seconds) {
        if (seconds >= 3600) return seconds / 3600 + "h " + (seconds % 3600) / 60 + "m";
        if (seconds >= 60) return seconds / 60 + "m " + String.format(Locale.ROOT, "%02ds", seconds % 60);
        return seconds + "s";
    }

    private static String speed(double bps) {
        return String.format(Locale.ROOT, "%.1f b/s", Math.max(0, bps));
    }

    private static String money(long value) {
        if (value >= 1_000_000_000L) return String.format(Locale.ROOT, "$%.1fB", value / 1e9);
        if (value >= 1_000_000L) return String.format(Locale.ROOT, "$%.1fM", value / 1e6);
        if (value >= 1_000L) return String.format(Locale.ROOT, "$%.1fK", value / 1e3);
        return "$" + value;
    }
}
