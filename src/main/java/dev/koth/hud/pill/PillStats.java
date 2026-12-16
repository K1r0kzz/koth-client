package dev.koth.hud.pill;

import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

/**
 * The two stat pills: "chart • 118 FPS • 0.0 BPS" and "pin • 142 66 -20 XYZ • W Facing".
 *
 * Layout follows the reference ink to ink (GUI units, 1 unit = 2 screenshot pixels): 18 high, icon centred 11 from
 * the left, first dot 12 after the icon centre, a dot sits 8 after the previous ink and the next ink starts 8.5 after
 * the dot, a unit's ink starts 2 after its value's ink, and the pill ends 7.25 after the last ink.
 */
public final class PillStats {
    private PillStats() {}

    public static final int HEIGHT = 18;

    /** Measured over three backgrounds: neutral near-black at ~81% opacity. */
    private static final int FILL = 0xCF090A0C;
    /** The coordinates pill text is dimmer than the FPS pill in the reference (same font and size, ~86%). */
    private static final int COORD_INK = 0xFFD0CED0;
    private static final int COORD_MUTED = 0xFF78777C;

    private static final char CHART_NO_AXES_COMBINED = '';
    private static final float ICON_EM = 8.75f;
    private static final int ICON_BOX = 10;
    private static final float ICON_CENTRE = 11f;
    private static final float DOT_AFTER_ICON = 12f;
    private static final float DOT_AFTER_INK = 8f;
    private static final float INK_AFTER_DOT = 8.5f;
    private static final float UNIT_GAP = 2f;
    private static final float END_PAD = 7.25f;
    private static final float DOT_SIZE = 1.75f;

    // ---- data -----------------------------------------------------------------------------------------------------
    public record Fps(String fps, String bps) {}

    public record Coords(String xyz, String facing) {}

    private static Fps fpsCache = new Fps("0", "0.0");
    private static int fpsShown = Integer.MIN_VALUE, bpsShown = Integer.MIN_VALUE;
    private static Coords coordsCache = new Coords("0 0 0", "S");
    private static int cx = Integer.MIN_VALUE, cy, cz, cf = -1;

    public static Fps sampleFps(MinecraftClient mc) {
        int fps = mc.getCurrentFps();
        int tenths = (int)Math.round(bps * 10);
        if (fps != fpsShown || tenths != bpsShown) {
            fpsShown = fps;
            bpsShown = tenths;
            fpsCache = new Fps(Integer.toString(fps), (tenths / 10) + "." + (tenths % 10));
        }

        return fpsCache;
    }

    public static Fps previewFps() { return new Fps("118", "0.0"); }

    public static Coords sampleCoords(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null) return previewCoords();
        int x = MathHelper.floor(player.getX()), y = MathHelper.floor(player.getY()), z = MathHelper.floor(player.getZ());
        int facing = Math.floorMod(Math.round(MathHelper.wrapDegrees(player.getYaw()) / 90f), 4);
        if (x != cx || y != cy || z != cz || facing != cf) {
            cx = x;
            cy = y;
            cz = z;
            cf = facing;
            coordsCache = new Coords(x + " " + y + " " + z, String.valueOf("SWNE".charAt(facing)));
        }

        return coordsCache;
    }

    public static Coords previewCoords() { return new Coords("142 66 -20", "W"); }

    // ---- BPS tracker ----------------------------------------------------------------------------------------------
    private static double bps, lastX, lastZ;
    private static boolean tracking;

    /** Call once per client tick (END_CLIENT_TICK). Horizontal blocks per second, exponentially smoothed. */
    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null) {
            tracking = false;
            bps = 0;
            return;
        }

        double x = player.getX(), z = player.getZ();
        if (tracking) {
            double perTick = Math.hypot(x - lastX, z - lastZ);
            if (perTick > 10) perTick = 0;
            bps += (perTick * 20 - bps) * 0.3;
            if (bps < 0.005) bps = 0;
        }

        lastX = x;
        lastZ = z;
        tracking = true;
    }

    public static double bps() { return bps; }

    // ---- FPS pill -------------------------------------------------------------------------------------------------
    public static int fpsWidth(KothTypography type, Fps data) {
        return layout(type, data.fps, "FPS", data.bps, "BPS").width;
    }

    public static int fpsHeight() { return HEIGHT; }

    public static void drawFps(DrawContext g, KothPaint paint, KothTypography type, int accent, Fps data) {
        draw(g, paint, type, layout(type, data.fps, "FPS", data.bps, "BPS"), CHART_NO_AXES_COMBINED, PillKit.INK, PillKit.MUTED);
    }

    // ---- coordinates pill -----------------------------------------------------------------------------------------
    public static int coordsWidth(KothTypography type, Coords data) {
        return layout(type, data.xyz, "XYZ", data.facing, "Facing").width;
    }

    public static int coordsHeight() { return HEIGHT; }

    public static void drawCoords(DrawContext g, KothPaint paint, KothTypography type, int accent, Coords data) {
        draw(g, paint, type, layout(type, data.xyz, "XYZ", data.facing, "Facing"), PillKit.Icons.MAP_PIN, COORD_INK, COORD_MUTED);
    }

    // ---- shared ---------------------------------------------------------------------------------------------------
    private record Layout(String a, String unitA, String b, String unitB, int ax, int unitAx, float dot2, int bx, int unitBx, int width) {}

    private static final Map<String, Layout> LAYOUTS = new HashMap<>();

    private static Layout layout(KothTypography type, String a, String unitA, String b, String unitB) {
        String key = type.family() + '\u0000' + a + '\u0000' + unitA + '\u0000' + b + '\u0000' + unitB;
        Layout cached = LAYOUTS.get(key);
        if (cached != null) return cached;
        if (LAYOUTS.size() > 64) LAYOUTS.clear();

        float dot1 = ICON_CENTRE + DOT_AFTER_ICON;
        int ax = place(type, a, PillKit.TEXT, true, dot1 + INK_AFTER_DOT);
        int unitAx = place(type, unitA, PillKit.SMALL, true, inkEnd(type, a, PillKit.TEXT, true, ax) + UNIT_GAP);
        float dot2 = inkEnd(type, unitA, PillKit.SMALL, true, unitAx) + DOT_AFTER_INK;
        int bx = place(type, b, PillKit.TEXT, true, dot2 + INK_AFTER_DOT);
        int unitBx = place(type, unitB, PillKit.SMALL, true, inkEnd(type, b, PillKit.TEXT, true, bx) + UNIT_GAP);
        int width = Math.round(inkEnd(type, unitB, PillKit.SMALL, true, unitBx) + END_PAD);
        Layout layout = new Layout(a, unitA, b, unitB, ax, unitAx, dot2, bx, unitBx, width);
        LAYOUTS.put(key, layout);
        return layout;
    }

    private static void draw(DrawContext g, KothPaint paint, KothTypography type, Layout l, char glyph, int ink, int muted) {
        PillKit.pill(g, paint, 0, 0, l.width, HEIGHT, FILL);
        icon(g, paint, glyph, Math.round(ICON_CENTRE - ICON_BOX / 2f), (HEIGHT - ICON_BOX) / 2, ink);
        PillKit.dot(g, paint, ICON_CENTRE + DOT_AFTER_ICON, HEIGHT / 2f, DOT_SIZE, PillKit.DOT);
        PillKit.dot(g, paint, l.dot2, HEIGHT / 2f, DOT_SIZE, PillKit.DOT);
        int valueY = Math.round(HEIGHT / 2f - type.capMiddle(PillKit.TEXT, true));
        int unitY = Math.round(HEIGHT / 2f - type.capMiddle(PillKit.SMALL, true));
        type.draw(g, l.a, l.ax, valueY, PillKit.TEXT, ink, true);
        type.draw(g, l.unitA, l.unitAx, unitY, PillKit.SMALL, muted, true);
        type.draw(g, l.b, l.bx, valueY, PillKit.TEXT, ink, true);
        type.draw(g, l.unitB, l.unitBx, unitY, PillKit.SMALL, muted, true);
    }

    /** A Lucide glyph at {@link #ICON_EM} (between the integer sizes PillKit.icon offers), centred in its box. */
    private static void icon(DrawContext g, KothPaint paint, char glyph, int x, int y, int color) {
        PillKit.shape(g, paint, "pill/stats/" + (int)glyph, x, y, ICON_BOX, ICON_BOX, color, (g2, s) -> {
            g2.setFont(lucide().deriveFont((float)(ICON_EM * s)));
            double inset = (ICON_BOX - ICON_EM) / 2.0 * s;
            // lucide.ttf: advance = em, ascent = em, descent = 0, so the em square is the glyph box.
            g2.drawString(String.valueOf(glyph), (float)inset, (float)(inset + ICON_EM * s));
        });
    }

    // ---- ink metrics ----------------------------------------------------------------------------------------------
    private static final FontRenderContext FRC = new FontRenderContext(new AffineTransform(), true, true);
    private static final Map<String, float[]> INK = new HashMap<>();
    private static Font interRegular, interSemibold, lucide;

    private static Font lucide() {
        if (lucide == null) {
            try (var input = PillStats.class.getResourceAsStream("/assets/kothcombat/fonts/lucide.ttf")) {
                lucide = input == null ? new Font(Font.DIALOG, Font.PLAIN, 12) : Font.createFont(Font.TRUETYPE_FONT, input);
            } catch (Exception error) {
                lucide = new Font(Font.DIALOG, Font.PLAIN, 12);
            }
        }

        return lucide;
    }

    /** Integer x that puts the text's left ink edge closest to {@code inkStart}. */
    private static int place(KothTypography type, String text, int size, boolean bold, float inkStart) {
        return Math.round(inkStart - ink(type, text, size, bold)[0]);
    }

    private static float inkEnd(KothTypography type, String text, int size, boolean bold, int x) {
        return x + ink(type, text, size, bold)[1];
    }

    /** Left and right ink edges relative to the draw x; other families fall back to the advance width. */
    private static float[] ink(KothTypography type, String text, int size, boolean bold) {
        if (!"Inter".equals(type.family()) || !dev.koth.render.KothAwt.fonts()) return new float[]{0, type.width(text, size, bold)};
        String key = size + (bold ? "b" : "r") + text;
        float[] cached = INK.get(key);
        if (cached != null) return cached;
        if (INK.size() > 256) INK.clear();
        if (interRegular == null) {
            interRegular = KothTypography.bundled("inter-regular.ttf", Font.PLAIN);
            interSemibold = KothTypography.bundled("inter-semibold.ttf", Font.BOLD);
        }

        Font font = (bold ? interSemibold : interRegular).deriveFont((float)size);
        var bounds = font.createGlyphVector(FRC, text).getVisualBounds();
        float[] result = bounds.isEmpty() ? new float[]{0, 0} : new float[]{(float)bounds.getMinX(), (float)bounds.getMaxX()};
        INK.put(key, result);
        return result;
    }
}
