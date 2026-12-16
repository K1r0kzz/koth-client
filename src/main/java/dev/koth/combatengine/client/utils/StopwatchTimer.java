package dev.koth.combatengine.client.utils;

public class StopwatchTimer {
   private long startedAtNanos;

   public StopwatchTimer() {
      this.reset();
   }

   public boolean hasElapsedSeconds(double seconds) {
      return this.nanosToMillis(System.nanoTime() - this.startedAtNanos) >= (long)(seconds * 1000.0);
   }

   public boolean hasElapsedMillis(long milliseconds) {
      return this.nanosToMillis(System.nanoTime() - this.startedAtNanos) >= milliseconds;
   }

   public boolean resetIfElapsed(long milliseconds) {
      boolean elapsed = this.nanosToMillis(System.nanoTime() - this.startedAtNanos) >= milliseconds;
      if (elapsed) {
         this.reset();
      }

      return elapsed;
   }

   public void setElapsedMillis(long milliseconds) {
      this.startedAtNanos = System.nanoTime() - milliseconds * 1000000L;
   }

   public long elapsedMillis() {
      return this.nanosToMillis(System.nanoTime() - this.startedAtNanos);
   }

   public void reset() {
      this.startedAtNanos = System.nanoTime();
   }

   public long nanosToMillis(long nanoseconds) {
      return nanoseconds / 1000000L;
   }

   public long getElapsedMillis() {
      return this.nanosToMillis(System.nanoTime() - this.startedAtNanos);
   }
}
