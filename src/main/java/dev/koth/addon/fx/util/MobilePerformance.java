package dev.koth.addon.fx.util;

/** The Android scaler: in phone launchers effects use their lighter passes and about half the particles; elsewhere nothing changes. */
public final class MobilePerformance {
   private MobilePerformance() {}
   public static boolean isAndroid() { return dev.koth.render.KothPlatform.mobile(); }
   public static boolean active() { return isAndroid(); }
   public static int segments(int original, int minimum) { return scaled(original, minimum); }
   public static int particles(int original, int minimum) { return scaled(original, minimum); }
   public static int trailSamples(int original, int minimum) { return scaled(original, minimum); }
   private static int scaled(int original, int minimum) { return active() ? Math.max(Math.min(original, minimum), original / 2) : original; }
   public static int uiSegments(int original, float radiusPixels) { return original; }
}
