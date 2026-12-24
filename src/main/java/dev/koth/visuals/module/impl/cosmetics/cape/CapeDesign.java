package dev.koth.visuals.module.impl.cosmetics.cape;

public enum CapeDesign {
   KOTH("KOTH", "Signature", "The mark on deep violet, the light catching its glasses", -4222985),
   MIDNIGHT("Midnight", "Minimal", "Black satin, the mark drawn in one line of light", -5665803),
   PEARL("Pearl", "Minimal", "Pearl white with colour flowing through, the mark in violet", -2504449),
   NEBULA("Nebula", "Cosmos", "A violet nebula drifting slowly between the stars", -5210894),
   AURORA("Aurora", "Cosmos", "Northern lights over a snowy spruce forest", -9443147),
   ECLIPSE("Eclipse", "Cosmos", "A black sun in a slowly turning corona", -1845505),
   AMETHYST("Amethyst", "Minecraft", "Crystals from a geode, glittering as they catch the light", -4616961),
   END("The End", "Minecraft", "The End portal's starfield, drifting in layers", -8396608),
   CHERRY("Cherry", "Minecraft", "A cherry branch in bloom, petals drifting down", -678969);

   public final String label;
   public final String family;
   public final String description;
   public final int accent;

   private CapeDesign(String text, String family, String description, int accent) {
      this.label = text;
      this.family = family;
      this.description = description;
      this.accent = accent;
   }

   public static String[] labels() {
      CapeDesign[] capeDesigns = values();
      String[] labels = new String[capeDesigns.length];

      for (int i = 0; i < capeDesigns.length; i++) {
         labels[i] = capeDesigns[i].label;
      }

      return labels;
   }

   public static CapeDesign byLabel(String text) {
      for (CapeDesign byLabel : values()) {
         if (byLabel.label.equals(text)) {
            return byLabel;
         }
      }

      return KOTH;
   }
}
