package dev.koth.engine.utils;

import java.util.function.Supplier;

public final class SusLiveScanCycle {
   private SusLiveScanCycle() {
   }

   public static <T> T tickBeforeScan(Supplier<T> liveTick, Runnable scan) {
      T findings = liveTick.get();
      scan.run();
      return findings;
   }
}
