package dev.koth.render;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.lwjgl.glfw.GLFW;

/**
 * Which system the game is running on. Uses only the JDK (and GLFW's constants), so it is safe to call from the
 * preLaunch entrypoint and mixin plugins, before Minecraft classes or an OpenGL context exist.
 */
public final class KothPlatform {
    private static final boolean MAC = osName().contains("mac") || osName().contains("darwin");
    private static final boolean WINDOWS = osName().startsWith("windows");
    private static final boolean MOBILE = detectMobile();
    /** Modifier of copy/paste shortcuts: Ctrl, and on macOS Command as well. Test with {@code (modifiers & SHORTCUT) != 0}. */
    public static final int SHORTCUT = MAC ? GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL;

    private KothPlatform() {}

    public static boolean mac() { return MAC; }
    public static boolean windows() { return WINDOWS; }
    /** True inside Java launchers for phones and tablets (PojavLauncher, Zalith, FCL, Amethyst). */
    public static boolean mobile() { return MOBILE; }

    private static String osName() { return System.getProperty("os.name", "").toLowerCase(Locale.ROOT); }

    private static boolean detectMobile() {
        String forced = System.getProperty("koth.mobile", "").trim().toLowerCase(Locale.ROOT);
        if (forced.equals("on") || forced.equals("true")) return true;
        if (forced.equals("off") || forced.equals("false")) return false;
        if (WINDOWS) return false;
        String[] envs = {"POJAV_RENDERER", "POJAV_NATIVEDIR", "LIBGL_ES", "MOBILEGLUES", "FCL_NATIVEDIR", "ZALITH_RENDERER", "ANDROID_ROOT"};
        for (String env : envs) {
            try {
                if (System.getenv(env) != null) return true;
            } catch (SecurityException ignored) {
            }
        }
        String props = (System.getProperty("java.vendor", "") + " " + System.getProperty("java.vm.name", "") + " "
            + System.getProperty("java.home", "") + " " + System.getProperty("os.name", "") + " "
            + System.getProperty("os.version", "") + " " + System.getProperty("user.home", "") + " "
            + System.getProperty("user.dir", "")).toLowerCase(Locale.ROOT);
        for (String marker : new String[]{"android", "pojav", "zalith", "/data/user/", "/data/data/", "/storage/emulated/", "/var/mobile/"}) {
            if (props.contains(marker)) return true;
        }
        try {
            return Files.exists(Path.of("/system/build.prop")) && Files.isDirectory(Path.of("/system/framework"));
        } catch (RuntimeException ignored) {
            return false;
        }
    }
}
