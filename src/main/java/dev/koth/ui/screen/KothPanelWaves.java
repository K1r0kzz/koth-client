package dev.koth.ui.screen;

import dev.koth.render.KothQuadBatch;

import dev.koth.config.KothSettings;
import dev.koth.render.KothPaint;
import java.awt.Color;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/**
 * Zero-allocation GPU flowing wave, dynamic gradient shift, and deep moody colorway engine
 * for KOTH Client's Dropdown GUI (and Emote Wheel).
 *
 * <p>Tuned specifically for rich dark obsidian &amp; deep dark-purple tones without washed-out white glare.
 */
public final class KothPanelWaves {
    /** Render thread only. */
    private static final KothQuadBatch BATCH = new KothQuadBatch();
    public static final List<String> WAVE_STYLES = List.of("Aurora", "Silk", "Prism", "Tide", "Sheen", "Off");
    public static final List<String> HARMONIES = List.of("Deep Violet", "Analogous", "Duotone", "Prism", "Aurora", "Sunset", "Custom");

    private KothPanelWaves() {}

    /** Deterministic secondary partner color (independent of time) safe for cached {@link KothPaint} base tiles. */
    public static int staticSecondaryColor(KothSettings.Preferences prefs, int primary) {
        return secondaryColor(prefs, primary, 0.0);
    }

    /** Deep harmonized secondary color paired with {@code primary} (never forces washed-out pastel brightness). */
    public static int secondaryColor(KothSettings.Preferences prefs, int primary, double t) {
        String mode = prefs.colorHarmony == null ? "Deep Violet" : prefs.colorHarmony;
        if ("Custom".equals(mode) && prefs.secondaryAccent != 0) {
            return prefs.secondaryAccent | 0xFF000000;
        }
        float[] hsb = toHsb(primary);
        float h = hsb[0];
        float s = Math.clamp(hsb[1] < .15f ? .58f : hsb[1], .38f, .92f);
        float b = Math.clamp(hsb[2] * .74f, .38f, .72f);
        return switch (mode) {
            case "Deep Violet" -> fromHsb(wrap(h + .045f), Math.min(.92f, s + .08f), Math.clamp(hsb[2] * .62f, .34f, .58f));
            case "Duotone" -> fromHsb(wrap(h + .38f), s, b);
            case "Prism" -> fromHsb(wrap(h + .12f + (float) (.14 * Math.sin(t * .38))), Math.min(.90f, s + .05f), Math.min(.78f, b + .08f));
            case "Aurora" -> {
                float mixHue = wrap(.72f + (float) (.12 * Math.sin(t * .26 + h * 6.28)));
                yield mix(fromHsb(mixHue, .74f, .62f), fromHsb(wrap(h + .09f), s, b), .42f);
            }
            case "Sunset" -> {
                float warmHue = wrap(.90f + (float) (.08 * Math.sin(t * .30)));
                yield mix(fromHsb(warmHue, .76f, .66f), fromHsb(wrap(h + .07f), s, b), .40f);
            }
            default -> fromHsb(wrap(h + .075f), s, b); // Analogous: rich moody adjacent hue
        };
    }

    /** Third deep highlight tone for multi-band waves (keeps rich saturation without washing out white). */
    public static int tertiaryColor(KothSettings.Preferences prefs, int primary, int secondary, double t) {
        String mode = prefs.colorHarmony == null ? "Deep Violet" : prefs.colorHarmony;
        if ("Prism".equals(mode)) {
            float[] hsb = toHsb(primary);
            return fromHsb(wrap(hsb[0] + .22f + (float) (.12 * Math.cos(t * .31))), .78f, .72f);
        }
        if ("Deep Violet".equals(mode)) {
            float[] hsb = toHsb(primary);
            return fromHsb(wrap(hsb[0] - .04f), Math.min(.92f, hsb[1] + .06f), Math.clamp(hsb[2] * .84f, .44f, .76f));
        }
        return mix(mix(primary, secondary, .45f), 0xFFD8C8FF, .16f);
    }

    /** Gently breathes the live accent between primary and deep secondary when enabled. */
    public static int liveAccent(KothSettings.Preferences prefs, int primary, double t) {
        if (!prefs.motion || !prefs.breathingAccent) return primary | 0xFF000000;
        int sec = secondaryColor(prefs, primary, t);
        float breath = (float) (.5 - .5 * Math.cos(t * .80 * Math.clamp(prefs.gradientShiftSpeed, .2f, 2.5f)));
        return mix(primary | 0xFF000000, sec, breath * .28f);
    }

    /**
     * Deep, dark-amethyst obsidian glass tints for the Dropdown GUI — rich and dark, never bright or grey.
     */
    public static int[] cleanGlassTints(KothSettings.Preferences prefs, int primary, int secondary,
                                        int base, int ambient, int surface, float veil, float opacity,
                                        boolean dropdown) {
        int deepTop = 0xFF0B0715;
        int deepBot = 0xFF05030B;
        int cleanBase = mix(deepBot, base | 0xFF000000, .42f);
        int cleanSurf = mix(deepTop, surface | 0xFF000000, .34f);

        int top, bot;
        if (prefs.dropdownGradient) {
            int gStart = mix(primary, secondary, .35f);
            int gEnd = mix(secondary, cleanBase, .58f);
            top = mix(cleanSurf, gStart, .17f);
            bot = mix(cleanBase, gEnd, .18f);
        } else {
            top = mix(cleanSurf, primary, .08f);
            bot = mix(cleanBase, secondary, .07f);
        }
        int aTop = alpha(top, veil * .93f * opacity);
        int aBot = alpha(bot, Math.min(1f, veil * 1.06f) * opacity);
        return new int[]{aTop, aBot};
    }

    /**
     * Paints deep, moody flowing waves passing seamlessly through Dropdown panels and organically
     * shifting the panel gradient in synchronized screen-space coordinates. Zero tile allocations!
     */
    public static void drawPanelWaves(DrawContext g, KothPaint paint, KothSettings.Preferences prefs,
                                      int x, int y, int w, int h, int radius,
                                      int primary, int secondary, int tertiary,
                                      double timeSec, float opacity, int screenW, int screenH) {
        if (w < 12 || h < 12 || opacity <= .01f) return;
        String style = prefs.panelWaveStyle == null ? "Aurora" : prefs.panelWaveStyle;
        boolean wavesOn = !"Off".equals(style) && prefs.panelWaveIntensity > 0;
        boolean shiftOn = prefs.gradientShift;
        if (!wavesOn && !shiftOn) return;

        double speed = Math.clamp(prefs.panelWaveSpeed, .2f, 2.5f);
        double shiftSpd = Math.clamp(prefs.gradientShiftSpeed, .2f, 2.5f);
        double t = prefs.motion ? timeSec * speed : 1.4;
        double ts = prefs.motion ? timeSec * shiftSpd : 1.0;
        float intensity = Math.clamp(prefs.panelWaveIntensity / 100f, 0f, 1f) * opacity;

        int inset = Math.min(3, Math.max(1, radius / 6));
        int sx1 = x + inset, sy1 = y + inset, sx2 = x + w - inset, sy2 = y + h - inset;
        if (sx2 <= sx1 || sy2 <= sy1) return;

        g.enableScissor(sx1, sy1, sx2, sy2);
        try {
            // 1. Dynamic wave-driven dark gradient shift across the panel!
            if (shiftOn) {
                double cxNorm = (x + w * .5) / Math.max(480.0, screenW);
                float phaseTop = (float) (.5 + .5 * Math.sin(cxNorm * 4.2 - ts * 1.05));
                float phaseBot = (float) (.5 + .5 * Math.cos(cxNorm * 3.6 - ts * .88 + 1.3));
                int washTop = mix(primary, secondary, phaseTop);
                int washBot = mix(secondary, tertiary, phaseBot);
                float washStrength = (.065f + .085f * intensity) * opacity;
                g.fillGradient(sx1, sy1, sx2, sy2, alpha(washTop, washStrength * .90f), alpha(washBot, washStrength * .70f));
            }

            if (!wavesOn) return;

            // Hundreds of thin slices: drawn as one GUI element (same look, a fraction of the cost).
            KothQuadBatch q = BATCH.begin(g);
            switch (style) {
                case "Silk" -> drawSilkWaves(q, sx1, sy1, sx2, sy2, primary, secondary, tertiary, t, intensity, screenW);
                case "Prism" -> drawPrismWaves(q, sx1, sy1, sx2, sy2, primary, secondary, tertiary, t, intensity, screenW, screenH);
                case "Tide" -> drawTideWaves(q, sx1, sy1, sx2, sy2, primary, secondary, tertiary, t, intensity, screenW);
                case "Sheen" -> drawSheenWaves(q, sx1, sy1, sx2, sy2, primary, secondary, t, intensity, screenW);
                default -> drawAuroraWaves(g, q, paint, sx1, sy1, sx2, sy2, primary, secondary, tertiary, t, intensity, screenW, screenH);
            }
            q.flush(g);
        } finally {
            g.disableScissor();
        }
    }

    /** Style 1: "Aurora" — deep velvety violet-indigo ribbons drifting across all columns. */
    private static void drawAuroraWaves(DrawContext g, KothQuadBatch q, KothPaint paint,
                                        int x1, int y1, int x2, int y2,
                                        int primary, int secondary, int tertiary,
                                        double t, float intensity, int screenW, int screenH) {
        int w = x2 - x1, h = y2 - y1;
        int step = Math.max(4, Math.min(8, w / 28));
        double freqBase = 6.283185 / Math.max(520.0, screenW * .88);

        int glowSize = Math.max(150, Math.min(Math.max(w, h), 400));
        double crestX = ((t * 155.0) % (screenW + glowSize * 2)) - glowSize;
        double crestY = y1 + h * (.42 + .24 * Math.sin(crestX * freqBase - t * 1.05));
        if (crestX + glowSize > x1 && crestX - glowSize < x2) {
            paint.softGlow(g, (int) Math.round(crestX), (int) Math.round(crestY), glowSize,
                mix(primary, secondary, (float) (.5 + .5 * Math.sin(t * .7))), Math.round(46 * intensity));
        }
        double crest2X = (((t * 105.0 + screenW * .55) % (screenW + glowSize * 2)) - glowSize);
        double crest2Y = y1 + h * (.66 + .20 * Math.cos(crest2X * freqBase * 1.3 - t * .82));
        if (crest2X + glowSize > x1 && crest2X - glowSize < x2) {
            paint.softGlow(g, (int) Math.round(crest2X), (int) Math.round(crest2Y), glowSize * 4 / 5,
                secondary, Math.round(42 * intensity));
        }

        double mid1 = screenH * .34, mid2 = screenH * .58, mid3 = screenH * .78;
        double amp1 = Math.max(26.0, screenH * .075);
        double amp2 = Math.max(22.0, screenH * .065);
        double amp3 = Math.max(18.0, screenH * .050);
        int band1 = Math.max(42, Math.min(130, h / 3 + 36));
        int band2 = Math.max(36, Math.min(115, h / 3 + 26));
        int band3 = Math.max(28, Math.min(92, h / 4 + 22));

        boolean thinBar = h < 90;
        for (int sx = x1; sx < x2; sx += step) {
            int sw = Math.min(step, x2 - sx);
            double gx = sx + sw * .5;
            double p1 = gx * freqBase * 1.05 - t * 1.35;
            double p2 = gx * freqBase * 1.45 - t * 1.00 + 2.1;
            double p3 = gx * freqBase * 0.80 + t * 0.80 + 4.2;

            float colorMix1 = (float) (.5 + .5 * Math.sin(gx * freqBase * .75 - t * .90));
            int c1 = mix(primary, secondary, colorMix1);
            int c2 = mix(secondary, tertiary, (float) (.5 + .5 * Math.cos(gx * freqBase * .9 - t * .72)));
            int c3 = mix(tertiary, secondary, (float) (.5 + .5 * Math.sin(gx * freqBase * .6 + t * .55)));

            int wy1 = thinBar
                ? y1 + (int) Math.round(h * (.50 + .28 * Math.sin(p1)))
                : (int) Math.round(mid1 + amp1 * Math.sin(p1) + amp1 * .35 * Math.sin(p1 * 1.9 + .6));
            drawRibbonSlice(q, sx, sw, wy1, thinBar ? h : band1, c1, tertiary, .145f * intensity, true);

            int wy2 = thinBar
                ? y1 + (int) Math.round(h * (.52 + .26 * Math.sin(p2)))
                : (int) Math.round(mid2 + amp2 * Math.sin(p2) + amp2 * .32 * Math.cos(p2 * 1.7));
            drawRibbonSlice(q, sx, sw, wy2, thinBar ? h * 4 / 5 : band2, c2, primary, .125f * intensity, true);

            if (!thinBar) {
                int wy3 = (int) Math.round(mid3 + amp3 * Math.sin(p3));
                drawRibbonSlice(q, sx, sw, wy3, band3, c3, secondary, .100f * intensity, false);
            }
        }
    }

    /** Style 2: "Silk" — deep satin dark-purple waves with subtle glowing ridge edge. */
    private static void drawSilkWaves(KothQuadBatch g,
                                      int x1, int y1, int x2, int y2,
                                      int primary, int secondary, int tertiary,
                                      double t, float intensity, int screenW) {
        int w = x2 - x1, h = y2 - y1;
        int step = Math.max(4, Math.min(7, w / 32));
        double freq = 6.283185 / Math.max(540.0, screenW * .95);
        boolean thinBar = h < 90;

        for (int sx = x1; sx < x2; sx += step) {
            int sw = Math.min(step, x2 - sx);
            double gx = sx + sw * .5;
            double s1 = Math.sin(gx * freq * 1.15 - t * 1.30) + .35 * Math.sin(gx * freq * 2.3 - t * 2.0);
            double s2 = Math.sin(gx * freq * 0.90 - t * 0.92 + 1.9) + .30 * Math.cos(gx * freq * 1.8 + t * 1.15);

            int wy1 = thinBar
                ? y1 + (int) Math.round(h * (.50 + .22 * s1))
                : y1 + (int) Math.round(h * .36 + Math.min(70, h * .14) * s1);
            int wy2 = thinBar
                ? y1 + (int) Math.round(h * (.58 + .20 * s2))
                : y1 + (int) Math.round(h * .68 + Math.min(64, h * .13) * s2);

            float blend = (float) (.5 + .5 * Math.sin(gx * freq * .7 - t * .75));
            int c1 = mix(primary, secondary, blend);
            int c2 = mix(secondary, tertiary, 1f - blend);

            int silkH1 = Math.max(24, Math.min(140, y2 - wy1));
            if (wy1 < y2) {
                g.fillGradient(sx, Math.max(y1, wy1), sx + sw, Math.min(y2, wy1 + silkH1),
                    alpha(c1, .16f * intensity), alpha(c1, 0f));
                if (wy1 >= y1 && wy1 + 2 <= y2) {
                    g.fill(sx, wy1, sx + sw, wy1 + 1, alpha(mix(c1, tertiary, .45f), .36f * intensity));
                    g.fill(sx, wy1 + 1, sx + sw, wy1 + 2, alpha(c1, .18f * intensity));
                }
            }
            int silkH2 = Math.max(22, Math.min(130, y2 - wy2));
            if (!thinBar && wy2 < y2) {
                g.fillGradient(sx, Math.max(y1, wy2), sx + sw, Math.min(y2, wy2 + silkH2),
                    alpha(c2, .14f * intensity), alpha(c2, 0f));
                if (wy2 >= y1 && wy2 + 2 <= y2) {
                    g.fill(sx, wy2, sx + sw, wy2 + 1, alpha(mix(c2, primary, .40f), .30f * intensity));
                }
            }
        }
    }

    /** Style 3: "Prism" — diagonal chromatic wave beams sweeping across columns. */
    private static void drawPrismWaves(KothQuadBatch g,
                                       int x1, int y1, int x2, int y2,
                                       int primary, int secondary, int tertiary,
                                       double t, float intensity, int screenW, int screenH) {
        int h = y2 - y1;
        int rows = Math.max(6, Math.min(18, h / 22));
        int rowH = (h + rows - 1) / rows;
        double span = Math.max(640.0, screenW * 1.15);

        for (int b = 0; b < 2; b++) {
            double travel = ((t * (175.0 + b * 50.0) + b * span * .52) % (span + 420.0)) - 210.0;
            int bandW = Math.max(96, Math.min(220, screenW / 6));
            int colA = b == 0 ? primary : secondary;
            int colB = b == 0 ? secondary : tertiary;
            for (int r = 0; r < rows; r++) {
                int ry = y1 + r * rowH;
                int rh = Math.min(rowH, y2 - ry);
                double waveOff = Math.sin((ry * .014) - t * 1.6 + b * 2.0) * 28.0;
                int cx = (int) Math.round(travel - (ry - screenH * .5) * .42 + waveOff);
                if (cx + bandW < x1 || cx - bandW > x2) continue;
                int step = 8;
                for (int dx = -bandW / 2; dx < bandW / 2; dx += step) {
                    int px = cx + dx;
                    if (px + step <= x1 || px >= x2) continue;
                    float u = (dx + bandW / 2f) / bandW;
                    float bell = (float) Math.sin(u * Math.PI);
                    bell *= bell;
                    int col = mix(colA, colB, u);
                    float a = (.13f + .04f * (1 - b)) * bell * intensity;
                    g.fill(Math.max(x1, px), ry, Math.min(x2, px + step), ry + rh, alpha(col, a));
                }
            }
        }
    }

    /** Style 4: "Tide" — dark royal swell rising gently from the lower glass. */
    private static void drawTideWaves(KothQuadBatch g,
                                      int x1, int y1, int x2, int y2,
                                      int primary, int secondary, int tertiary,
                                      double t, float intensity, int screenW) {
        int w = x2 - x1, h = y2 - y1;
        int step = Math.max(4, Math.min(7, w / 30));
        double freq = 6.283185 / Math.max(460.0, screenW * .78);

        for (int sx = x1; sx < x2; sx += step) {
            int sw = Math.min(step, x2 - sx);
            double gx = sx + sw * .5;
            double swell1 = Math.sin(gx * freq - t * 1.25) * .55 + Math.sin(gx * freq * 1.8 + t * .85) * .25;
            double swell2 = Math.cos(gx * freq * 1.25 - t * .90 + 1.2) * .50 + Math.sin(gx * freq * 2.4 - t * 1.5) * .20;

            int baseLine = y1 + (int) Math.round(h * .62);
            int amp = Math.max(10, Math.min(54, h / 5));
            int top1 = Math.clamp(baseLine + (int) Math.round(amp * swell1), y1 + 2, y2 - 2);
            int top2 = Math.clamp(baseLine + (int) Math.round(amp * .9 * swell2 + 12), y1 + 2, y2 - 2);

            float cm = (float) (.5 + .5 * Math.sin(gx * freq * .5 - t * .7));
            int c1 = mix(primary, secondary, cm);
            int c2 = mix(secondary, tertiary, 1f - cm);

            g.fillGradient(sx, top1, sx + sw, y2, alpha(c1, .19f * intensity), alpha(c1, .03f * intensity));
            g.fillGradient(sx, top2, sx + sw, y2, alpha(c2, .15f * intensity), alpha(c2, .05f * intensity));
            g.fill(sx, top1, sx + sw, Math.min(y2, top1 + 2), alpha(mix(c1, tertiary, .45f), .34f * intensity));
        }
    }

    /** Style 5: "Sheen" — subtle architectural diagonal dark-purple light ribbon. */
    private static void drawSheenWaves(KothQuadBatch g,
                                       int x1, int y1, int x2, int y2,
                                       int primary, int secondary,
                                       double t, float intensity, int screenW) {
        int h = y2 - y1;
        int rows = Math.max(5, Math.min(14, h / 28));
        int rowH = (h + rows - 1) / rows;
        double span = Math.max(700.0, screenW * 1.3);
        double pos = ((t * 155.0) % (span + 340.0)) - 170.0;
        int band = 110;
        for (int r = 0; r < rows; r++) {
            int ry = y1 + r * rowH;
            int rh = Math.min(rowH, y2 - ry);
            int cx = (int) Math.round(pos - (ry - y1) * .36);
            if (cx + band < x1 || cx - band > x2) continue;
            for (int dx = -band / 2; dx < band / 2; dx += 6) {
                int px = cx + dx;
                if (px + 6 <= x1 || px >= x2) continue;
                float u = (dx + band / 2f) / band;
                float k = (float) Math.sin(u * Math.PI);
                int col = mix(primary, secondary, u);
                g.fill(Math.max(x1, px), ry, Math.min(x2, px + 6), ry + rh, alpha(col, .11f * k * k * intensity));
            }
        }
    }

    private static void drawRibbonSlice(KothQuadBatch g, int sx, int sw, int centerY, int bandH,
                                        int color, int crestColor, float peakAlpha, boolean specularCrest) {
        int half = Math.max(6, bandH / 2);
        int top = centerY - half;
        int bot = centerY + half;
        int cPeak = alpha(color, peakAlpha);
        int cZero = alpha(color, 0f);
        g.fillGradient(sx, top, sx + sw, centerY, cZero, cPeak);
        g.fillGradient(sx, centerY, sx + sw, bot, cPeak, cZero);
        if (specularCrest) {
            g.fill(sx, centerY - 1, sx + sw, centerY + 1,
                alpha(mix(color, crestColor, .45f), Math.min(.32f, peakAlpha * 1.45f)));
        }
    }

    /** Deep theme-tinted traveling wave glint along the top & bottom glass borders (no harsh white glare). */
    public static void drawEdgeWaveGlint(DrawContext g, KothSettings.Preferences prefs,
                                         int x, int y, int w, int h, int radius,
                                         int primary, int secondary, double timeSec, float opacity, int screenW) {
        if (prefs.borderGlow <= 0 || w < 24 || opacity <= .01f) return;
        float glow = Math.clamp(prefs.borderGlow / 100f, 0f, 1f) * opacity;
        double speed = Math.clamp(prefs.panelWaveSpeed, .2f, 2.5f);
        double t = prefs.motion ? timeSec * speed : 0.8;

        int pad = Math.max(6, Math.min(radius, w / 4));
        int span = w - pad * 2;
        if (span <= 8) return;

        int leftC = alpha(mix(primary, secondary, (float) (.5 + .5 * Math.sin(x * .004 - t * .9))), .32f * glow);
        int rightC = alpha(mix(secondary, primary, (float) (.5 + .5 * Math.cos((x + w) * .004 - t * .9))), .26f * glow);
        g.fill(x + pad, y, x + pad + span / 2, y + 1, leftC);
        g.fill(x + pad + span / 2, y, x + w - pad, y + 1, rightC);

        if (!"Off".equals(prefs.panelWaveStyle)) {
            double total = Math.max(640.0, screenW + 260.0);
            double glintX = ((t * 210.0) % total) - 130.0;
            int glintW = Math.min(110, Math.max(38, span / 2));
            int gx1 = Math.max(x + pad, (int) Math.round(glintX - glintW / 2.0));
            int gx2 = Math.min(x + w - pad, (int) Math.round(glintX + glintW / 2.0));
            if (gx2 > gx1) {
                int step = 4;
                for (int px = gx1; px < gx2; px += step) {
                    float dist = Math.abs((px + step * .5f) - (float) glintX) / (glintW * .5f);
                    float k = Math.max(0f, 1f - dist);
                    int col = mix(mix(primary, secondary, .35f), 0xFFE9DDFF, .28f);
                    g.fill(px, y, Math.min(gx2, px + step), y + 1, alpha(col, .68f * k * k * glow));
                }
            }
            double bGlintX = total - (((t * 165.0 + 180.0) % total)) - 130.0;
            int bx1 = Math.max(x + pad, (int) Math.round(bGlintX - glintW / 2.0));
            int bx2 = Math.min(x + w - pad, (int) Math.round(bGlintX + glintW / 2.0));
            if (bx2 > bx1) {
                int step = 4;
                for (int px = bx1; px < bx2; px += step) {
                    float dist = Math.abs((px + step * .5f) - (float) bGlintX) / (glintW * .5f);
                    float k = Math.max(0f, 1f - dist);
                    g.fill(px, y + h - 1, Math.min(bx2, px + step), y + h, alpha(secondary, .55f * k * k * glow));
                }
            }
        }
    }

    /** Live animated preview banner inside Dropdown's Live Theme Studio. */
    public static void drawLiveThemeBanner(DrawContext g, KothPaint paint, KothSettings.Preferences prefs,
                                           int x, int y, int w, int h,
                                           int primary, int base, int ambient, int surface, double timeSec) {
        int secondary = secondaryColor(prefs, primary, timeSec);
        int tertiary = tertiaryColor(prefs, primary, secondary, timeSec);
        int r = Math.min(12, Math.max(6, prefs.panelCornerRadius - 3));
        int[] tints = cleanGlassTints(prefs, primary, secondary, base, ambient, surface, .90f, 1f, true);
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, tints[0], tints[1]);
        drawPanelWaves(g, paint, prefs, x, y, w, h, r, primary, secondary, tertiary, timeSec, 1f, Math.max(600, w * 2), Math.max(400, h * 4));
        drawEdgeWaveGlint(g, prefs, x, y, w, h, r, primary, secondary, timeSec, 1f, Math.max(600, w * 2));
        int border = alpha(primary, .42f);
        g.fill(x, y, x + w, y + 1, border);
        g.fill(x, y + h - 1, x + w, y + h, alpha(secondary, .36f));
        g.fill(x, y, x + 1, y + h, 0x1EFFFFFF);
        g.fill(x + w - 1, y, x + w, y + h, 0x1EFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        float c = Math.clamp(t, 0f, 1f);
        int aa = (a >>> 24) & 0xFF, ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        return ((Math.round(aa + (ba - aa) * c)) << 24)
            | ((Math.round(ar + (br - ar) * c)) << 16)
            | ((Math.round(ag + (bg - ag) * c)) << 8)
            | Math.round(ab + (bb - ab) * c);
    }

    public static int alpha(int argb, float factor) {
        int a = Math.clamp(Math.round(factor * 255f), 0, 255);
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    private static float[] toHsb(int rgb) {
        return Color.RGBtoHSB((rgb >>> 16) & 0xFF, (rgb >>> 8) & 0xFF, rgb & 0xFF, null);
    }

    private static int fromHsb(float h, float s, float b) {
        return 0xFF000000 | (Color.HSBtoRGB(h, s, b) & 0x00FFFFFF);
    }

    private static float wrap(float h) {
        float r = h % 1f;
        return r < 0f ? r + 1f : r;
    }
}
