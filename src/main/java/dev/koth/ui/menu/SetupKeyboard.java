package dev.koth.ui.menu;

import dev.koth.render.KothTypography;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.lwjgl.glfw.GLFW;

/**
 * The keyboard on the setup wizard's last page: a compact aluminium board with all six rows, painted with Java2D. The
 * letters are the ones printed on this PC's keyboard layout. Every key knows its GLFW code, so the wizard can light the
 * menu key where it really is and push down the keys you press.
 */
final class SetupKeyboard {
    private static final int UNIT = 74, GAP = 8, PAD = 20, FUNCTION_ROW = 55;
    static final int WIDTH = 16 * UNIT - GAP + PAD * 2, HEIGHT = PAD * 2 + FUNCTION_ROW + 5 * UNIT - GAP;
    static final int RADIUS = 28;
    private static final float KEY_RADIUS = 11;
    /** A key's picture reaches this far past its cap (the recess around it and its lower edge). */
    static final int BLEED = 4;

    private enum Legend { LETTER, SMALL, LEFT, RIGHT, WINDOWS, UP, DOWN, BACK, FORWARD }

    /** One key: where its cap is on the board and what is printed on it. */
    record Key(int code, String label, Legend legend, int x, int y, int w, int h) {
        float centerX() { return x + w / 2f; }
        float centerY() { return y + h / 2f; }
    }

    private final List<Key> keys = new ArrayList<>();
    private float cursor;
    private int rowY, rowH;

    SetupKeyboard() {
        row(0, FUNCTION_ROW - GAP);
        key(GLFW.GLFW_KEY_ESCAPE, "esc", Legend.SMALL, 1);
        for (int i = 0; i < 12; i++) key(GLFW.GLFW_KEY_F1 + i, "F" + (i + 1), Legend.SMALL, 1);
        key(GLFW.GLFW_KEY_PRINT_SCREEN, "prt sc", Legend.SMALL, 1);
        key(GLFW.GLFW_KEY_INSERT, "ins", Legend.SMALL, 1);
        key(GLFW.GLFW_KEY_DELETE, "del", Legend.SMALL, 1);

        row(FUNCTION_ROW, UNIT - GAP);
        letters("`", GLFW.GLFW_KEY_GRAVE_ACCENT);
        for (int i = 1; i <= 10; i++) letters(String.valueOf(i % 10), GLFW.GLFW_KEY_0 + i % 10);
        letters("-=", GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_EQUAL);
        key(GLFW.GLFW_KEY_BACKSPACE, "backspace", Legend.RIGHT, 2);
        key(GLFW.GLFW_KEY_HOME, "home", Legend.SMALL, 1);

        row(FUNCTION_ROW + UNIT, UNIT - GAP);
        key(GLFW.GLFW_KEY_TAB, "tab", Legend.LEFT, 1.5f);
        alphabet("QWERTYUIOP");
        letters("[]", GLFW.GLFW_KEY_LEFT_BRACKET, GLFW.GLFW_KEY_RIGHT_BRACKET);
        key(GLFW.GLFW_KEY_BACKSLASH, printed(GLFW.GLFW_KEY_BACKSLASH, "\\"), Legend.LETTER, 1.5f);
        key(GLFW.GLFW_KEY_PAGE_UP, "pg up", Legend.SMALL, 1);

        row(FUNCTION_ROW + 2 * UNIT, UNIT - GAP);
        key(GLFW.GLFW_KEY_CAPS_LOCK, "caps lock", Legend.LEFT, 1.75f);
        alphabet("ASDFGHJKL");
        letters(";'", GLFW.GLFW_KEY_SEMICOLON, GLFW.GLFW_KEY_APOSTROPHE);
        key(GLFW.GLFW_KEY_ENTER, "enter", Legend.RIGHT, 2.25f);
        key(GLFW.GLFW_KEY_PAGE_DOWN, "pg dn", Legend.SMALL, 1);

        row(FUNCTION_ROW + 3 * UNIT, UNIT - GAP);
        key(GLFW.GLFW_KEY_LEFT_SHIFT, "shift", Legend.LEFT, 2.25f);
        alphabet("ZXCVBNM");
        letters(",./", GLFW.GLFW_KEY_COMMA, GLFW.GLFW_KEY_PERIOD, GLFW.GLFW_KEY_SLASH);
        key(GLFW.GLFW_KEY_RIGHT_SHIFT, "shift", Legend.RIGHT, 1.75f);
        key(GLFW.GLFW_KEY_UP, "", Legend.UP, 1);
        key(GLFW.GLFW_KEY_END, "end", Legend.SMALL, 1);

        row(FUNCTION_ROW + 4 * UNIT, UNIT - GAP);
        key(GLFW.GLFW_KEY_LEFT_CONTROL, "ctrl", Legend.LEFT, 1.25f);
        key(GLFW.GLFW_KEY_LEFT_SUPER, "", Legend.WINDOWS, 1.25f);
        key(GLFW.GLFW_KEY_LEFT_ALT, "alt", Legend.LEFT, 1.25f);
        key(GLFW.GLFW_KEY_SPACE, "", Legend.LETTER, 6.25f);
        key(GLFW.GLFW_KEY_RIGHT_ALT, "alt", Legend.SMALL, 1);
        key(GLFW.GLFW_KEY_MENU, "menu", Legend.SMALL, 1);
        key(GLFW.GLFW_KEY_RIGHT_CONTROL, "ctrl", Legend.SMALL, 1);
        key(GLFW.GLFW_KEY_LEFT, "", Legend.BACK, 1);
        key(GLFW.GLFW_KEY_DOWN, "", Legend.DOWN, 1);
        key(GLFW.GLFW_KEY_RIGHT, "", Legend.FORWARD, 1);
    }

    List<Key> keys() { return keys; }

    /** The key with this GLFW code, or null when the board does not have it (numpad, F13 and up, mouse buttons). */
    Key find(int code) {
        for (Key key : keys) if (key.code == code) return key;
        return null;
    }

    /** A key that is not on the board, to show beside it. */
    static Key loose(int code, String name, int x, int y) {
        return new Key(code, name.toLowerCase(Locale.ROOT), Legend.SMALL, x, y, Math.round(1.5f * UNIT) - GAP, UNIT - GAP);
    }

    private void row(int y, int h) {
        rowY = PAD + y;
        rowH = h;
        cursor = 0;
    }

    private void key(int code, String label, Legend legend, float units) {
        keys.add(new Key(code, label, legend, PAD + Math.round(cursor * UNIT), rowY, Math.round(units * UNIT) - GAP, rowH));
        cursor += units;
    }

    private void letters(String names, int... codes) {
        for (int i = 0; i < codes.length; i++) key(codes[i], printed(codes[i], names.substring(i, i + 1)), Legend.LETTER, 1);
    }

    /** Letter keys: their GLFW codes are the letters themselves. */
    private void alphabet(String names) {
        for (int i = 0; i < names.length(); i++) letters(names.substring(i, i + 1), names.charAt(i));
    }

    /** What this PC's layout prints on the key, or the US one when the system does not say. */
    private static String printed(int code, String fallback) {
        try {
            String name = GLFW.glfwGetKeyName(code, 0);
            if (name != null && name.codePointCount(0, name.length()) == 1 && !name.isBlank()) return name.toUpperCase(Locale.ROOT);
        } catch (RuntimeException | LinkageError unavailable) {
            // Phone launchers have no key names.
        }
        return fallback;
    }

    // ---- painting ----

    void paintBoard(Graphics2D pen) {
        setup(pen);
        pen.setPaint(metal());
        pen.fill(round(0, 0, WIDTH, HEIGHT, RADIUS));
        pen.setStroke(new BasicStroke(1.5f));
        pen.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 235), 0, HEIGHT, new Color(150, 151, 158, 150)));
        pen.draw(round(.75f, .75f, WIDTH - 1.5f, HEIGHT - 1.5f, RADIUS - .75f));
        for (Key key : keys) paintKey(pen, key, false, 0);
    }

    private static GradientPaint metal() {
        return new GradientPaint(0, 0, new Color(0xE3E4E8), 0, HEIGHT, new Color(0xCBCCD2));
    }

    /** The key and the recess it sits in, opaque, at its place on the board. {@code down}: 0 up, 1 pushed in. */
    void paintKey(Graphics2D pen, Key key, boolean lit, float down) {
        setup(pen);
        var recess = round(key.x - 3, key.y - 3, key.w + 6, key.h + 7, KEY_RADIUS + 3);
        pen.setPaint(metal());
        pen.fill(recess);
        pen.setPaint(new GradientPaint(0, key.y - 3, new Color(60, 62, 72, 74), 0, key.y + key.h + 4, new Color(60, 62, 72, 34)));
        pen.fill(recess);
        cap(pen, key, lit, down);
    }

    private static void cap(Graphics2D pen, Key key, boolean lit, float down) {
        float depth = 3.2f - 2.4f * down, y = key.y + 2.4f * down;
        // The front edge of the cap, then its top.
        pen.setColor(lit ? new Color(0x0052B8) : new Color(0xA9ABB4));
        pen.fill(round(key.x, y + depth, key.w, key.h, KEY_RADIUS));
        var top = round(key.x, y, key.w, key.h, KEY_RADIUS);
        pen.setPaint(lit ? new GradientPaint(0, y, new Color(0x2F95FF), 0, y + key.h, new Color(0x0071EE))
            : new GradientPaint(0, y, Color.WHITE, 0, y + key.h, new Color(0xF1F1F4)));
        pen.fill(top);
        if (down > 0) {
            pen.setColor(new Color(0, 0, 0, Math.round(16 * down)));
            pen.fill(top);
        }
        pen.setStroke(new BasicStroke(1.2f));
        pen.setPaint(new GradientPaint(0, y, new Color(255, 255, 255, lit ? 120 : 255), 0, y + key.h * .5f, new Color(255, 255, 255, 0)));
        pen.draw(round(key.x + .6f, y + .6f, key.w - 1.2f, key.h - 1.2f, KEY_RADIUS - .6f));
        legend(pen, key, y, lit ? Color.WHITE : new Color(0x4A4A50));
    }

    private static void legend(Graphics2D pen, Key key, float y, Color ink) {
        pen.setColor(ink);
        float cx = key.x + key.w / 2f, cy = y + key.h / 2f;
        switch (key.legend) {
            case LETTER -> centered(pen, key.label, 21, cx, cy);
            case SMALL -> centered(pen, key.label, key.label.length() > 7 ? 11.5f : 14, cx, cy);
            case LEFT, RIGHT -> {
                pen.setFont(font(14.5f));
                float w = (float) pen.getFont().getStringBounds(key.label, pen.getFontRenderContext()).getWidth();
                pen.drawString(key.label, key.legend == Legend.LEFT ? key.x + 11 : key.x + key.w - 11 - w, y + key.h - 12.5f);
            }
            case WINDOWS -> {
                float s = 7.6f, g = 1.6f;
                for (int i = 0; i < 4; i++) {
                    pen.fill(new Rectangle2D.Float(i % 2 == 0 ? cx - g / 2 - s : cx + g / 2, i < 2 ? cy - g / 2 - s : cy + g / 2, s, s));
                }
            }
            default -> {
                double turn = key.legend == Legend.DOWN ? Math.PI : key.legend == Legend.BACK ? -Math.PI / 2
                    : key.legend == Legend.FORWARD ? Math.PI / 2 : 0;
                var arrow = new Path2D.Float();
                arrow.moveTo(0, -5.2);
                arrow.lineTo(6.4, 4.4);
                arrow.lineTo(-6.4, 4.4);
                arrow.closePath();
                var saved = pen.getTransform();
                pen.translate(cx, cy);
                pen.rotate(turn);
                pen.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                pen.fill(arrow);
                pen.draw(arrow);
                pen.setTransform(saved);
            }
        }
    }

    /** Centred on the height of the capitals, so punctuation keeps its natural place above or below. */
    private static void centered(Graphics2D pen, String text, float size, float cx, float cy) {
        if (text.isEmpty()) return;
        pen.setFont(font(size));
        var context = pen.getFontRenderContext();
        double capital = pen.getFont().createGlyphVector(context, "H").getVisualBounds().getHeight();
        double w = pen.getFont().getStringBounds(text, context).getWidth();
        pen.drawString(text, (float) (cx - w / 2), (float) (cy + capital / 2));
    }

    private static Font regular;

    private static Font font(float size) {
        if (regular == null) regular = KothTypography.bundled("inter-regular.ttf", Font.PLAIN);
        return regular == null ? new Font(Font.SANS_SERIF, Font.PLAIN, 1).deriveFont(size) : regular.deriveFont(size);
    }

    private static Shape round(float x, float y, float w, float h, float r) {
        return new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2);
    }

    private static void setup(Graphics2D pen) {
        pen.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        pen.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
}
