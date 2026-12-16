package dev.koth.combatengine.client.keyboard;

public enum BindMode {
   TOGGLE("Toggle"),
   HOLD("Hold");

   private final String label;

   private BindMode(String label) {
      this.label = label;
   }

   public String label() {
      return this.label;
   }
}
