package dev.koth.hud.pill;

import dev.koth.hud.KothConnection;
import dev.koth.module.KothStreamer;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * The two centre pills: the watermark ("KOTH Client • 1 UID • name") and the server pill
 * (globe • "Single" or host • "20.0 TPS"). Both are 18 GUI units tall, 7 units of padding left and right,
 * 8 units from the end of a segment to the separator dot's centre and 8 more to the next segment.
 *
 * Segment positions are laid out with the font's real (fractional) advances and rounded per segment, so the
 * spacing matches the reference instead of drifting by the ceil() of {@link KothTypography#width}.
 */
public final class PillInfo {
    private PillInfo() {}

    public static final String CLIENT = "KOTH Client";

    /** Measured over the sky: near-black violet at ~84% (PillKit.FILL is slightly lighter and bluer). */
    private static final int FILL = 0xD5120D16;
    /** Separator dot and unit text as measured (a light grey-violet, ~50% white over the fill). */
    private static final int DOT = 0xFF9386A1;
    private static final int UNIT = 0xFF968AA6;

    private static final int HEIGHT = 18, PAD = 7, GAP = 8, DOT_SIZE = 2;
    /** Space between a value and its unit, added to the value's fractional advance before rounding. */
    private static final float UNIT_GAP = 1.2f;
    /** Globe: 9-unit em (ink 8.25 units), ink centred 12 units from the pill's left edge; dot centre 7 units after the box. */
    private static final int ICON_EM = 9, ICON_CENTRE = 12, ICON_GAP = 7;
    private static final float CAP = 1490f / 2048f;

    // ---- data -----------------------------------------------------------------------------------------------------
    public record Watermark(String uid, String name) {}
    public record Server(String host, String tps) {}

    private static int cachedUid = Integer.MIN_VALUE;
    private static String cachedUidText = "1";
    private static int cachedTenths = Integer.MIN_VALUE;
    private static String cachedTps = "20.0";
    private static String cachedAddress, cachedHost = "";

    public static Watermark watermark(MinecraftClient mc, int uid) {
        if (uid != cachedUid) {
            cachedUid = uid;
            cachedUidText = Integer.toString(uid);
        }
        String name = KothStreamer.hideName() ? KothStreamer.alias() : mc.getSession().getUsername();
        return new Watermark(cachedUidText, name == null ? "" : name);
    }

    public static Watermark watermark(MinecraftClient mc) { return watermark(mc, 1); }

    public static Watermark previewWatermark() { return new Watermark("1", "Player"); }

    /**
     * Server pill data. TPS comes from {@link KothConnection} (server world-time packets, also sent by the
     * integrated server in singleplayer); "—" until two time updates have arrived.
     */
    public static Server server(MinecraftClient mc) {
        String host;
        var entry = mc.getCurrentServerEntry();
        if (mc.isInSingleplayer() || entry == null) host = "Single";
        else {
            String shown = KothStreamer.address(entry.address);
            if (!shown.equals(cachedAddress)) {
                cachedAddress = shown;
                cachedHost = shortHost(shown);
            }
            host = cachedHost;
        }
        double tps = KothConnection.tps();
        int tenths = Double.isNaN(tps) ? -1 : (int)Math.round(Math.min(20, tps) * 10);
        if (tenths != cachedTenths) {
            cachedTenths = tenths;
            cachedTps = tenths < 0 ? "—" : String.format(Locale.ROOT, "%.1f", tenths / 10.0);
        }
        return new Server(host, cachedTps);
    }

    public static Server previewServer() { return new Server("Single", "20.0"); }

    /** "play.donutsmp.net:25565" -> "donutsmp.net"; IP literals and two-label hosts stay as they are. */
    static String shortHost(String address) {
        if (address == null || address.isBlank()) return "";
        String host = address.trim().toLowerCase(Locale.ROOT);
        int scheme = host.indexOf("://");
        if (scheme >= 0) host = host.substring(scheme + 3);
        if (host.startsWith("[")) {
            int close = host.indexOf(']');
            return close > 0 ? host.substring(1, close) : host;
        }
        int colon = host.indexOf(':');
        if (colon >= 0 && colon == host.lastIndexOf(':')) host = host.substring(0, colon);
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.matches("[0-9.]+") || host.indexOf(':') >= 0) return host;
        String[] labels = host.split("\\.");
        if (labels.length <= 2) return host;
        int keep = labels[labels.length - 1].length() == 2 && labels[labels.length - 2].length() <= 3 ? 3 : 2;
        if (labels.length <= keep) return host;
        return String.join(".", java.util.Arrays.copyOfRange(labels, labels.length - keep, labels.length));
    }

    // ---- watermark ------------------------------------------------------------------------------------------------
    public static int watermarkHeight() { return HEIGHT; }

    public static int watermarkWidth(KothTypography type, Watermark data) {
        float x = PAD + advance(type, CLIENT, PillKit.TEXT);
        x += 2 * GAP + valueUnit(type, data.uid(), "UID");
        x += 2 * GAP + advance(type, data.name(), PillKit.TEXT);
        return Math.round(x + PAD);
    }

    public static void drawWatermark(DrawContext g, KothPaint paint, KothTypography type, int accent, Watermark data) {
        int w = watermarkWidth(type, data);
        PillKit.pill(g, paint, 0, 0, w, HEIGHT, FILL);
        int textY = textY(type), unitY = unitY(type, textY);
        float x = PAD;
        type.draw(g, CLIENT, Math.round(x), textY, PillKit.TEXT, PillKit.INK, true);
        x += advance(type, CLIENT, PillKit.TEXT) + GAP;
        dot(g, paint, x);
        x += GAP;
        x = drawValueUnit(g, type, data.uid(), "UID", x, textY, unitY);
        x += GAP;
        dot(g, paint, x);
        x += GAP;
        type.draw(g, data.name(), Math.round(x), textY, PillKit.TEXT, PillKit.INK, true);
    }

    // ---- server ---------------------------------------------------------------------------------------------------
    public static int serverHeight() { return HEIGHT; }

    public static int serverWidth(KothTypography type, Server data) {
        float x = iconEnd() + ICON_GAP + GAP + advance(type, data.host(), PillKit.TEXT);
        x += 2 * GAP + valueUnit(type, data.tps(), "TPS");
        return Math.round(x + PAD);
    }

    public static void drawServer(DrawContext g, KothPaint paint, KothTypography type, int accent, Server data) {
        int w = serverWidth(type, data);
        PillKit.pill(g, paint, 0, 0, w, HEIGHT, FILL);
        globe(g, paint);
        int textY = textY(type), unitY = unitY(type, textY);
        float x = iconEnd() + ICON_GAP;
        dot(g, paint, x);
        x += GAP;
        type.draw(g, data.host(), Math.round(x), textY, PillKit.TEXT, PillKit.INK, true);
        x += advance(type, data.host(), PillKit.TEXT) + GAP;
        dot(g, paint, x);
        x += GAP;
        drawValueUnit(g, type, data.tps(), "TPS", x, textY, unitY);
    }

    // ---- pieces ---------------------------------------------------------------------------------------------------
    private static float iconEnd() { return ICON_CENTRE + ICON_EM / 2f; }

    private static float valueUnit(KothTypography type, String value, String unit) {
        return Math.round(advance(type, value, PillKit.TEXT) + UNIT_GAP) + advance(type, unit, PillKit.SMALL);
    }

    private static float drawValueUnit(DrawContext g, KothTypography type, String value, String unit, float x, int textY, int unitY) {
        int vx = Math.round(x);
        type.draw(g, value, vx, textY, PillKit.TEXT, PillKit.INK, true);
        int ux = vx + Math.round(advance(type, value, PillKit.TEXT) + UNIT_GAP);
        type.draw(g, unit, ux, unitY, PillKit.SMALL, UNIT, true);
        return ux + advance(type, unit, PillKit.SMALL);
    }

    private static void dot(DrawContext g, KothPaint paint, float cx) {
        PillKit.dot(g, paint, Math.round(cx), HEIGHT / 2f, DOT_SIZE, DOT);
    }

    /** Capitals centred on the pill's middle. */
    private static int textY(KothTypography type) {
        return Math.round(HEIGHT / 2f - type.capMiddle(PillKit.TEXT, true));
    }

    /** The smaller unit shares the value's baseline. */
    private static int unitY(KothTypography type, int textY) {
        float ascentText = type.capMiddle(PillKit.TEXT, true) + CAP * PillKit.TEXT / 2f;
        float ascentUnit = type.capMiddle(PillKit.SMALL, true) + CAP * PillKit.SMALL / 2f;
        return textY + Math.round(ascentText - ascentUnit);
    }

    // Lucide's own centring in PillKit.icon uses line metrics; the reference globe is centred on its ink.
    private static Font lucide;

    private static void globe(DrawContext g, KothPaint paint) {
        int box = ICON_EM + 2, x = ICON_CENTRE - box / 2, y = HEIGHT / 2 - box / 2;
        float cx = ICON_CENTRE - x, cy = HEIGHT / 2f - y;
        PillKit.shape(g, paint, "pill/info/globe", x, y, box, box, PillKit.INK, (g2, s) -> {
            Font font = lucideFont().deriveFont((float)(ICON_EM * s));
            var glyphs = font.createGlyphVector(g2.getFontRenderContext(), String.valueOf(PillKit.Icons.GLOBE));
            Rectangle2D ink = glyphs.getVisualBounds();
            g2.drawGlyphVector(glyphs, (float)(cx * s - ink.getCenterX()), (float)(cy * s - ink.getCenterY()));
        });
    }

    private static Font lucideFont() {
        if (lucide == null) {
            try (var input = PillInfo.class.getResourceAsStream("/assets/kothcombat/fonts/lucide.ttf")) {
                lucide = input == null ? new Font(Font.DIALOG, Font.PLAIN, 12) : Font.createFont(Font.TRUETYPE_FONT, input);
            } catch (Exception error) {
                lucide = new Font(Font.DIALOG, Font.PLAIN, 12);
            }
        }
        return lucide;
    }

    // ---- fractional advances --------------------------------------------------------------------------------------
    private static final FontRenderContext METRICS = new FontRenderContext(new AffineTransform(), true, true);
    private static Font interSemibold;
    private static final Map<String, Float> advances = new LinkedHashMap<>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Float> eldest) { return size() > 64; }
    };

    /** Real advance in GUI units for Inter SemiBold; other families fall back to KothTypography's rounded width. */
    private static float advance(KothTypography type, String text, int size) {
        if (text.isEmpty()) return 0;
        if (!"Inter".equals(type.family()) || !dev.koth.render.KothAwt.fonts()) return type.width(text, size, true);
        if (interSemibold == null) interSemibold = KothTypography.bundled("inter-semibold.ttf", Font.BOLD);
        Float cached = advances.get(size + "\u0000" + text);
        if (cached != null) return cached;
        Font font = interSemibold.deriveFont((float)size);
        float value = font.canDisplayUpTo(text) < 0
            ? (float)font.getStringBounds(text, METRICS).getWidth()
            : type.width(text, size, true);
        advances.put(size + "\u0000" + text, value);
        return value;
    }
}
