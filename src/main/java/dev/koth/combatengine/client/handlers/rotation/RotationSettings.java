package dev.koth.combatengine.client.handlers.rotation;

public record RotationSettings(RotationVisibility visibility, AimTransition transition, float maxYawStep, float maxPitchStep) {
   public RotationSettings(RotationVisibility visibility, AimTransition transition, float maxYawStep, float maxPitchStep) {
      maxYawStep = Math.max(0.0F, maxYawStep);
      maxPitchStep = Math.max(0.0F, maxPitchStep);
      this.visibility = visibility;
      this.transition = transition;
      this.maxYawStep = maxYawStep;
      this.maxPitchStep = maxPitchStep;
   }

   public static RotationSettings uniform(RotationVisibility visibility, AimTransition transition, float maxStep) {
      return new RotationSettings(visibility, transition, maxStep, maxStep);
   }
}
