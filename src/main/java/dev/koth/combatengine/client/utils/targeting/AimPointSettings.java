package dev.koth.combatengine.client.utils.targeting;

public record AimPointSettings(AimPointMode mode, float pointWeight, boolean randomize, boolean allowOccluded) {
   public AimPointSettings(AimPointMode mode, float pointWeight, boolean randomize, boolean allowOccluded) {
      pointWeight = Math.clamp(pointWeight, 0.0F, 100.0F);
      this.mode = mode;
      this.pointWeight = pointWeight;
      this.randomize = randomize;
      this.allowOccluded = allowOccluded;
   }

   public static AimPointSettings defaults() {
      return new AimPointSettings(AimPointMode.STRAIGHT, 50.0F, false, false);
   }
}
