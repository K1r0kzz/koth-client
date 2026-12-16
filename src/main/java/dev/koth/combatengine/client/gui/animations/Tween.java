package dev.koth.combatengine.client.gui.animations;

public class Tween {
   private Easing easing;
   private double durationMillis;
   private long startTimeMillis;
   private double startValue;
   private double targetValue;

   public Tween(Easing easing, double durationMillis) {
      this.easing = easing;
      this.startTimeMillis = System.currentTimeMillis();
      this.durationMillis = durationMillis;
   }

   public boolean isFinished() {
      return System.currentTimeMillis() - this.startTimeMillis >= this.durationMillis;
   }

   public void setTarget(double target) {
      if (!this.isFinished()) {
         this.targetValue = target;
      } else {
         this.start(this.targetValue, target);
      }
   }

   public void start(double from, double to) {
      this.startValue = from;
      this.targetValue = to;
      this.startTimeMillis = System.currentTimeMillis();
   }

   public double value() {
      if (this.isFinished()) {
         return this.targetValue;
      } else {
         long now = System.currentTimeMillis();
         float elapsedMillis = (float)(now - this.startTimeMillis);
         double progress = elapsedMillis / this.durationMillis;
         double eased = Math.clamp(this.easing.function().apply(progress), 0.0, 1.0);
         return this.startValue + (this.targetValue - this.startValue) * eased;
      }
   }

   public void setEasing(Easing easing) {
      this.easing = easing;
   }

   public void setDurationMillis(double durationMillis) {
      this.durationMillis = durationMillis;
   }

   public double startValue() {
      return this.startValue;
   }

   public double targetValue() {
      return this.targetValue;
   }
}
