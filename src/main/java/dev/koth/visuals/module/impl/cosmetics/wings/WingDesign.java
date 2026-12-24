package dev.koth.visuals.module.impl.cosmetics.wings;

import java.util.Locale;

public enum WingDesign {
   SERAPH("Seraph", "Feathers", "Broad, soft angel feathers that glow at their edges", -790785, WingDesign.WingShape.FEATHERS),
   RAVEN("Raven", "Feathers", "Dark, glossy feathers that shine in your colour", -12964516, WingDesign.WingShape.FEATHERS),
   PHOENIX("Phoenix", "Fire", "Feathers of living flame that flicker and give off embers", -26035, WingDesign.WingShape.FEATHERS),
   DRAGON("Dragon", "Scales", "Skin between long finger bones, with a claw and glowing veins", -7721147, WingDesign.WingShape.MEMBRANE),
   BUTTERFLY("Fairy", "Fae", "Butterfly wings with an eye and white spots", -7359233, WingDesign.WingShape.BUTTERFLY);

   private static final WingDesign[] ALL = values();
   public final String label;
   public final String family;
   public final String description;
   public final int accent;
   public final WingDesign.WingShape kind;

   private WingDesign(String text, String family, String description, int accent, WingDesign.WingShape wingShape) {
      this.label = text;
      this.family = family;
      this.description = description;
      this.accent = accent;
      this.kind = wingShape;
   }

   public boolean feathered() {
      return this.kind == WingDesign.WingShape.FEATHERS;
   }

   public static String[] labels() {
      String[] labels = new String[ALL.length];

      for (int i = 0; i < ALL.length; i++) {
         labels[i] = ALL[i].label;
      }

      return labels;
   }

   public static WingDesign byLabel(String part) {
      for (WingDesign wingDesign : ALL) {
         if (wingDesign.label.equalsIgnoreCase(part)) {
            return wingDesign;
         }
      }

      String lowerCase = part == null ? "" : part.toLowerCase(Locale.ROOT);

      return switch (lowerCase) {
         case "nocturne" -> RAVEN;
         case "butterfly" -> BUTTERFLY;
         default -> SERAPH;
      };
   }

   public int index() {
      return this.ordinal();
   }

   public static WingDesign at(int index) {
      return ALL[Math.floorMod(index, ALL.length)];
   }

   public static enum WingShape {
      FEATHERS,
      MEMBRANE,
      BUTTERFLY;
   }
}
