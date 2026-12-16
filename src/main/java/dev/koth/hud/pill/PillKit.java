package dev.koth.hud.pill;

import dev.koth.render.KothPaint;
import dev.koth.render.KothRasterQuality;
import dev.koth.render.KothTypography;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.minecraft.client.gui.DrawContext;

/**
 * Shared pieces of the pill HUD style: dark translucent rounded pills and cards, white / grey ink, separator dots,
 * Lucide line icons (bundled lucide.ttf, ISC licence) and vector shapes painted with Java2D.
 *
 * Units: Minecraft GUI units. The reference screenshots were 1920x1080 at GUI scale 2, so 1 GUI unit = 2 screenshot
 * pixels. Everything is rasterized at the real framebuffer density (KothPaint / KothTypography), never upscaled.
 */
public final class PillKit {
    private PillKit() {}

    // ---- colours (ARGB) -------------------------------------------------------------------------------------------
    /** Pill / card fill: near-black with a violet tint, ~77% opaque (measured over the purple sky). */
    public static final int FILL = 0xC40A0612;
    /** Darker fill used by the module list pills and keystroke keys (~87% opaque). */
    public static final int FILL_DARK = 0xDE0A0612;
    /** Primary text. */
    public static final int INK = 0xFFF2F1F5;
    /** Secondary text (units such as FPS, UID, XYZ, artist name). */
    public static final int MUTED = 0xFF8F8A97;
    /** The small separator dot between segments. */
    public static final int DOT = 0xFF77737E;

    // ---- font sizes (KothTypography size units) -------------------------------------------------------------------
    public static final int TEXT = 8;
    public static final int SMALL = 7;

    // ---- shapes ---------------------------------------------------------------------------------------------------
    /** A fully rounded pill (radius = half the height). */
    public static void pill(DrawContext g, KothPaint paint, int x, int y, int w, int h, int fill) {
        paint.fadingPanel(g, x, y, w, h, h / 2, fill, 0, 255);
    }

    /** A rounded card with the given corner radius. */
    public static void card(DrawContext g, KothPaint paint, int x, int y, int w, int h, int radius, int fill) {
        paint.fadingPanel(g, x, y, w, h, radius, fill, 0, 255);
    }

    /** The separator dot centred at (cx, cy), diameter in GUI units (1.5 in the reference). */
    public static void dot(DrawContext g, KothPaint paint, float cx, float cy, float diameter, int color) {
        int box = 4;
        int x = Math.round(cx - box / 2f), y = Math.round(cy - box / 2f);
        shape(g, paint, "pill/dot/" + diameter, x, y, box, box, color, (g2, s) -> {
            double d = diameter * s;
            g2.fill(new java.awt.geom.Ellipse2D.Double((box * s - d) / 2, (box * s - d) / 2, d, d));
        });
    }

    /** Text width in GUI units. */
    public static int width(KothTypography type, String text, int size, boolean bold) {
        return type.width(text, size, bold);
    }

    // ---- icons ----------------------------------------------------------------------------------------------------
    private static Font lucide;

    private static Font lucide() {
        if (lucide == null) {
            try (var input = PillKit.class.getResourceAsStream("/assets/kothcombat/fonts/lucide.ttf")) {
                lucide = input == null ? new Font(Font.DIALOG, Font.PLAIN, 12) : Font.createFont(Font.TRUETYPE_FONT, input);
            } catch (Exception error) {
                lucide = new Font(Font.DIALOG, Font.PLAIN, 12);
            }
        }

        return lucide;
    }

    /**
     * A Lucide line icon (see {@link Icons}) in a {@code size}×{@code size} GUI-unit box at (x, y), tinted
     * {@code color}. Rendered white at the framebuffer density once per pixel size and cached by KothPaint.
     */
    public static void icon(DrawContext g, KothPaint paint, char glyph, int x, int y, int size, int color) {
        shape(g, paint, "pill/lucide/" + (int)glyph + "/" + size, x, y, size, size, color, (g2, s) -> {
            Font font = lucide().deriveFont((float)(size * s));
            g2.setFont(font);
            var metrics = g2.getFontMetrics();
            String text = String.valueOf(glyph);
            int w = metrics.stringWidth(text);
            float baseline = (float)((size * s - (metrics.getAscent() + metrics.getDescent())) / 2 + metrics.getAscent());
            g2.drawString(text, (float)((size * s - w) / 2), baseline);
        });
    }

    /** Paints a white picture with Java2D at the real pixel density; {@code painter} gets the pixels-per-unit scale. */
    public interface Painter {
        void paint(Graphics2D g2, double scale);
    }

    /**
     * A vector shape drawn in a {@code w}×{@code h} GUI-unit box: {@code painter} paints it white on a transparent
     * image whose pixels-per-unit is passed in; the result is cached under {@code key} plus the density and tinted.
     */
    public static void shape(DrawContext g, KothPaint paint, String key, int x, int y, int w, int h, int color, Painter painter) {
        int density = KothRasterQuality.density(g, 2, w, h);
        paint.bitmap(g, key + "@" + density, x, y, w, h, color, () -> {
            BufferedImage image = new BufferedImage(w * density, h * density, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = image.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g2.setColor(java.awt.Color.WHITE);
            painter.paint(g2, density);
            g2.dispose();
            return image;
        });
    }

    /** Lucide code points in the bundled lucide.ttf (checked against its cmap). */
    public static final class Icons {
        private Icons() {}
        public static final char RADAR = '\ue49b';
        public static final char EYE_OFF = '\ue0bb';
        public static final char BOT = '\ue1bb';
        public static final char ACTIVITY = '\ue038';
        public static final char LIST_CHECKS = '\ue1d0';
        public static final char GLOBE = '';
        public static final char LAYERS = '';
        public static final char SUNRISE = '';
        public static final char MAP_PIN = '';
        public static final char SHIELD = '';
        public static final char SHIELD_CHECK = '';
        public static final char FLASK_CONICAL = '';
        public static final char SEARCH = '';
        public static final char TIMER = '';
        public static final char INFO = '';
        public static final char PLANE = '';
        public static final char TOGGLE_LEFT = '';
        public static final char TOGGLE_RIGHT = '';
        public static final char AUDIO_LINES = '';
        public static final char REPEAT = '';
        public static final char NAVIGATION = '';
        public static final char NAVIGATION_2 = '';
        public static final char CHART_COLUMN_INCREASING = '';
        public static final char CHART_NO_AXES_COLUMN_INCREASING = '';
        public static final char SIGNAL = '';
        public static final char KEYBOARD = '';
        public static final char USER = '';
        public static final char SWORDS = '';
    }
}
