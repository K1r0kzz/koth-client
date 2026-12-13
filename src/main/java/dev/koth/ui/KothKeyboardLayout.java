package dev.koth.ui;

import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/**
 * A full-size ANSI keyboard in key units: function row, main block, navigation cluster and number pad.
 * Positions are in units (1 = one letter key); the dashboard scales them to fit.
 */
public final class KothKeyboardLayout {
    public record Key(String label, int code, float x, float y, float w, float h) {}

    /** Main block width, navigation cluster and number pad, in units. */
    public static final float MAIN = 15, NAV_X = 15.5f, NAV = 3, PAD_X = 19f, PAD = 4, ROWS = 6.5f;

    private KothKeyboardLayout() {}

    private static final class Row {
        final List<Key> keys;
        final float y;
        float x;
        Row(List<Key> keys, float y, float x) { this.keys = keys; this.y = y; this.x = x; }
        Row key(String label, int code) { return key(label, code, 1); }
        Row key(String label, int code, float w) { keys.add(new Key(label, code, x, y, w, 1)); x += w; return this; }
        Row gap(float w) { x += w; return this; }
    }

    public static List<Key> keys(boolean navigation, boolean numpad) {
        var keys = new ArrayList<Key>();
        // Function row.
        var f = new Row(keys, 0, 0).key("Esc", GLFW.GLFW_KEY_ESCAPE).gap(1);
        for (int i = 0; i < 12; i++) {
            f.key("F" + (i + 1), GLFW.GLFW_KEY_F1 + i);
            if (i == 3 || i == 7) f.gap(.5f);
        }
        float y = 1.5f;
        new Row(keys, y, 0).key("`", GLFW.GLFW_KEY_GRAVE_ACCENT).key("1", '1').key("2", '2').key("3", '3').key("4", '4')
            .key("5", '5').key("6", '6').key("7", '7').key("8", '8').key("9", '9').key("0", '0')
            .key("-", GLFW.GLFW_KEY_MINUS).key("=", GLFW.GLFW_KEY_EQUAL).key("Back", GLFW.GLFW_KEY_BACKSPACE, 2);
        letters(new Row(keys, y + 1, 0).key("Tab", GLFW.GLFW_KEY_TAB, 1.5f), "QWERTYUIOP")
            .key("[", GLFW.GLFW_KEY_LEFT_BRACKET).key("]", GLFW.GLFW_KEY_RIGHT_BRACKET).key("\\", GLFW.GLFW_KEY_BACKSLASH, 1.5f);
        letters(new Row(keys, y + 2, 0).key("Caps", GLFW.GLFW_KEY_CAPS_LOCK, 1.75f), "ASDFGHJKL")
            .key(";", GLFW.GLFW_KEY_SEMICOLON).key("'", GLFW.GLFW_KEY_APOSTROPHE).key("Enter", GLFW.GLFW_KEY_ENTER, 2.25f);
        letters(new Row(keys, y + 3, 0).key("Shift", GLFW.GLFW_KEY_LEFT_SHIFT, 2.25f), "ZXCVBNM")
            .key(",", GLFW.GLFW_KEY_COMMA).key(".", GLFW.GLFW_KEY_PERIOD).key("/", GLFW.GLFW_KEY_SLASH)
            .key("Shift", GLFW.GLFW_KEY_RIGHT_SHIFT, 2.75f);
        new Row(keys, y + 4, 0).key("Ctrl", GLFW.GLFW_KEY_LEFT_CONTROL, 1.25f).key("Win", GLFW.GLFW_KEY_LEFT_SUPER, 1.25f)
            .key("Alt", GLFW.GLFW_KEY_LEFT_ALT, 1.25f).key("Space", GLFW.GLFW_KEY_SPACE, 6.25f)
            .key("Alt", GLFW.GLFW_KEY_RIGHT_ALT, 1.25f).key("Win", GLFW.GLFW_KEY_RIGHT_SUPER, 1.25f)
            .key("Menu", GLFW.GLFW_KEY_MENU, 1.25f).key("Ctrl", GLFW.GLFW_KEY_RIGHT_CONTROL, 1.25f);
        if (navigation) {
            new Row(keys, 0, NAV_X).key("PrtSc", GLFW.GLFW_KEY_PRINT_SCREEN).key("ScrLk", GLFW.GLFW_KEY_SCROLL_LOCK)
                .key("Pause", GLFW.GLFW_KEY_PAUSE);
            new Row(keys, y, NAV_X).key("Ins", GLFW.GLFW_KEY_INSERT).key("Home", GLFW.GLFW_KEY_HOME).key("PgUp", GLFW.GLFW_KEY_PAGE_UP);
            new Row(keys, y + 1, NAV_X).key("Del", GLFW.GLFW_KEY_DELETE).key("End", GLFW.GLFW_KEY_END).key("PgDn", GLFW.GLFW_KEY_PAGE_DOWN);
            new Row(keys, y + 3, NAV_X + 1).key("↑", GLFW.GLFW_KEY_UP);
            new Row(keys, y + 4, NAV_X).key("←", GLFW.GLFW_KEY_LEFT).key("↓", GLFW.GLFW_KEY_DOWN).key("→", GLFW.GLFW_KEY_RIGHT);
        }
        if (numpad) {
            new Row(keys, y, PAD_X).key("Num", GLFW.GLFW_KEY_NUM_LOCK).key("/", GLFW.GLFW_KEY_KP_DIVIDE)
                .key("*", GLFW.GLFW_KEY_KP_MULTIPLY).key("-", GLFW.GLFW_KEY_KP_SUBTRACT);
            new Row(keys, y + 1, PAD_X).key("7", GLFW.GLFW_KEY_KP_7).key("8", GLFW.GLFW_KEY_KP_8).key("9", GLFW.GLFW_KEY_KP_9);
            new Row(keys, y + 2, PAD_X).key("4", GLFW.GLFW_KEY_KP_4).key("5", GLFW.GLFW_KEY_KP_5).key("6", GLFW.GLFW_KEY_KP_6);
            new Row(keys, y + 3, PAD_X).key("1", GLFW.GLFW_KEY_KP_1).key("2", GLFW.GLFW_KEY_KP_2).key("3", GLFW.GLFW_KEY_KP_3);
            new Row(keys, y + 4, PAD_X).key("0", GLFW.GLFW_KEY_KP_0, 2).key(".", GLFW.GLFW_KEY_KP_DECIMAL);
            keys.add(new Key("+", GLFW.GLFW_KEY_KP_ADD, PAD_X + 3, y + 1, 1, 2));
            keys.add(new Key("Ent", GLFW.GLFW_KEY_KP_ENTER, PAD_X + 3, y + 3, 1, 2));
        }
        return keys;
    }

    private static Row letters(Row row, String letters) {
        for (char c : letters.toCharArray()) row.key(String.valueOf(c), c);
        return row;
    }

    /** Width in units for the chosen clusters. */
    public static float width(boolean navigation, boolean numpad) {
        return numpad ? PAD_X + PAD : navigation ? NAV_X + NAV : MAIN;
    }
}
