package dev.koth.ui.aurora;

/** KothVisuals appearance state, fixed to KothVisuals's defaults; the accent follows KOTH's (refreshed each tick). */
public final class AuroraState {
    public static boolean liquidEffects = true;
    public static boolean accentSyncVisuals = true;
    public static String visualQuality = "High";
    public static float borderGlowStrength = 1.0f;
    public static float[] accentRgb = {0.61f, 0.48f, 1.0f};
    private AuroraState() {}
    public static void accent(int argb) {
        accentRgb = new float[]{(argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f};
    }
}
