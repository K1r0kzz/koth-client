package dev.koth.visuals.module.impl.cosmetics.auras;

public enum AuraStyle {
   ORBIT("Orbit", "Comets", "Three soft lights circle you, each trailing a fading tail."),
   FIREFLIES("Fireflies", "Motes", "Soft motes drift around you like fireflies on a summer night."),
   SPIRAL("Spiral", "Rising", "Threads of light spiral up around you and dissolve above your head."),
   CONSTELLATION("Constellation", "Stars", "A small constellation of stars turns slowly around you.");

   public final String displayName;
   public final String family;
   public final String description;

   private AuraStyle(String displayName, String family, String description) {
      this.displayName = displayName;
      this.family = family;
      this.description = description;
   }

   public static String[] names() {
      AuraStyle[] auraStyles = values();
      String[] names = new String[auraStyles.length];

      for (int i = 0; i < auraStyles.length; i++) {
         names[i] = auraStyles[i].displayName;
      }

      return names;
   }

   public static AuraStyle of(String part) {
      for (AuraStyle of : values()) {
         if (of.displayName.equalsIgnoreCase(part)) {
            return of;
         }
      }

      return ORBIT;
   }
}
