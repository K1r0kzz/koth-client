package dev.koth.visuals.module.impl.cosmetics.halo;

public enum HaloDesign {
   SERAPH("Seraph", "Celestial", "A ring of soft light, your colour glowing round it", -924417, 0.0F, 0.0F, 0.0F),
   SIGIL("Sigil", "Arcane", "Two rings of light, the outer one broken into arcs that turn slowly", -3561473, 0.0F, 0.0F, 0.0F),
   CROWN("Crown", "Royal", "Spires of light rise from the ring, a wave of light running round", -7512, 0.0F, 0.0F, 2.6F),
   STARDUST("Stardust", "Cosmic", "A band of tiny stars drifting round your head, twinkling", -4597761, 0.0F, 0.8F, 0.8F),
   ECLIPSE("Eclipse", "Shadow", "A dark ring, light spilling round its edge", -6521857, 0.0F, 0.15F, 0.3F),
   FALLEN("Fallen", "Broken", "A cracked halo, its pieces drifting apart, the breaks still glowing", -23618, 7.0F, 0.45F, 1.6F);

   public final String label;
   public final String family;
   public final String description;
   public final int accent;
   public final float lean;
   public final float below;
   public final float above;

   private HaloDesign(String text, String family, String description, int accent, float lean, float below, float above) {
      this.label = text;
      this.family = family;
      this.description = description;
      this.accent = accent;
      this.lean = lean;
      this.below = below;
      this.above = above;
   }

   public static String[] labels() {
      HaloDesign[] haloDesigns = values();
      String[] labels = new String[haloDesigns.length];

      for (int i = 0; i < haloDesigns.length; i++) {
         labels[i] = haloDesigns[i].label;
      }

      return labels;
   }

   public static HaloDesign byLabel(String text) {
      for (HaloDesign byLabel : values()) {
         if (byLabel.label.equals(text)) {
            return byLabel;
         }
      }

      return SERAPH;
   }
}
