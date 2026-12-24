package dev.koth.visuals.module.impl.cosmetics.trail;

public enum TrailStyle {
   LINE("Line", "A clean line of light that glows softly behind you."),
   PATH("Path", "A soft path of light glows on the ground behind you."),
   HELIX("Helix", "Two fine threads of light that wind around each other."),
   STARDUST("Stardust", "Soft motes of light drift up from your steps.");

   public final String displayName;
   public final String description;

   private TrailStyle(String displayName, String description) {
      this.displayName = displayName;
      this.description = description;
   }

   public static String[] names() {
      TrailStyle[] trailStyles = values();
      String[] names = new String[trailStyles.length];

      for (int i = 0; i < trailStyles.length; i++) {
         names[i] = trailStyles[i].displayName;
      }

      return names;
   }

   public static TrailStyle of(String text) {
      for (TrailStyle of : values()) {
         if (of.displayName.equals(text)) {
            return of;
         }
      }

      return LINE;
   }

   boolean atHips() {
      return this == LINE || this == HELIX;
   }
}
