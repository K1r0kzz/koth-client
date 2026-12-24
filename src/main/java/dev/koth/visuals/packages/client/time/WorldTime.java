package dev.koth.visuals.packages.client.time;


public final class WorldTime {
   private WorldTime() {
   }

   public static int selectedTime(String text, int fallbackTicks) {
      return switch (text) {
         case "Morning" -> 0;
         case "Day" -> 6000;
         case "Sunset" -> 12000;
         case "Night" -> 18000;
         default -> Math.floorMod(fallbackTicks, 24000);
      };
   }

   public static long visualTime(long dayTime, int timeOfDay) {
      return dayTime - Math.floorMod(dayTime, 24000L) + Math.floorMod(timeOfDay, 24000);
   }
}
