package dev.koth.config;

import dev.koth.client.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;
import net.minecraft.client.MinecraftClient;
import dev.koth.client.KothClient;
import org.lwjgl.glfw.GLFW;

/** The original runtime persists a key code; KOTH's options persist its optional modifier mask. */
public final class KothKeyChord {
    private static final int MODIFIERS = GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT
        | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER;

    private KothKeyChord() {}

    public static String encode(int key, int modifiers) {
        int mask = modifiers & MODIFIERS;
        return key < 0 || mask == 0 ? Integer.toString(key) : mask + ":" + key;
    }

    public static int key(String value) {
        return Integer.parseInt(value.substring(value.indexOf(':') + 1));
    }

    public static int mask(String value) {
        int separator = value.indexOf(':');
        if (separator < 0) return 0;
        try {
            key(value);
            return Integer.parseInt(value.substring(0, separator)) & MODIFIERS;
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }

    public static String label(String value) {
        int mask = mask(value);
        var label = new StringBuilder();
        if ((mask & GLFW.GLFW_MOD_CONTROL) != 0) label.append("Ctrl + ");
        if ((mask & GLFW.GLFW_MOD_SHIFT) != 0) label.append("Shift + ");
        if ((mask & GLFW.GLFW_MOD_ALT) != 0) label.append("Alt + ");
        if ((mask & GLFW.GLFW_MOD_SUPER) != 0) label.append("Meta + ");
        return label.append(KothModuleBackend.keyLabel(key(value))).toString();
    }

    public static boolean isModifier(int key) {
        return key >= GLFW.GLFW_KEY_LEFT_SHIFT && key <= GLFW.GLFW_KEY_RIGHT_SUPER;
    }

    public static boolean held(int mask) {
        long window = MinecraftClient.getInstance().getWindow().getHandle();
        return has(window, mask, GLFW.GLFW_MOD_CONTROL, GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL)
            && has(window, mask, GLFW.GLFW_MOD_SHIFT, GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT)
            && has(window, mask, GLFW.GLFW_MOD_ALT, GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT)
            && has(window, mask, GLFW.GLFW_MOD_SUPER, GLFW.GLFW_KEY_LEFT_SUPER, GLFW.GLFW_KEY_RIGHT_SUPER);
    }

    private static boolean has(long window, int mask, int modifier, int left, int right) {
        if ((mask & modifier) == 0) return true;
        return GLFW.glfwGetKey(window, left) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(window, right) == GLFW.GLFW_PRESS;
    }
}
