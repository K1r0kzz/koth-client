package dev.koth.addon.fx.module.impl.client;

/** KothVisuals performance switches; in KOTH the optimised paths are always on. */
public final class PerformanceModule {
   private PerformanceModule() {}
   public static boolean optimizationsEnabled() { return true; }
   public static boolean mobileEffectsEnabled() { return false; }
   public static boolean frustumCulling() { return true; }
   public static long scanBudgetNanos() { return 2_000_000L; }
}
