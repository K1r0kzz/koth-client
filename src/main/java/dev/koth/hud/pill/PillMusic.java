package dev.koth.hud.pill;

import dev.koth.hud.KothReferenceHud;
import dev.koth.module.KothSpotifyAudio;
import dev.koth.module.KothSpotifyBridge;
import dev.koth.module.KothSpotifyVolume;
import dev.koth.render.KothLiquidGlass;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * The music player card: cover, title, artist, waveform, progress and transport controls.
 *
 * Vector geometry is written in reference pixels (half a GUI unit) from the card's top-left corner, exactly as
 * measured in the 1920x1080 screenshot.
 *
 * The little waveform moves with Spotify's real loudness. With the chat open the buttons and the progress bar work, and
 * the wheel over the buttons changes Spotify's volume.
 */
public final class PillMusic {
    private PillMusic() {}

    /** The player itself; the lyrics add to the height, see {@link #height}. */
    public static final int HEIGHT = 75;
    private static final int WIDTH = 160, RADIUS = 9;
    /** Added to the width while lyrics show, so the taller card keeps its flat shape. */
    private static final int LYRICS_WIDTH = 20;
    private static final int FILL = 0xC9090B0A;
    private static final int WHITE = 0xFFFFFFFF;
    /** Secondary text is translucent white, so it picks up the colour of the card under it. */
    private static final int SOFT = 0x83FFFFFF;
    private static final int TRACK = 0x4CFFFFFF;
    /** Drawn over the track; both together give the measured 70% white. */
    private static final int PROGRESS = 0x94FFFFFF;

    private static final int ART = 26, ART_Y = 7, ART_RADIUS = 3;
    private static final float ART_X = 6.5f;
    private static final int TEXT_X = 40, TITLE_Y = 8, ARTIST_Y = 18, TEXT_RIGHT = 133;
    private static final int TIME_Y = 38, TIME_SIZE = 6, TIME_LEFT = 8, TIME_RIGHT = 149;
    private static final int BAR_Y = 40;

    public enum Action { NONE, PREVIOUS, TOGGLE, NEXT, REPEAT, SEEK }

    public record Data(String title, String artist, Identifier cover, long position, long duration, boolean playing) {
        public float progress() {
            return duration <= 0 ? 0 : Math.clamp(position / (float)duration, 0, 1);
        }
    }

    private static final Data PREVIEW = new Data("Song title", "Artist", null, 33_000, 101_000, true);

    /** Bar ends of the last draw (reference pixels): they follow the width of the time labels. */
    private static int barLeft = 49, barRight = 269;

    /** The song the Spotify bridge reports, or null when there is none. */
    public static Data sample() {
        var song = KothSpotifyBridge.snapshot();
        if (song.duration() <= 0) return null;
        return new Data(text(song.title()), text(song.artist()), song.cover(), song.position(), song.duration(),
            KothSpotifyBridge.playing(song.playing()));
    }

    public static Data preview() {
        return PREVIEW;
    }

    public static int width() {
        return WIDTH + extra();
    }

    /** Always even, so the centred controls stay on whole units. */
    private static int extra() {
        return Math.round(LYRICS_WIDTH / 2f * PillLyrics.open()) * 2;
    }

    public static int height() {
        return HEIGHT + PillLyrics.height();
    }

    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent, Data data) {
        int height = height(), extra = extra(), width = WIDTH + extra;
        backdrop(g, width, height);
        PillKit.card(g, paint, 0, 0, width, height, RADIUS, FILL);

        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(0, HEIGHT - PillLyrics.TUCK);
        PillLyrics.draw(g, paint, type, width);
        pose.popMatrix();
        long now = System.nanoTime();
        boolean live = data != PREVIEW;
        // A new song: the cover settles into place and the names glide in.
        float arrive = live ? ease((now - KothSpotifyBridge.trackChangedAt()) / 380e6f) : 1;
        pose.pushMatrix();
        pose.translate(ART_X, 0);
        zoom(pose, ART / 2f, ART_Y + ART / 2f, .86f + .14f * arrive);
        if (data.cover() != null) {
            KothLiquidGlass.artwork(g, data.cover(), 0, ART_Y, ART, ART, ART_RADIUS);
        } else {
            PillKit.card(g, paint, 0, ART_Y, ART, ART, ART_RADIUS, 0x1EFFFFFF);
            PillKit.icon(g, paint, PillKit.Icons.AUDIO_LINES, 7, ART_Y + 7, 12, SOFT);
        }
        pose.popMatrix();

        int room = TEXT_RIGHT + extra - TEXT_X;
        pose.pushMatrix();
        pose.translate(TEXT_X + 7 * (1 - arrive), 0);
        title(g, type, data.title(), room, arrive, live, now);
        float volume = KothSpotifyVolume.volume();
        boolean loudness = live && now - volumeAt < 1_400_000_000L && volume >= 0;
        type.draw(g, type.fit(loudness ? "Volume " + Math.round(volume * 100) + "%" : data.artist(), room, PillKit.SMALL, true),
            0, ARTIST_Y, PillKit.SMALL, fade(loudness ? WHITE : SOFT, arrive), true);
        pose.popMatrix();
        Action over = live ? hitTest(hoverX, hoverY) : Action.NONE;
        int mode = live ? KothSpotifyBridge.repeatMode() : -1;
        pose.pushMatrix();
        pose.translate(extra, 0);
        if (live) KothSpotifyAudio.touch();
        if (live && KothSpotifyAudio.volume() >= 0) meter(g, paint, data.playing(), now);
        else vector(g, paint, "wave", 137, 10, 11, 8, WHITE, PillMusic::wave);
        button(pose, 139.9f, over == Action.REPEAT, KothSpotifyBridge.Control.REPEAT, now);
        vector(g, paint, "repeat", 135, 54, 10, 8, mode == 0 && over != Action.REPEAT ? SOFT : WHITE, PillMusic::repeat);
        if (mode == 1) type.draw(g, "1", 145, 51, 5, WHITE, true);
        pose.popMatrix();
        pose.popMatrix();

        String elapsed = clock(data.position()), total = clock(data.duration());
        int totalWidth = type.width(total, TIME_SIZE, true), timeRight = TIME_RIGHT + extra;
        boolean seeking = over == Action.SEEK;
        type.draw(g, seeking ? clock(seekPosition(data, hoverX)) : elapsed, TIME_LEFT, TIME_Y, TIME_SIZE, seeking ? WHITE : SOFT, true);
        type.draw(g, total, timeRight - totalWidth, TIME_Y, TIME_SIZE, SOFT, true);
        barLeft = (TIME_LEFT + type.width(elapsed, TIME_SIZE, true)) * 2 + 5;
        barRight = (timeRight - totalWidth) * 2 - 7;
        bar(g, paint, data.progress());
        if (seeking) {
            // Where a click would jump to, and the handle of the bar.
            strip(g, paint, (int)Math.round(Math.clamp(hoverX * 2, barLeft, barRight)) - barLeft, 0x40FFFFFF);
            pose.pushMatrix();
            pose.translate((barLeft + (barRight - barLeft) * data.progress()) / 2f, 41.75f);
            PillKit.dot(g, paint, 0, 0, 3.8f, WHITE);
            pose.popMatrix();
        }

        pose.pushMatrix();
        pose.translate(extra / 2f, 0);
        button(pose, 47.4f, over == Action.PREVIOUS, KothSpotifyBridge.Control.PREVIOUS, now);
        vector(g, paint, "rewind", 39, 52, 17, 13, WHITE, PillMusic::rewind);
        pose.popMatrix();
        button(pose, 80, over == Action.TOGGLE, KothSpotifyBridge.Control.TOGGLE, now);
        if (data.playing()) vector(g, paint, "pause", 73, 50, 13, 17, WHITE, PillMusic::pause);
        else vector(g, paint, "play", 72, 49, 16, 19, WHITE, PillMusic::play);
        pose.popMatrix();
        button(pose, 112.1f, over == Action.NEXT, KothSpotifyBridge.Control.NEXT, now);
        vector(g, paint, "forward", 104, 52, 17, 13, WHITE, PillMusic::forward);
        pose.popMatrix();
        pose.popMatrix();
    }

    // ---- cursor ---------------------------------------------------------------------------------------------------

    private static double hoverX = -1, hoverY = -1;
    private static long volumeAt;

    /** The cursor in card units while the chat is open, or -1. */
    public static void hover(double x, double y) {
        hoverX = x;
        hoverY = y;
    }

    /** The wheel over the buttons changes Spotify's own volume. False when it means something else. */
    public static boolean scroll(double x, double y, double amount) {
        if (amount == 0 || !KothReferenceHud.flag("Scroll Volume", true) || Math.abs(y - 58.25) > 9 || x < 8 || x > width() - 8) return false;
        KothSpotifyVolume.refresh();
        KothSpotifyVolume.adjust(amount > 0 ? .05f : -.05f);
        volumeAt = System.nanoTime();
        return true;
    }

    /** Opens a pose for one button: a little larger under the cursor, dips when pressed. The caller pops it. */
    private static void button(org.joml.Matrix3x2fStack pose, float cx, boolean over, KothSpotifyBridge.Control control, long now) {
        float pressed = KothSpotifyBridge.lastControl() == control ? 1 - ease((now - KothSpotifyBridge.lastControlAt()) / 260e6f) : 0;
        pose.pushMatrix();
        zoom(pose, cx, 58.25f, (over ? 1.12f : 1) * (1 - .2f * pressed));
    }

    private static void zoom(org.joml.Matrix3x2fStack pose, float cx, float cy, float size) {
        pose.translate(cx, cy);
        pose.scale(size, size);
        pose.translate(-cx, -cy);
    }

    // ---- moving parts ---------------------------------------------------------------------------------------------

    /** A title wider than its place rests, then glides through and comes round again, soft at both edges. */
    private static void title(DrawContext g, KothTypography type, String title, int room, float arrive, boolean live, long now) {
        int full = type.width(title, PillKit.TEXT, true);
        if (full <= room || !live || !KothReferenceHud.flag("Scrolling Title", true)) {
            type.draw(g, type.fit(title, room, PillKit.TEXT, true), 0, TITLE_Y, PillKit.TEXT, fade(WHITE, arrive), true);
            return;
        }
        float loop = full + 20, rest = 2.4f, speed = 17;
        double at = (now - KothSpotifyBridge.trackChangedAt()) / 1e9 % (loop / speed + rest);
        float offset = at < rest ? 0 : (float)(at - rest) * speed;
        var pose = g.getMatrices();
        for (int copy = 0; copy < 2; copy++) {
            float start = copy * loop - offset;
            if (start > room || start + full < 0) continue;
            pose.pushMatrix();
            pose.translate(start, 0);
            type.drawShaded(g, title, 0, TITLE_Y, PillKit.TEXT, true, column -> {
                float x = start + column, in = offset == 0 ? 1 : Math.clamp(x / 6, 0, 1);
                return fade(WHITE, arrive * in * Math.clamp((room - x) / 6, 0, 1));
            });
            pose.popMatrix();
        }
    }

    private static final int BARS = 6;
    private static final float[] bars = new float[BARS];
    /** Spotify's last loudness readings, one every {@link #STEP}; each bar shows an older one, so beats run through. */
    private static final float[] heard = new float[BARS];
    private static final long STEP = 38_000_000L;
    private static float loudest = .1f, peak;
    private static long steppedAt, meterFrame;

    /** The waveform of the card, alive: same bars, same place, as tall as the music is loud. */
    private static void meter(DrawContext g, KothPaint paint, boolean playing, long now) {
        float dt = meterFrame == 0 ? 0 : Math.min(.1f, (now - meterFrame) / 1e9f), level = playing ? KothSpotifyAudio.level() : 0;
        meterFrame = now;
        peak = Math.max(peak, level);
        if (now - steppedAt >= STEP) {
            steppedAt = now;
            // Quiet songs fill the bars too: heights follow the loudest moment of the last seconds.
            loudest = Math.max(Math.max(.06f, peak), loudest * .996f);
            System.arraycopy(heard, 0, heard, 1, BARS - 1);
            heard[0] = (float)Math.pow(peak / loudest, 1.8);
            peak = 0;
        }
        var pose = g.getMatrices();
        for (int i = 0; i < BARS; i++) {
            // Up fast, down softly.
            bars[i] += (heard[i] - bars[i]) * (1 - (float)Math.exp(-dt * (heard[i] > bars[i] ? 38 : 13)));
            pose.pushMatrix();
            pose.translate((276.5f + i * 3.328f) / 2, 13.75f);
            pose.scale(1, .19f + .81f * bars[i]);
            PillKit.shape(g, paint, "pill/music/meter", -1, -3, 2, 6, WHITE, (g2, s) -> {
                g2.scale(s / 2, s / 2);
                g2.fill(new Rectangle2D.Double(1.1, .75, 1.8, 10.5));
            });
            pose.popMatrix();
        }
    }

    private static float ease(float t) {
        float left = 1 - Math.clamp(t, 0, 1);
        return 1 - left * left * left;
    }

    private static int fade(int color, float amount) {
        return Math.round((color >>> 24) * Math.clamp(amount, 0, 1)) << 24 | color & 0xFFFFFF;
    }

    /** What is under the cursor, in the card's own GUI units (origin at its top-left corner). */
    public static Action hitTest(double mouseX, double mouseY) {
        int extra = extra();
        double centred = mouseX - extra / 2.0;
        if (mouseX < 0 || mouseY < 0 || mouseX >= WIDTH + extra || mouseY >= HEIGHT) return Action.NONE;
        if (Math.abs(mouseY - 58.25) <= 9) {
            if (Math.abs(centred - 47.4) <= 10) return Action.PREVIOUS;
            if (Math.abs(centred - 80) <= 9) return Action.TOGGLE;
            if (Math.abs(centred - 112.1) <= 10) return Action.NEXT;
            if (Math.abs(mouseX - extra - 139.9) <= 7) return Action.REPEAT;
        }
        if (KothReferenceHud.flag("Click To Seek", true) && Math.abs(mouseY - 41.75) <= 4 && mouseX * 2 >= barLeft - 2 && mouseX * 2 <= barRight + 2) return Action.SEEK;
        return Action.NONE;
    }

    /** The song position in milliseconds that {@link Action#SEEK} at this x means. */
    public static long seekPosition(Data data, double mouseX) {
        double at = Math.clamp((mouseX * 2 - barLeft) / Math.max(1, barRight - barLeft), 0.0, 1.0);
        return Math.round(data.duration() * at);
    }

    /**
     * The blurred scene behind the card. The glass panel is drawn larger than the card and scissored, which leaves
     * its bright rim outside; the stepped insets stay inside the rounded corners. No live scene: nothing is drawn.
     */
    private static void backdrop(DrawContext g, int width, int height) {
        glass(g, width, height, 5, 1);
        glass(g, width, height, 1, 5);
        glass(g, width, height, 0, RADIUS);
    }

    private static void glass(DrawContext g, int width, int height, int insetX, int insetY) {
        g.enableScissor(insetX, insetY, width - insetX, height - insetY);
        KothLiquidGlass.draw(g, -20, -20, width + 40, height + 40, 0, 0xFF000000 | FILL & 0xFFFFFF, 0, 255);
        g.disableScissor();
    }

    private static void bar(DrawContext g, KothPaint paint, float progress) {
        int length = barRight - barLeft;
        if (length < 8) return;
        strip(g, paint, length, TRACK);
        // Whole reference pixels keep the number of cached bitmaps bounded by the length of the bar.
        strip(g, paint, Math.round(length * progress), PROGRESS);
    }

    private static void strip(DrawContext g, KothPaint paint, int pixels, int color) {
        if (pixels < 1) return;
        int left = barLeft, x = left / 2, w = (left + pixels + 1) / 2 - x;
        vector(g, paint, "bar/" + left + "/" + pixels, x, BAR_Y, w, 4, color, g2 -> strip(g2, left, pixels));
    }

    static void strip(Graphics2D g2, int left, int pixels) {
        g2.fill(new RoundRectangle2D.Double(left, 80.35, pixels, 6.3, 4.4, 4.4));
    }

    private static void vector(DrawContext g, KothPaint paint, String key, int x, int y, int w, int h, int color, Consumer<Graphics2D> painter) {
        PillKit.shape(g, paint, "pill/music/" + key, x, y, w, h, color, (g2, s) -> {
            g2.scale(s / 2, s / 2);
            g2.translate(-x * 2, -y * 2);
            painter.accept(g2);
        });
    }

    static void wave(Graphics2D g2) {
        double[] centres = {276.5, 279.86, 283.14, 286.5, 289.86, 293.14};
        double[] heights = {10, 10.5, 8, 8, 3.2, 3.2};
        for (int i = 0; i < centres.length; i++) {
            g2.fill(new Rectangle2D.Double(centres[i] - .9, 27.5 - heights[i] / 2, 1.8, heights[i]));
        }
    }

    static void pause(Graphics2D g2) {
        g2.fill(new RoundRectangle2D.Double(149.36, 102.88, 8.58, 27.24, 4.6, 4.6));
        g2.fill(new RoundRectangle2D.Double(161.06, 102.88, 8.58, 27.24, 4.6, 4.6));
    }

    static void play(Graphics2D g2) {
        triangle(g2, 173.5, 149, 14.2);
    }

    static void rewind(Graphics2D g2) {
        triangle(g2, 80.33, 95.82, 8.93);
        triangle(g2, 93.8, 109.16, 8.93);
    }

    static void forward(Graphics2D g2) {
        triangle(g2, 225.34, 209.85, 8.93);
        triangle(g2, 238.53, 223.17, 8.93);
    }

    /** An isosceles triangle pointing from {@code back} to {@code tip} on the controls' centre line, corners rounded. */
    private static void triangle(Graphics2D g2, double tip, double back, double half) {
        double[][] points = {{tip, 116.5}, {back, 116.5 - half}, {back, 116.5 + half}};
        double cut = 3.2;
        Path2D path = new Path2D.Double();
        for (int i = 0; i < 3; i++) {
            double[] at = points[i], before = points[(i + 2) % 3], after = points[(i + 1) % 3];
            double in = cut / Math.hypot(before[0] - at[0], before[1] - at[1]);
            double out = cut / Math.hypot(after[0] - at[0], after[1] - at[1]);
            double x = at[0] + (before[0] - at[0]) * in, y = at[1] + (before[1] - at[1]) * in;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
            path.quadTo(at[0], at[1], at[0] + (after[0] - at[0]) * out, at[1] + (after[1] - at[1]) * out);
        }
        path.closePath();
        g2.fill(path);
    }

    static void repeat(Graphics2D g2) {
        g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D path = new Path2D.Double();
        path.moveTo(273.4, 115.9);
        path.lineTo(273.4, 115.2);
        path.quadTo(273.4, 113.2, 275.4, 113.2);
        path.lineTo(285.6, 113.2);
        path.moveTo(282.6, 111.1);
        path.lineTo(285.6, 113.2);
        path.lineTo(282.6, 115.4);
        path.moveTo(285.4, 117.1);
        path.lineTo(285.4, 117.6);
        path.quadTo(285.4, 119.6, 283.4, 119.6);
        path.lineTo(273.4, 119.6);
        path.moveTo(276.3, 117.3);
        path.lineTo(273.4, 119.6);
        path.lineTo(276.3, 121.9);
        g2.draw(path);
    }

    static String clock(long millis) {
        long seconds = Math.max(0, millis) / 1000;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
