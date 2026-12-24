package dev.koth.visuals.packages.client.skins;

import java.util.random.RandomGenerator;

final class UwuTiming {
   static final int LOW_FOOD = 6;
   static final int MIN_GAP = 400;
   private final RandomGenerator random;
   private long tick;
   private long nextAt = -1L;
   private long lastAt = -400L;
   private boolean hungry;

   UwuTiming(RandomGenerator random) {
      this.random = random;
   }

   boolean tick(int foodLevel) {
      this.tick++;
      boolean hungry = foodLevel <= 6;
      if (this.nextAt < 0L) {
         this.hungry = hungry;
         this.nextAt = this.tick + (hungry ? this.between(30, 60) : this.ordinaryDelay());
      } else if (hungry != this.hungry) {
         this.hungry = hungry;
         this.nextAt = hungry ? Math.min(this.nextAt, this.tick + this.between(30, 60)) : this.tick + this.ordinaryDelay();
      }

      if (this.tick >= this.nextAt && this.tick - this.lastAt >= 400L) {
         this.lastAt = this.tick;
         this.nextAt = this.tick + (hungry ? this.between(600, 1000) : this.ordinaryDelay());
         return true;
      } else {
         return false;
      }
   }

   void reset() {
      this.tick = 0L;
      this.nextAt = -1L;
      this.lastAt = -400L;
      this.hungry = false;
   }

   private int ordinaryDelay() {
      return this.between(3600, 6000);
   }

   private int between(int low, int high) {
      return this.random.nextInt(low, high + 1);
   }
}
