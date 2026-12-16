package dev.koth.hud.pill;

import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;

/**
 * Notification card: info icon in a darker square, title, body and the time.
 *
 * Measured on the reference (GUI units): card 175 x 26 radius 7.5, square 18 x 18 at (4, 4) radius 4, icon 9, title
 * Inter SemiBold 7, body Inter SemiBold 6, time Inter 6 ending 6 before the right edge. The card rests centred at y = 10, over
 * the island pill, whose top 3 units stay visible above it.
 */
public final class PillToast {
    private PillToast() {}

    public static final int MIN_WIDTH = 175, MAX_WIDTH = 260, HEIGHT = 26;
    /** Resting y of the card from the top of the screen. */
    public static final int TOP = 10;
    public static final long ENTER = 250_000_000L, EXIT = 190_000_000L;

    /** Observed 29,18,45 over the 109,51,185 sky. */
    public static final int FILL = 0xD10B0A0E;
    private static final int SQUARE = 0x2E000000;
    /** Text sits at 80% opacity in the reference (200,196,204 and 115,104,131 on the card). */
    private static final int INK = 0xCC000000 | PillKit.INK & 0xFFFFFF;
    private static final int TIME = 0xCC000000 | PillKit.MUTED & 0xFFFFFF;

    private static final int TEXT_X = 27, RIGHT = 6, TIME_GAP = 8;
    private static final int TITLE_SIZE = 7, BODY_SIZE = 6, TIME_SIZE = 6;
    public static final int SLIDE = 12;

    private static Locale clockLocale;
    private static DateTimeFormatter clockFormat;

    /** Current time in the system locale's short format, e.g. "7:48 p. m.". Take it once, when the notice is queued. */
    public static String now() {
        Locale locale = Locale.getDefault(Locale.Category.FORMAT);
        if (!locale.equals(clockLocale)) {
            clockLocale = locale;
            clockFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale);
        }
        // CLDR uses no-break and narrow no-break spaces, which not every font has.
        return LocalTime.now().format(clockFormat).replace('\u202F', ' ').replace('\u00A0', ' ');
    }

    /** Visibility 0..1 of a notice: eases in over ENTER, stays at 1, eases out over the last EXIT nanoseconds. */
    public static float progress(long age, long duration) {
        if (age < 0 || age >= duration) return 0;
        float in = 1 - Math.min(1, age / (float)ENTER);
        float out = 1 - Math.min(1, (duration - age) / (float)EXIT);
        return (1 - in * in * in) * (1 - out * out);
    }

    public static int width(KothTypography type, String title, String body, String time) {
        int top = type.width(title, TITLE_SIZE, true) + TIME_GAP + type.width(time, TIME_SIZE, false);
        int text = Math.max(top, type.width(body, BODY_SIZE, true));
        return Math.clamp(TEXT_X + text + RIGHT, MIN_WIDTH, MAX_WIDTH);
    }

    public static int height() { return HEIGHT; }

    /**
     * Draws with the top-left of the resting toast at (0, 0). {@code progress} is the visibility 0..1 (see
     * {@link #progress}): the toast slides down into place while it fades in.
     */
    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent,
                            String title, String body, String time, float progress) {
        progress = Math.clamp(progress, 0, 1);
        if (progress <= 0) return;
        int width = width(type, title, body, time);
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(0, -SLIDE * (1 - progress));

        PillKit.shape(g, paint, "pill/toast/card/" + width, 0, 0, width, HEIGHT, fade(FILL, progress),
            (g2, s) -> g2.fill(new RoundRectangle2D.Double(0, 0, width * s, HEIGHT * s, 15 * s, 15 * s)));
        PillKit.card(g, paint, 4, 4, 18, 18, 4, fade(SQUARE, progress));
        PillKit.shape(g, paint, "pill/toast/info", 4, 4, 18, 18, fade(INK, progress), PillToast::info);

        int timeX = width - RIGHT - type.width(time, TIME_SIZE, false);
        type.draw(g, type.fit(title, timeX - TIME_GAP - TEXT_X, TITLE_SIZE, true), TEXT_X, 5, TITLE_SIZE, fade(INK, progress), true);
        type.draw(g, time, timeX, 6, TIME_SIZE, fade(TIME, progress), false);
        // The body baseline is on a half unit in the reference.
        pose.translate(0, .5f);
        type.draw(g, type.fit(body, width - RIGHT - TEXT_X, BODY_SIZE, true), TEXT_X, 13, BODY_SIZE, fade(INK, progress), true);
        pose.popMatrix();
    }

    private static int fade(int color, float progress) {
        return Math.round((color >>> 24) * progress) << 24 | color & 0xFFFFFF;
    }

    /** Lucide "info" at size 9 with a 1.5 stroke, as vectors: its box needs a half-unit offset to be centred in the square. */
    private static void info(Graphics2D g2, double scale) {
        g2.scale(scale, scale);
        g2.translate(4.5, 4.5);
        g2.scale(9 / 24d, 9 / 24d);
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Ellipse2D.Double(2, 2, 20, 20));
        g2.draw(new Line2D.Double(12, 16, 12, 12));
        g2.draw(new Line2D.Double(12, 8, 12.01, 8));
    }
}
