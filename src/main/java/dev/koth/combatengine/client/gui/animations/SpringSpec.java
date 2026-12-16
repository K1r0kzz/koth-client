package dev.koth.combatengine.client.gui.animations;

public record SpringSpec(float frequencyHz, float dampingRatio) {
   public static final SpringSpec CRITICAL_4_5_HZ = new SpringSpec(4.5F, 1.0F);
   public static final SpringSpec CRITICAL_10_HZ = new SpringSpec(10.0F, 1.0F);
   public static final SpringSpec UNDERDAMPED_3_8_HZ = new SpringSpec(3.8F, 0.82F);
   public static final SpringSpec UNDERDAMPED_3_3_HZ = new SpringSpec(3.3F, 0.9F);

   public SpringSpec(float frequencyHz, float dampingRatio) {
      if (frequencyHz > 0.0F && !(dampingRatio < 0.0F)) {
         this.frequencyHz = frequencyHz;
         this.dampingRatio = dampingRatio;
      } else {
         throw new IllegalArgumentException("Invalid physical spring");
      }
   }
}
