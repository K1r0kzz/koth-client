package dev.koth.combatengine.client.gui.animations;

public class ScrollTween extends Tween {
   private float startX;
   private float startY;
   private float targetX;
   private float targetY;

   public ScrollTween(Easing easing, float durationMillis) {
      super(easing, durationMillis);
   }

   public void start(float fromX, float fromY, float toX, float toY) {
      this.startX = fromX;
      this.startY = fromY;
      this.targetX = toX;
      this.targetY = toY;
      super.start(0.0, 1.0);
   }

   @Override
   public void setTarget(double target) {
   }

   public void scrollToX(float x) {
      if (this.isFinished()) {
         this.start(this.targetX, this.targetY, x, this.targetY);
      } else {
         this.targetX = x;
      }
   }

   public void scrollTo(float x, float y) {
      if (this.isFinished()) {
         this.start(this.targetX, this.targetY, x, y);
      } else {
         this.targetX = x;
         this.targetY = y;
      }
   }

   public float x() {
      return (float)(this.startX + (this.targetX - this.startX) * super.value());
   }

   public float y() {
      return (float)(this.startY + (this.targetY - this.startY) * super.value());
   }

   public void setTargetX(float x) {
      this.targetX = x;
   }

   public void setTargetY(float y) {
      this.targetY = y;
   }
}
