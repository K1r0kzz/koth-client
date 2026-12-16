package dev.koth.engine.categories.combat;

final class KothCrystalDelay {
   private long startedMs;
   private double rolledMs;

   void reset(long now, double minimum) {
      this.startedMs = now;
      this.rolledMs = minimum;
   }

   boolean consume(long now, double minimum, double maximum, double sample) {
      long elapsed = now - this.startedMs;
      if (!(elapsed <= minimum) && !(elapsed <= this.rolledMs)) {
         this.rolledMs = minimum + sample * (maximum - minimum);
         this.startedMs = now;
         return true;
      } else {
         return false;
      }
   }
}
