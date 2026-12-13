package dev.koth.addon.fx.util;

/** KothVisuals's Android/low-end scaler. KOTH runs on desktop, so it always passes values through. */
public final class MobilePerformance {
   private MobilePerformance() {}
   public static boolean isAndroid() { return false; }
   public static boolean active() { return false; }
   public static int segments(int original, int minimum) { return original; }
   public static int particles(int original, int minimum) { return original; }
   public static int trailSamples(int original, int minimum) { return original; }
   public static int uiSegments(int original, float radiusPixels) { return original; }
}
