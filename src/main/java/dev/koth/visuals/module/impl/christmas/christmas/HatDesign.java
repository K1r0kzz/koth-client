package dev.koth.visuals.module.impl.christmas.christmas;

import java.util.Arrays;

public enum HatDesign {
   SANTA("Santa", false),
   ELF("Elf", false),
   FROST("Frost", true),
   REINDEER("Reindeer", false),
   BEANIE("Beanie", true);

   public final String label;
   public final boolean tinted;

   private HatDesign(String text, boolean tinted) {
      this.label = text;
      this.tinted = tinted;
   }

   public static String[] labels() {
      return Arrays.stream(values()).map(hatDesign -> hatDesign.label).toArray(String[]::new);
   }

   public static HatDesign byLabel(String text) {
      for (HatDesign byLabel : values()) {
         if (byLabel.label.equals(text)) {
            return byLabel;
         }
      }

      return SANTA;
   }

   boolean cone() {
      return this == SANTA || this == ELF || this == FROST;
   }
}
