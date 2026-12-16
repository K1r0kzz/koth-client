package dev.koth.combatengine.client.handlers.rotation;

public enum RotationPriority {
   CRITICAL,
   HIGH,
   NORMAL,
   LOW;

   public boolean higherThan(RotationPriority other) {
      return this.ordinal() < other.ordinal();
   }
}
