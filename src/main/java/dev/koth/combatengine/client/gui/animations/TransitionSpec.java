package dev.koth.combatengine.client.gui.animations;

public record TransitionSpec(float durationSeconds, float controlX1, float controlY1, float controlX2, float controlY2) {
   public static final TransitionSpec DURATION_140_MS = easeOut(0.14F);
   public static final TransitionSpec DURATION_160_MS = easeOut(0.16F);
   public static final TransitionSpec DURATION_180_MS = easeOut(0.18F);
   public static final TransitionSpec DURATION_220_MS = easeOut(0.22F);
   public static final TransitionSpec DURATION_240_MS = easeOut(0.24F);
   public static final TransitionSpec DURATION_260_MS = easeOut(0.26F);

   public TransitionSpec(float durationSeconds, float controlX1, float controlY1, float controlX2, float controlY2) {
      if (durationSeconds < 0.0F) {
         throw new IllegalArgumentException("Duration cannot be negative");
      } else {
         this.durationSeconds = durationSeconds;
         this.controlX1 = controlX1;
         this.controlY1 = controlY1;
         this.controlX2 = controlX2;
         this.controlY2 = controlY2;
      }
   }

   public static TransitionSpec easeOut(float durationSeconds) {
      return new TransitionSpec(durationSeconds, 0.23F, 1.0F, 0.32F, 1.0F);
   }
}
