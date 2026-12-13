package dev.koth.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

/** Pvp RenderUtil2/3: short synthetic key presses that are released unless you hold the key yourself. */
public final class Keys {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static int jumpTicks;
    private Keys() {}

    /** Presses jump for two ticks (RenderUtil2.a). */
    public static void jump() { mc.options.jumpKey.setPressed(true); jumpTicks = 2; }
    /** Cancels a pending synthetic jump (RenderUtil2.b). */
    public static void cancelJump() { if (jumpTicks > 0) { jumpTicks = 0; release(mc.options.jumpKey); } }
    /** Releases a key unless it is physically held (RenderUtil2.c). */
    public static void release(KeyBinding key) {
        if (!physical(key)) key.setPressed(false);
    }
    public static boolean physical(KeyBinding key) {
        var bound = InputUtil.fromTranslationKey(key.getBoundKeyTranslationKey());
        if (bound.getCategory() == InputUtil.Type.MOUSE) {
            return org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), bound.getCode()) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        }
        return bound.getCode() != -1 && InputUtil.isKeyPressed(mc.getWindow(), bound.getCode());
    }

    /** Whether a KOTH bind code is held (codes from 1000 are mouse buttons, like KOTH binds). */
    public static boolean down(int code) {
        if (code < 0) return false;
        long window = mc.getWindow().getHandle();
        if (code >= 1000) return org.lwjgl.glfw.GLFW.glfwGetMouseButton(window, code - 1000) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        return org.lwjgl.glfw.GLFW.glfwGetKey(window, code) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
    }
    /** Restores the use key to its physical state (Pvp InstantShield.m). */
    public static void releaseUse() { mc.options.useKey.setPressed(physical(mc.options.useKey)); }

    static void tick() {
        if (jumpTicks > 0 && --jumpTicks == 0) release(mc.options.jumpKey);
    }
}
