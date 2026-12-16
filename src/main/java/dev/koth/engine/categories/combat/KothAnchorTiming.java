package dev.koth.engine.categories.combat;

final class KothAnchorTiming {
   private long startedMs;
   private double rolledMs;

   void reset(long now, double minimum) {
      this.startedMs = now;
      this.rolledMs = minimum;
   }

   void arm(long now, double minimum, double maximum, double sample) {
      this.startedMs = now;
      this.rolledMs = minimum + (maximum - minimum) * sample;
   }

   boolean isReady(long now) {
      return now - this.startedMs > this.rolledMs;
   }

   boolean isWithin(long now, double extraMs) {
      return now - this.startedMs <= this.rolledMs + extraMs;
   }

   boolean beginCycle(long now, double minimum, double maximum, double sample) {
      if (now - this.startedMs <= this.rolledMs) {
         return false;
      } else {
         this.startedMs = now;
         this.rolledMs = minimum + (maximum - minimum) * sample;
         return true;
      }
   }
}
