package dev.koth.hud.pill;

import dev.koth.hud.KothHudSymbols;
import dev.koth.module.KothSpotifyBridge;
import dev.koth.render.KothLiquidGlass;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;

import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalTime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * Top-centre status bar island: the clock drawn straight on the world, a dark pill with the now-playing cover,
 * title and an animated waveform, then an airplane glyph. With nothing playing the pill collapses (animated) and
 * only the clock and the plane remain.
 *
 * Measured on the 1920x1080 / GUI scale 2 reference (GUI units): island 106 x 15, clock Inter SemiBold 7 black,
 * pill 62 x 15 fully rounded, cover 8 x 8 (radius 2) at 4 from the pill's left edge, title 3 after the cover
 * (Inter SemiBold 7, heading tracking), waveform box 10 wide 6 after the title and 5 before the pill's right edge,
 * airplane 9 x 8 at 8 after the pill.
 */
public final class PillIsland {
    private PillIsland() {}

    /** {@code title} null: no song, the pill is closed. A paused song keeps the pill open. */
    public record Data(String clock, String title, Identifier cover, boolean playing) {}

    public static final int HEIGHT = 15;
    /** Clock and airplane: black, drawn without a pill. */
    public static final int GLYPH = 0xFF000000;
    /** Island pill: solved from the reference over the purple sky (observed 29,18,45 over 111,53,188). */
    public static final int FILL = 0xD10B0A0E;

    /** The title reads dimmer than the other pills. */
    private static final int TITLE = 0xFFCFC9D6;
    private static final int SIZE = 7;
    private static final int GAP = 8;
    private static final int PAD_LEFT = 4, ART = 8, ART_RADIUS = 2, ART_GAP = 3;
    private static final int WAVE_GAP = 4, WAVE_W = 10, PAD_RIGHT = 5;
    private static final int PLANE_W = 9, PLANE_H = 8;
    private static final int TITLE_MAX = 90;
    /** KothTypography heading tracking, see {@link KothTypography#heading}. */
    private static final float TRACKING = -.035f;
    private static final int WAVE_FRAMES = 32;
    private static final long WAVE_FRAME_NANOS = 45_000_000L;

    private static String clock = "";
    private static int clockMinute = -1;
    private static String fittedSource, fitted = "";
    private static int fittedWidth;
    private static float shown = -1;
    private static long lastAdvance;

    // ---- data -----------------------------------------------------------------------------------------------------
    public static Data sample(MinecraftClient mc) {
        var song = KothSpotifyBridge.snapshot();
        boolean active = song.duration() > 0;
        return new Data(clock(), active ? song.title() : null, song.cover(), active && KothSpotifyBridge.playing(song.playing()));
    }

    public static Data preview() {
        return new Data(clock(), "Song title", null, true);
    }

    private static String clock() {
        var now = LocalTime.now();
        int minute = now.getHour() * 60 + now.getMinute();
        if (minute != clockMinute) {
            clockMinute = minute;
            clock = String.format("%02d:%02d", now.getHour(), now.getMinute());
        }
        return clock;
    }

    // ---- layout ---------------------------------------------------------------------------------------------------
    public static int width(KothTypography type, Data data) {
        int pill = Math.round(advance(type, data));
        int gaps = pill > 0 ? GAP + Math.round(GAP * Math.min(1, pill / (float)HEIGHT)) : GAP;
        return type.width(data.clock(), SIZE, true) + gaps + pill + PLANE_W;
    }

    public static int height(Data data) {
        return HEIGHT;
    }

    private static String title(KothTypography type, Data data) {
        String source = data.title() == null ? "" : data.title();
        if (!source.equals(fittedSource)) {
            fittedSource = source;
            String fit = type.fit(source, TITLE_MAX, SIZE, true);
            fitted = fit;
            fittedWidth = trackedWidth(type, fit);
        }
        return fitted;
    }

    private static int trackedWidth(KothTypography type, String text) {
        int count = text.codePointCount(0, text.length());
        return type.width(text, SIZE, true) + Math.round(TRACKING * SIZE * count);
    }

    private static int pillWidth(KothTypography type, Data data) {
        if (data.title() == null) return 0;
        title(type, data);
        return PAD_LEFT + ART + ART_GAP + fittedWidth + WAVE_GAP + WAVE_W + PAD_RIGHT;
    }

    /** Animated pill width; idempotent within a frame because it steps by elapsed time. */
    private static float advance(KothTypography type, Data data) {
        int target = pillWidth(type, data);
        long now = System.nanoTime();
        if (shown < 0) shown = target;
        else {
            float dt = Math.min(.1f, (now - lastAdvance) / 1e9f);
            shown += (target - shown) * (1 - (float)Math.exp(-dt / .07f));
            if (Math.abs(target - shown) < .05f) shown = target;
        }
        lastAdvance = now;
        return shown;
    }

    // ---- drawing --------------------------------------------------------------------------------------------------
    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent, Data data) {
        int pill = Math.round(advance(type, data));
        int clockW = type.width(data.clock(), SIZE, true);
        int textY = Math.round(HEIGHT / 2f - type.capMiddle(SIZE, true));
        fitted(g, 0, -.25f, 1.035f, () -> type.draw(g, data.clock(), 0, textY, SIZE, GLYPH, true));

        int x = clockW + GAP;
        if (pill > 0) {
            float open = Math.min(1, pill / (float)HEIGHT);
            PillKit.card(g, paint, x, 0, pill, HEIGHT, HEIGHT / 2, scaleAlpha(FILL, open));
            int full = pillWidth(type, data);
            // Content only once the pill is (almost) wide enough, so nothing spills out while it grows / collapses.
            float reveal = full <= 0 ? 0 : Math.clamp((pill - (full - 12)) / 12f, 0, 1);
            if (reveal > 0) content(g, paint, type, data, x, textY, reveal);
            x += pill + Math.round(GAP * open);
        }

        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(.5f, -.5f);
        plane(g, paint, x, Math.round((HEIGHT - PLANE_H) / 2f), GLYPH);
        pose.popMatrix();
    }

    private static void content(DrawContext g, KothPaint paint, KothTypography type, Data data, int x, int textY, float alpha) {
        int artY = (HEIGHT - ART) / 2;
        if (data.cover() != null && alpha >= 1) KothLiquidGlass.artwork(g, data.cover(), x + PAD_LEFT, artY, ART, ART, ART_RADIUS);
        else {
            PillKit.card(g, paint, x + PAD_LEFT, artY, ART, ART, ART_RADIUS, scaleAlpha(0x33FFFFFF, alpha));
            KothHudSymbols.draw(g, KothHudSymbols.Symbol.MUSIC, x + PAD_LEFT + 1, artY + 1, ART - 2, scaleAlpha(PillKit.MUTED, alpha));
        }
        int textX = x + PAD_LEFT + ART + ART_GAP;
        String title = title(type, data);
        fitted(g, textX, .25f, 1.02f, () -> type.heading(g, title, textX, textY, SIZE, scaleAlpha(TITLE, alpha)));
        wave(g, paint, textX + fittedWidth + WAVE_GAP, (HEIGHT - 7) / 2, data.playing(), scaleAlpha(waveColor(), alpha));
    }

    /** Bar heights of the reference frame, and the sine phase that gives them at frame 0. */
    private static final double[] WAVE_PHASE = {1.0, 1.33, .32, .32, -1.05, -1.05};

    /**
     * Six round-capped bars, 1 wide and 1.7 apart, heights 1.75..5.25 (reference frame: 5, 5.25, 4, 4, 1.75, 1.75).
     * Animated through a small ring of cached frames; a paused song rests as six dots.
     */
    private static void wave(DrawContext g, KothPaint paint, int x, int y, boolean playing, int color) {
        int frame = playing ? (int)((System.nanoTime() / WAVE_FRAME_NANOS) % WAVE_FRAMES) : -1;
        PillKit.shape(g, paint, "pill/island/bars/" + frame, x, y, WAVE_W, 7, color, (g2, s) -> {
            double phase = frame / (double)WAVE_FRAMES * Math.PI * 2;
            for (int i = 0; i < 6; i++) {
                double h = frame < 0 ? 1.25 : 3.4 + 1.9 * Math.sin(phase * (1 + i % 3) + WAVE_PHASE[i]);
                g2.fill(new RoundRectangle2D.Double((.5 + i * 1.7) * s, (3.5 - h / 2) * s, s, h * s, .7 * s, .7 * s));
            }
        });
    }

    /** White with a hint of the cover's colour, at the dim strength measured on the reference. */
    private static int waveColor() {
        int accent = KothSpotifyBridge.coverAccent();
        int tint = 0xFFE5D5;
        if (accent != 0) {
            int r = 255 - (255 - (accent >> 16 & 255)) / 4, gr = 255 - (255 - (accent >> 8 & 255)) / 4, b = 255 - (255 - (accent & 255)) / 4;
            tint = r << 16 | gr << 8 | b;
        }
        return 0x52000000 | tint;
    }

    /** The reference face is slightly wider and lower than Inter at the same size: fitted around the line's middle. */
    private static void fitted(DrawContext g, float x, float dx, float sx, Runnable text) {
        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(x + dx, HEIGHT / 2f + .25f);
            pose.scale(sx, .965f);
            pose.translate(-x, -HEIGHT / 2f);
            text.run();
        } finally {
            pose.popMatrix();
        }
    }

    /** Solid airplane pointing right, traced from the reference (9 x 8, fuselage on the centre line). */
    private static void plane(DrawContext g, KothPaint paint, int x, int y, int color) {
        PillKit.shape(g, paint, "pill/island/plane", x, y, PLANE_W, PLANE_H, color, (g2, s) -> {
            g2.fill(new RoundRectangle2D.Double(.1 * s, 3.15 * s, 8.4 * s, 1.7 * s, 1.7 * s, 1.7 * s));
            g2.fill(new RoundRectangle2D.Double(0, 1.95 * s, .95 * s, 4.1 * s, .7 * s, .7 * s));
            for (int side = -1; side <= 1; side += 2) {
                Path2D.Double wing = new Path2D.Double();
                wing.moveTo(3.1 * s, (4 - side * .9) * s);
                wing.lineTo(2.0 * s, (4 - side * 3.7) * s);
                wing.quadTo(2.5 * s, (4 - side * 4.0) * s, 3.05 * s, (4 - side * 3.75) * s);
                wing.lineTo(5.7 * s, (4 - side * .9) * s);
                wing.closePath();
                g2.fill(wing);
            }
        });
    }

    private static int scaleAlpha(int color, float factor) {
        int alpha = Math.round((color >>> 24) * Math.clamp(factor, 0, 1));
        return alpha << 24 | color & 0xFFFFFF;
    }
}
