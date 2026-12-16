package dev.koth.combatengine.client.gui.dashboard;

public enum ConfigPrimaryAction {
   LOAD("Load", null, 0.0F),
   LOAD_OWN("Load", null, 0.0F),
   LOAD_COPY("Load", null, 0.0F),
   ADD("Load", null, 0.0F),
   SHOW_COPIES("Show copies", null, 0.0F),
   SAVE("Save", null, 72.0F),
   GET_UPDATE("Get update", "Replace?", 100.0F),
   UNPUBLISH("Unpublish", "Unpublish?", 100.0F);

   public final String label;
   public final String confirmationLabel;
   public final float secondaryWidth;

   private ConfigPrimaryAction(String label, String confirmationLabel, float secondaryWidth) {
      this.label = label;
      this.confirmationLabel = confirmationLabel;
      this.secondaryWidth = secondaryWidth;
   }

   public boolean isSave() {
      return this == SAVE;
   }

   public boolean isGetUpdate() {
      return this == GET_UPDATE;
   }
}
