package dev.koth.hud.pill;

import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Keystrokes block of the pill HUD: W / A S D keys, LMB / RMB keys with clicks per second, and a space bar.
 * A pressed key eases to a near-white fill with dark ink in about 80 ms.
 *
 * The reference sits on half GUI units (LMB / RMB are 29.5 units wide, text sizes 7.5 / 6.5 / 5), so the block is
 * laid out in half units (one screenshot pixel at GUI scale 2) under a 0.5 pose scale; KothPaint and KothTypography
 * follow the pose and still rasterize at the real framebuffer density.
 */
public final class PillKeystrokes {
    private PillKeystrokes() {}

    /** Live key state and clicks per second. */
    public record Data(boolean forward, boolean left, boolean back, boolean right, boolean attack, boolean use,
                       boolean jump, int leftCps, int rightCps) {}

    // ---- measured colours (ARGB) ----------------------------------------------------------------------------------
    /** Key fill: neutral near-black, ~84% opaque (solved over the grey sky and over the purple cape behind it). */
    private static final int KEY_FILL = 0xD6090C0F;
    private static final int KEY_INK = 0xFFBEC0C0;
    private static final int KEY_LABEL = 0xFF76787A;
    private static final int SPACE_LINE = 0xFF66616B;
    private static final int PRESSED_FILL = 0xF2ECEDF0;
    private static final int PRESSED_INK = 0xFF0C0E12;
    private static final int PRESSED_LABEL = 0xFF5A5C62;
    private static final int PRESSED_LINE = 0xFF8A8790;

    // ---- layout in half GUI units ---------------------------------------------------------------------------------
    private static final int KEY = 38, GAP = 4, PITCH = KEY + GAP, RADIUS = 12;
    private static final int TOTAL_W = 3 * KEY + 2 * GAP;
    private static final int MOUSE_W = (TOTAL_W - GAP) / 2;
    private static final int SPACE_Y = 3 * PITCH, SPACE_H = 18;
    private static final int LINE_W = 30, LINE_H = 2;
    private static final int TOTAL_H = SPACE_Y + SPACE_H;

    private static final int LETTER_SIZE = 15, LABEL_SIZE = 10, VALUE_SIZE = 12;
    /** Cap centres inside a mouse key, from its top edge. */
    private static final float LABEL_CENTRE = 9f, VALUE_CENTRE = 21f;

    private static final float EASE_MS = 80f;

    // ---- clicks per second --------------------------------------------------------------------------------------
    private static final int WINDOW_MS = 1000;
    private static final long[][] clicks = {new long[64], new long[64]};
    private static final int[] heads = new int[2], counts = new int[2];
    private static boolean hooked;
    private static boolean lastAttack, lastUse;

    private static final String[] CPS = new String[100];
    private static final float[] progress = new float[7];
    private static long lastFrame;

    /** Records a mouse click; {@code button} 0 = left, 1 = right. Call from the mouse button hook on press. */
    public static synchronized void onClick(int button) {
        hooked = true;
        record(button, System.currentTimeMillis());
    }

    private static void record(int button, long now) {
        if (button != 0 && button != 1) return;
        long[] ring = clicks[button];
        ring[heads[button]] = now;
        heads[button] = (heads[button] + 1) % ring.length;
        counts[button] = Math.min(ring.length, counts[button] + 1);
    }

    private static synchronized int cps(int button, long now) {
        long[] ring = clicks[button];
        int n = 0;
        for (int i = 0; i < counts[button]; i++) {
            if (now - ring[(heads[button] - 1 - i + ring.length) % ring.length] < WINDOW_MS) n++;
            else break;
        }
        return n;
    }

    public static Data sample(MinecraftClient mc) {
        var options = mc.options;
        boolean attack = options.attackKey.isPressed(), use = options.useKey.isPressed();
        long now = System.currentTimeMillis();
        synchronized (PillKeystrokes.class) {
            // Fallback when no mouse hook calls onClick: count press edges seen per frame.
            if (!hooked && mc.currentScreen == null) {
                if (attack && !lastAttack) record(0, now);
                if (use && !lastUse) record(1, now);
            }
            lastAttack = attack;
            lastUse = use;
        }
        return new Data(options.forwardKey.isPressed(), options.leftKey.isPressed(), options.backKey.isPressed(),
            options.rightKey.isPressed(), attack, use, options.jumpKey.isPressed(), cps(0, now), cps(1, now));
    }

    public static Data preview() {
        return new Data(false, false, false, false, false, false, false, 0, 0);
    }

    public static int width(KothTypography type) {
        return TOTAL_W / 2;
    }

    public static int height() {
        return TOTAL_H / 2;
    }

    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent, Data data) {
        long now = System.nanoTime();
        float step = lastFrame == 0 ? 1f : Math.min(1f, (now - lastFrame) / 1_000_000f / EASE_MS);
        lastFrame = now;
        boolean[] pressed = {data.forward(), data.left(), data.back(), data.right(), data.attack(), data.use(), data.jump()};
        for (int i = 0; i < progress.length; i++) {
            progress[i] = pressed[i] ? Math.min(1f, progress[i] + step) : Math.max(0f, progress[i] - step);
        }

        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.scale(0.5f, 0.5f);
        try {
            letterKey(g, paint, type, "W", PITCH, 0, ease(progress[0]));
            letterKey(g, paint, type, "A", 0, PITCH, ease(progress[1]));
            letterKey(g, paint, type, "S", PITCH, PITCH, ease(progress[2]));
            letterKey(g, paint, type, "D", 2 * PITCH, PITCH, ease(progress[3]));
            mouseKey(g, paint, type, "LMB", data.leftCps(), 0, 2 * PITCH, ease(progress[4]));
            mouseKey(g, paint, type, "RMB", data.rightCps(), TOTAL_W - MOUSE_W, 2 * PITCH, ease(progress[5]));

            float t = ease(progress[6]);
            PillKit.card(g, paint, 0, SPACE_Y, TOTAL_W, SPACE_H, SPACE_H / 2, mix(KEY_FILL, PRESSED_FILL, t));
            PillKit.card(g, paint, (TOTAL_W - LINE_W) / 2, SPACE_Y + (SPACE_H - LINE_H) / 2, LINE_W, LINE_H, 1,
                mix(SPACE_LINE, PRESSED_LINE, t));
        } finally {
            pose.popMatrix();
        }
    }

    private static void letterKey(DrawContext g, KothPaint paint, KothTypography type, String letter, int x, int y, float t) {
        PillKit.card(g, paint, x, y, KEY, KEY, RADIUS, mix(KEY_FILL, PRESSED_FILL, t));
        int w = type.width(letter, LETTER_SIZE, true);
        type.draw(g, letter, x + Math.round((KEY - w) / 2f), Math.round(y + KEY / 2f - type.capMiddle(LETTER_SIZE, true)),
            LETTER_SIZE, mix(KEY_INK, PRESSED_INK, t), true);
    }

    private static void mouseKey(DrawContext g, KothPaint paint, KothTypography type, String label, int cps, int x, int y, float t) {
        PillKit.card(g, paint, x, y, MOUSE_W, KEY, RADIUS, mix(KEY_FILL, PRESSED_FILL, t));
        int lw = type.width(label, LABEL_SIZE, true);
        type.draw(g, label, x + Math.round((MOUSE_W - lw) / 2f), Math.round(y + LABEL_CENTRE - type.capMiddle(LABEL_SIZE, true)),
            LABEL_SIZE, mix(KEY_LABEL, PRESSED_LABEL, t), true);
        String value = cpsText(cps);
        int vw = type.width(value, VALUE_SIZE, true);
        type.draw(g, value, x + Math.round((MOUSE_W - vw) / 2f), Math.round(y + VALUE_CENTRE - type.capMiddle(VALUE_SIZE, true)),
            VALUE_SIZE, mix(KEY_INK, PRESSED_INK, t), true);
    }

    private static String cpsText(int cps) {
        if (cps < 0 || cps >= CPS.length) return cps + " CPS";
        String text = CPS[cps];
        if (text == null) CPS[cps] = text = cps + " CPS";
        return text;
    }

    private static float ease(float t) {
        return t * t * (3f - 2f * t);
    }

    private static int mix(int from, int to, float t) {
        if (t <= 0f) return from;
        if (t >= 1f) return to;
        int a = Math.round((from >>> 24) + ((to >>> 24) - (from >>> 24)) * t);
        int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * t);
        int gr = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * t);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return a << 24 | r << 16 | gr << 8 | b;
    }
}
