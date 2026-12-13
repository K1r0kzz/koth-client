package dev.koth.render;

import java.util.Locale;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Detects GL stacks where KOTH's raw-GL / full-screen effects are known to misbehave and turns them off.
 * Limited stacks: macOS (Apple OpenGL 4.1 core over Metal) and mobile launchers (Pojav, Zalith, FCL) that
 * translate desktop GL to GLES (MobileGlues, LTW, gl4es, ANGLE, Zink). On those, scene copies, custom
 * framebuffer passes, live blur and the custom sky are skipped so the frame is never covered by black.
 * Override with -Dkoth.renderCompat=on|off.
 */
public final class RenderCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("KOTH");
    private static final String[] LIMITED_RENDERERS = {
        "apple", "metal", "opengl es", "mobileglues", "gl4es", "ltw", "zink", "angle",
        "adreno", "mali", "powervr", "virgl", "llvmpipe", "softpipe", "swiftshader"
    };
    private static volatile Boolean cached;

    private RenderCompat() {}

    /** True when KOTH should skip its own raw-GL and full-screen effects. */
    public static boolean limited() {
        Boolean value = cached;
        if (value != null) return value;
        String override = System.getProperty("koth.renderCompat", "").trim().toLowerCase(Locale.ROOT);
        if (override.equals("on") || override.equals("true")) return remember(true, "forced by -Dkoth.renderCompat");
        if (override.equals("off") || override.equals("false")) return remember(false, "disabled by -Dkoth.renderCompat");
        if (Util.getOperatingSystem() == Util.OperatingSystem.OSX) return remember(true, "macOS");
        if (isMobileLauncher()) return remember(true, "mobile launcher");
        String gl = glStrings();
        if (gl == null) return false; // no GL context yet: decide again later
        for (String marker : LIMITED_RENDERERS) {
            if (gl.contains(marker)) return remember(true, "renderer " + gl);
        }
        return remember(false, "renderer " + gl);
    }

    private static boolean isMobileLauncher() {
        String[] envs = {"POJAV_RENDERER", "POJAV_NATIVEDIR", "LIBGL_ES", "MOBILEGLUES", "FCL_NATIVEDIR", "ZALITH_RENDERER"};
        for (String env : envs) {
            try {
                if (System.getenv(env) != null) return true;
            } catch (SecurityException ignored) {
            }
        }
        String props = (System.getProperty("java.vendor", "") + " " + System.getProperty("java.vm.name", "") + " "
            + System.getProperty("java.home", "") + " " + System.getProperty("os.name", "") + " "
            + System.getProperty("user.home", "")).toLowerCase(Locale.ROOT);
        return props.contains("android") || props.contains("pojav") || props.contains("zalith")
            || props.contains("fcl") || props.contains("/data/user/") || props.contains("/data/data/");
    }

    private static String glStrings() {
        try {
            if (org.lwjgl.opengl.GL.getCapabilities() == null) return null;
            String renderer = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER);
            String version = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_VERSION);
            String vendor = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_VENDOR);
            if (renderer == null && version == null) return null;
            return (vendor + " | " + renderer + " | " + version).toLowerCase(Locale.ROOT);
        } catch (Throwable notReady) {
            return null;
        }
    }

    private static boolean remember(boolean value, String reason) {
        cached = value;
        if (value) {
            LOGGER.warn("KOTH render compatibility mode ON ({}): custom GL effects, live blur and custom sky disabled", reason);
        } else {
            LOGGER.info("KOTH render compatibility mode off ({})", reason);
        }
        return value;
    }
}
