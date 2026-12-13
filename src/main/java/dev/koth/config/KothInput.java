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
import net.minecraft.client.util.InputUtil;
import dev.koth.client.KothClient;
import org.lwjgl.glfw.GLFW;

/** Polls the configured use key without depending on its synthetic pressed state. */
public final class KothInput {
    private KothInput() {}

    public static boolean useHeld() {
        var client = MinecraftClient.getInstance();
        if (client == null || client.options == null) return false;
        var key = InputUtil.fromTranslationKey(client.options.useKey.getBoundKeyTranslationKey());
        int code = key.getCode();
        if (code < 0) return false;
        long window = client.getWindow().getHandle();
        if (key.getCategory() == InputUtil.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, code) == GLFW.GLFW_PRESS;
        }
        return key.getCategory() == InputUtil.Type.KEYSYM
            && GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS;
    }
}
