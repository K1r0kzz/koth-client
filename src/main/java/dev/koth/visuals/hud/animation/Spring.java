package dev.koth.visuals.hud.animation;

public final class Spring {
   private static final float STEP = 0.004166667F;
   private float value;
   private float velocity;
   private float target;
   private final float stiffness;
   private final float damping;

   public Spring(float initialValue, float stiffness, float damping) {
      this.value = initialValue;
      this.target = initialValue;
      this.stiffness = stiffness;
      this.damping = damping;
   }

   public static Spring smooth(float initialValue) {
      return new Spring(initialValue, 220.0F, 30.0F);
   }

   public static Spring snappy(float initialValue) {
      return new Spring(initialValue, 420.0F, 30.0F);
   }

   public static Spring bouncy(float initialValue) {
      return new Spring(initialValue, 260.0F, 14.0F);
   }

   public Spring target(float newTarget) {
      this.target = newTarget;
      return this;
   }

   public Spring snap(float newValue) {
      this.value = newValue;
      this.target = newValue;
      this.velocity = 0.0F;
      return this;
   }

   public Spring impulse(float dragVelocity) {
      this.velocity += dragVelocity;
      return this;
   }

   public float update(float deltaTime) {
      deltaTime = Math.min(deltaTime, 0.1F);

      while (deltaTime > 0.0F) {
         float step = Math.min(deltaTime, 0.004166667F);
         float acceleration = -this.stiffness * (this.value - this.target) - this.damping * this.velocity;
         this.velocity += acceleration * step;
         this.value = this.value + this.velocity * step;
         deltaTime -= step;
      }

      if (this.settled()) {
         this.value = this.target;
         this.velocity = 0.0F;
      }

      return this.value;
   }

   public float value() {
      return this.value;
   }

   public float target() {
      return this.target;
   }

   public boolean settled() {
      return Math.abs(this.value - this.target) < 1.0E-4F && Math.abs(this.velocity) < 0.001F;
   }
}
