package dev.koth.engine.utils;

public final class SusLiveNotice {
   private SusLiveNotice() {
   }

   public static String format(String reason, int distance, int x, int z) {
      String label = reason != null && !reason.isBlank() ? reason : "activity";
      return label + " · " + distance + "m · " + x + ", " + z;
   }
}
